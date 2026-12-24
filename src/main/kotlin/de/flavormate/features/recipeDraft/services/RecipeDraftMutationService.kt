/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.recipeDraft.services

import de.flavormate.exceptions.ErrorCode
import de.flavormate.exceptions.FBadRequestException
import de.flavormate.exceptions.FConflictException
import de.flavormate.exceptions.FForbiddenException
import de.flavormate.exceptions.FNotFoundException
import de.flavormate.extensions.openFoodFacts.dao.models.OFFProductEntity
import de.flavormate.extensions.openFoodFacts.repositories.OFFProductRepository
import de.flavormate.features.category.repositories.CategoryRepository
import de.flavormate.features.recipe.daos.mappers.ServingEntityServingDraftEntityMapper
import de.flavormate.features.recipe.daos.mappers.ingredient.IngredientGroupEntityIngredientGroupDraftEntityMapper
import de.flavormate.features.recipe.daos.mappers.instruction.InstructionGroupEntityInstructionGroupDraftEntityMapper
import de.flavormate.features.recipe.daos.models.RecipeEntity
import de.flavormate.features.recipe.daos.models.RecipeFileEntity
import de.flavormate.features.recipe.repositories.RecipeFileRepository
import de.flavormate.features.recipe.repositories.RecipeRepository
import de.flavormate.features.recipeDraft.daos.models.RecipeDraftEntity
import de.flavormate.features.recipeDraft.daos.models.RecipeDraftIngredientGroupItemNutritionEntity
import de.flavormate.features.recipeDraft.daos.models.RecipeDraftRow
import de.flavormate.features.recipeDraft.daos.models.ingredients.RecipeDraftIngredientGroupEntity
import de.flavormate.features.recipeDraft.daos.models.ingredients.RecipeDraftIngredientGroupItemEntity
import de.flavormate.features.recipeDraft.daos.models.instructions.RecipeDraftInstructionGroupEntity
import de.flavormate.features.recipeDraft.daos.models.instructions.RecipeDraftInstructionGroupItemEntity
import de.flavormate.features.recipeDraft.dtos.models.update.*
import de.flavormate.features.recipeDraft.repositories.*
import de.flavormate.features.tag.daos.models.TagEntity
import de.flavormate.features.tag.repositories.TagRepository
import de.flavormate.features.unit.repositories.UnitLocalizedRepository
import de.flavormate.features.websocket.enums.CommonWebSocketType
import de.flavormate.features.websocket.services.CommonWebSocketService
import de.flavormate.shared.enums.FilePath
import de.flavormate.shared.extensions.findByIdForUpdate
import de.flavormate.shared.extensions.mapToSet
import de.flavormate.shared.extensions.toKebabCase
import de.flavormate.shared.extensions.trimToNull
import de.flavormate.shared.services.AuthorizationDetails
import de.flavormate.shared.services.CoverService
import de.flavormate.shared.services.FileService
import de.flavormate.shared.services.TransactionService
import de.flavormate.utils.URLUtils
import de.flavormate.utils.ValidatorUtils
import jakarta.enterprise.context.RequestScoped
import kotlin.jvm.optionals.getOrNull

/**
 * Creates, changes and publishes recipe drafts. This is the only way to create or change a recipe.
 *
 * In updates, `null` means that a field was not sent and stays as it is. An empty `Optional` clears
 * the value. A new recipe field has to be copied in [updateDraft] and in `saveRecipe`.
 */
@RequestScoped
class RecipeDraftMutationService(
  private val authorizationDetails: AuthorizationDetails,
  private val categoryRepository: CategoryRepository,
  private val fileService: FileService,
  private val offRepository: OFFProductRepository,
  private val recipeRepository: RecipeRepository,
  private val recipeFileRepository: RecipeFileRepository,
  private val recipeDraftRepository: RecipeDraftRepository,
  private val tagRepository: TagRepository,
  private val transactionService: TransactionService,
  private val unitLocalizedRepository: UnitLocalizedRepository,
  private val fileDraftRepository: RecipeDraftFileRepository,
  private val recipeDraftIngredientGroupRepository: RecipeDraftIngredientGroupRepository,
  private val recipeDraftIngredientGroupItemRepository: RecipeDraftIngredientGroupItemRepository,
  private val recipeDraftInstructionGroupRepository: RecipeDraftInstructionGroupRepository,
  private val recipeDraftInstructionGroupItemRepository: RecipeDraftInstructionGroupItemRepository,
  private val connections: CommonWebSocketService,
  private val coverService: CoverService,
) {
  fun delete(id: String) {
    transactionService.initialize()

    val draft =
      recipeDraftRepository.findByIdForUpdate(id)
        ?: throw FNotFoundException(message = "Recipe draft not found!")

    if (!authorizationDetails.isAdminOrOwner(draft)) {
      throw FForbiddenException(message = "You are not allowed to delete this recipe draft!")
    }

    for (file in draft.files) {
      transactionService.pendingOperations.add {
        fileService.deleteFolder(FilePath.RecipeDraft, file.id)
      }
      fileDraftRepository.deleteById(file.id)
    }

    recipeDraftRepository.deleteById(id)
  }

  // Returns the created draft id
  fun initializeDraft(): String {
    val self = authorizationDetails.accountRequired
    val draft = RecipeDraftEntity.create(account = self).also { recipeDraftRepository.persist(it) }

    return draft.id
  }

  fun updateDraft(
    id: String,
    form: RecipeDraftUpdateDto,
  ) {
    // Clients save while the user types, so requests can overlap
    val entity =
      recipeDraftRepository.findByIdForUpdate(id)
        ?: throw FNotFoundException(message = "Recipe draft not found!")

    if (!authorizationDetails.isAdminOrOwner(entity)) {
      throw FForbiddenException(message = "You are not allowed to update this recipe draft!")
    }

    if (form.cookTime != null) {
      entity.cookTime = ValidatorUtils.requireNotNegative(form.cookTime, "cookTime")
    }

    if (form.course != null) {
      entity.course = form.course
    }

    if (form.description != null) {
      entity.description = form.description.getOrNull().trimToNull()
    }

    if (form.diet != null) {
      entity.diet = form.diet
    }

    if (form.label != null) {
      entity.label = form.label.getOrNull()?.trimToNull()
    }

    if (form.prepTime != null) {
      entity.prepTime = ValidatorUtils.requireNotNegative(form.prepTime, "prepTime")
    }

    if (form.restTime != null) {
      entity.restTime = ValidatorUtils.requireNotNegative(form.restTime, "restTime")
    }

    if (form.serving != null) {
      updateServing(entity, form.serving)
    }

    if (form.instructionGroups != null) {
      updateInstructionGroups(entity, form.instructionGroups)
    }

    if (form.ingredientGroups != null) {
      updateIngredientGroups(entity, form.ingredientGroups)
    }

    if (form.categories != null) {
      val removedCategories = entity.categories.filter { !form.categories.contains(it.id) }
      removedCategories.forEach { it.recipeDrafts.remove(entity) }

      val addedCategoriesIds =
        form.categories.filter { !entity.categories.map { c -> c.id }.contains(it) }

      val addedCategories = categoryRepository.findByIdsIn(addedCategoriesIds)
      val unknownIds = addedCategoriesIds - addedCategories.map { it.id }.toSet()
      if (unknownIds.isNotEmpty()) {
        throw FBadRequestException(message = "Unknown categories: ${unknownIds.joinToString(", ")}")
      }
      addedCategories.forEach { it.recipeDrafts.add(entity) }
    }

    if (form.tags != null) {
      entity.tags =
        form.tags.map(String::toKebabCase).mapNotNull(String::trimToNull).toMutableList()
    }

    if (form.url != null) {
      entity.url = form.url.getOrNull()?.trimToNull()?.let { URLUtils.cleanURL(it).toString() }
    }

    if (form.files != null) {
      sortFiles(entity, form.files)
    }

    if (form.cover != null) {
      val id = form.cover.getOrNull()
      if (id != null && entity.files.none { it.id == id }) {
        throw FBadRequestException(message = "Unknown image: $id")
      }
      entity.coverFileId = id
    }

    recipeDraftRepository.persist(entity)
  }

  /** Images that are missing in [ids] follow at the end, as they might have just been uploaded. */
  private fun sortFiles(
    entity: RecipeDraftEntity,
    ids: List<String>,
  ) {
    val unknownIds = ids - entity.files.map { it.id }.toSet()
    if (unknownIds.isNotEmpty()) {
      throw FBadRequestException(message = "Unknown images: ${unknownIds.joinToString(", ")}")
    }

    entity.sortedFiles
      .sortedBy { file -> ids.indexOf(file.id).takeIf { it >= 0 } ?: ids.size }
      .forEachIndexed { index, file -> file.index = index }
  }

  private fun updateServing(
    entity: RecipeDraftEntity,
    form: RecipeDraftServingUpdateDto,
  ) {
    if (form.amount != null) {
      entity.serving.amount =
        ValidatorUtils.requireNotNegative(form.amount.getOrNull(), "serving.amount")
    }

    if (form.label != null) {
      entity.serving.label = form.label.getOrNull()?.trimToNull()
    }
  }

  /**
   * Applies the changes to a list of groups, ingredients or instructions. Rows with an unknown id
   * are created, at the end of the list unless they have an index.
   *
   * If rows are added or deleted, the whole list is numbered again. Clients use the number of rows
   * as index of a new row, which is only correct without gaps.
   */
  private fun <E : RecipeDraftRow, F : RecipeDraftRowUpdateDto> updateRows(
    rows: MutableList<E>,
    forms: List<F>,
    existsById: (id: String) -> Boolean,
    create: (id: String?, index: Int) -> E,
    update: (row: E, form: F) -> Unit,
  ) {
    var renumber = false

    // New rows come last, so that their position refers to the changed list
    val (knownForms, newForms) = forms.partition { form -> rows.any { it.id == form.id } }

    for (form in knownForms + newForms) {
      var row = rows.find { it.id == form.id }

      if (form.delete == true) {
        if (row != null) {
          rows.remove(row)
          renumber = true
        }
        continue
      }

      if (row == null) {
        val id = form.id.takeIf { ValidatorUtils.validateUUID4(it) }?.takeUnless(existsById)
        row = create(id, rows.maxOfOrNull { it.index + 1 } ?: 0)
        rows.add(row)
        renumber = true
      }

      form.index?.let { row.index = it }

      update(row, form)
    }

    if (renumber) {
      // Of two rows with the same index, the new one comes last
      rows.sortedBy { it.index }.forEachIndexed { index, row -> row.index = index }
    }
  }

  private fun updateIngredientGroups(
    entity: RecipeDraftEntity,
    forms: List<RecipeDraftIngredientGroupUpdateDto>,
  ) =
    updateRows(
      rows = entity.ingredientGroups,
      forms = forms,
      existsById = recipeDraftIngredientGroupRepository::existsById,
      create = { id, index ->
        RecipeDraftIngredientGroupEntity.create(
          label = null,
          index = index,
          ingredients = listOf(),
          recipe = entity,
          id = id,
        )
      },
    ) { group, form ->
      form.label?.let { group.label = it.getOrNull()?.trimToNull() }
      form.ingredients?.let { updateIngredients(group, it) }
    }

  private fun updateIngredients(
    entity: RecipeDraftIngredientGroupEntity,
    forms: List<RecipeDraftIngredientGroupItemUpdateDto>,
  ) =
    updateRows(
      rows = entity.ingredients,
      forms = forms,
      existsById = recipeDraftIngredientGroupItemRepository::existsById,
      create = { id, index ->
        RecipeDraftIngredientGroupItemEntity.create(
          label = null,
          index = index,
          group = entity,
          id = id,
        )
      },
    ) { ingredient, form ->
      form.label?.let { ingredient.label = it.getOrNull()?.trimToNull() }
      form.amount?.let {
        ingredient.amount = ValidatorUtils.requireNotNegative(it.getOrNull(), "amount")
      }
      form.unit?.let {
        ingredient.unit =
          it.getOrNull()?.let { id ->
            unitLocalizedRepository.findById(id)
              ?: throw FBadRequestException(message = "Unknown unit: $id")
          }
      }
      form.nutrition?.let { updateIngredientGroupsItemNutrition(ingredient.nutrition, it) }
    }

  private fun updateIngredientGroupsItemNutrition(
    entity: RecipeDraftIngredientGroupItemNutritionEntity,
    form: RecipeDraftIngredientGroupItemNutritionUpdateDto,
  ) {
    entity.openFoodFactsId = form.openFoodFactsId
    entity.carbohydrates = form.carbohydrates
    entity.energyKcal = form.energyKcal
    entity.fat = form.fat
    entity.fiber = form.fiber
    entity.proteins = form.proteins
    entity.salt = form.salt
    entity.saturatedFat = form.saturatedFat
    entity.sodium = form.sodium
    entity.sugars = form.sugars
  }

  private fun updateInstructionGroups(
    entity: RecipeDraftEntity,
    forms: List<RecipeDraftInstructionGroupUpdateDto>,
  ) =
    updateRows(
      rows = entity.instructionGroups,
      forms = forms,
      existsById = recipeDraftInstructionGroupRepository::existsById,
      create = { id, index ->
        RecipeDraftInstructionGroupEntity.create(
          label = null,
          index = index,
          instructions = listOf(),
          recipe = entity,
          id = id,
        )
      },
    ) { group, form ->
      form.label?.let { group.label = it.getOrNull()?.trimToNull() }
      form.instructions?.let { updateInstructions(group, it) }
    }

  private fun updateInstructions(
    entity: RecipeDraftInstructionGroupEntity,
    forms: List<RecipeDraftInstructionGroupItemUpdateDto>,
  ) =
    updateRows(
      rows = entity.instructions,
      forms = forms,
      existsById = recipeDraftInstructionGroupItemRepository::existsById,
      create = { id, index ->
        RecipeDraftInstructionGroupItemEntity.create(
          label = null,
          index = index,
          group = entity,
          id = id,
        )
      },
    ) { instruction, form ->
      form.label?.let { instruction.label = it.getOrNull()?.trimToNull() }
    }

  /**
   * Returns the id of the recipe.
   *
   * @param force Replaces the recipe even if somebody else changed it since the draft was created
   */
  fun createOrUpdateRecipe(
    id: String,
    force: Boolean,
  ): String {
    transactionService.initialize()

    // Locked, so that sending the request twice does not create two recipes
    val draftEntity =
      recipeDraftRepository.findByIdForUpdate(id)
        ?: throw FNotFoundException(message = "Recipe draft not found!")

    if (!authorizationDetails.isAdminOrOwner(draftEntity)) {
      throw FForbiddenException(message = "You are not allowed to create a recipe from this draft!")
    }

    requireComplete(draftEntity)

    val recipe =
      if (draftEntity.originId == null) {
        RecipeEntity.create(draftEntity.ownedBy)
      } else {
        recipeRepository.findByIdForUpdate(draftEntity.originId!!)
          ?: throw FNotFoundException(message = "Recipe not found!")
      }

    // The recipe might have been transferred after the draft was created
    if (!authorizationDetails.isAdminOrOwner(recipe)) {
      throw FForbiddenException(message = "You are not allowed to update this recipe!")
    }

    val originRevision = draftEntity.originRevision
    if (!force && originRevision != null && originRevision != recipe.revision) {
      throw FConflictException(
        message = "The recipe was changed by somebody else since this draft was created!",
        code = ErrorCode.CHANGED_MEANWHILE,
      )
    }
    recipe.revision++

    saveRecipe(draftEntity, recipe, transactionService.pendingOperations)

    recipeDraftRepository.deleteById(id)

    transactionService.pendingOperations.add {
      connections.sendMessage(CommonWebSocketType.NewRecipes)
    }

    return recipe.id
  }

  /** Drafts can be saved with missing values, but recipes need them. */
  private fun requireComplete(draft: RecipeDraftEntity) {
    val hasIngredients =
      draft.ingredientGroups.isNotEmpty() &&
        draft.ingredientGroups.all { group -> group.ingredients.all { it.label != null } }
    val hasInstructions =
      draft.instructionGroups.isNotEmpty() &&
        draft.instructionGroups.all { group -> group.instructions.all { it.label != null } }

    val missing = buildList {
      if (draft.label == null) add("label")
      if (draft.course == null) add("course")
      if (draft.diet == null) add("diet")
      if (draft.serving.amount == null || draft.serving.label == null) add("serving")
      if (draft.totalTime.isZero) add("prepTime/cookTime/restTime")
      if (!hasIngredients) add("ingredientGroups")
      if (!hasInstructions) add("instructionGroups")
    }

    if (missing.isNotEmpty()) {
      throw FBadRequestException(
        message = "Recipe draft is incomplete: ${missing.joinToString(", ")}",
        code = ErrorCode.DRAFT_INCOMPLETE,
      )
    }
  }

  private fun saveRecipe(
    draft: RecipeDraftEntity,
    recipe: RecipeEntity,
    fileOperations: MutableList<() -> Unit>,
  ) {
    // Create OFF entries for used OFF ids used in this recipe if they don't exist yet
    draft.ingredientGroups
      .asSequence()
      .flatMap { group -> group.ingredients.asSequence() }
      .mapNotNull { ingredient -> ingredient.nutrition.openFoodFactsId }
      .filter { offProductId -> !offRepository.existsById(offProductId) }
      .forEach { offProductId -> offRepository.persist(OFFProductEntity.new(offProductId)) }

    offRepository.flush()

    // Apply fields to the recipe directly
    recipe.apply {
      this.label = draft.label!!
      this.description = draft.description
      this.prepTime = draft.prepTime
      this.cookTime = draft.cookTime
      this.restTime = draft.restTime
      this.serving = ServingEntityServingDraftEntityMapper.mapNotNullBasic(draft.serving)
      this.course = draft.course!!
      this.diet = draft.diet!!
      this.url = URLUtils.cleanURLOrNull(draft.url)
    }

    // Don't apply instruction groups and ingredient groups directly
    // because Hibernate needs to keep track of relation changes by
    // manually modifying the lists
    val instructionGroups =
      draft.instructionGroups.mapToSet { group ->
        InstructionGroupEntityInstructionGroupDraftEntityMapper.mapNotNullBasic(group).also {
          it.recipe = recipe
        }
      }!!

    recipe.instructionGroups.clear()
    recipe.instructionGroups.addAll(instructionGroups)

    val ingredientGroups =
      draft.ingredientGroups.mapToSet { group ->
        IngredientGroupEntityIngredientGroupDraftEntityMapper.mapNotNullBasic(group).also {
          it.recipe = recipe
        }
      }!!

    recipe.ingredientGroups.clear()
    recipe.ingredientGroups.addAll(ingredientGroups)

    // persist recipe so it can be used in the following relations
    recipeRepository.persist(recipe)

    // delete files that were removed
    val removedFiles =
      recipe.files.filter { recipeFile ->
        draft.files.none { draftFile -> draftFile.originId == recipeFile.id }
      }

    for (file in removedFiles) {
      recipe.files.remove(file)
      recipeFileRepository.deleteById(file.id)
      fileOperations.add { fileService.deleteFolder(FilePath.Recipe, file.id) }
    }

    // add new files in the order of their upload, so that the last one becomes the cover
    val addedFiles =
      draft.files
        .sortedBy { it.createdOn }
        .filter { draftFile ->
          recipe.files.none { recipeFile -> recipeFile.id == draftFile.originId }
        }

    val addedFileIds = mutableMapOf<String, String>()

    for (file in addedFiles) {
      val fileEntity =
        RecipeFileEntity.create(recipe.ownedBy, recipe, file.temporaryFile).also {
          recipeFileRepository.persist(it)
        }

      recipe.files.add(fileEntity)
      addedFileIds[file.id] = fileEntity.id
      fileOperations.add {
        fileService.copyFolder(FilePath.RecipeDraft, file.id, FilePath.Recipe, fileEntity.id)
        fileService.deleteFolder(FilePath.RecipeDraft, file.id)
      }
    }

    // apply the order and the cover
    val recipeFiles =
      draft.sortedFiles.mapNotNull { draftFile ->
        val recipeFileId = addedFileIds[draftFile.id] ?: draftFile.originId
        recipe.files.find { it.id == recipeFileId }?.let { draftFile.id to it }
      }
    recipeFiles.forEachIndexed { index, (_, recipeFile) -> recipeFile.index = index }
    recipe.selectCover(chosen = recipeFiles.toMap()[draft.coverFileId])

    // removed deleted categories
    val removedCategories =
      recipe.categories.filter { recipeCategory ->
        draft.categories.none { draftCategory -> draftCategory.id == recipeCategory.id }
      }

    for (category in removedCategories) {
      recipe.categories.remove(category)
      category.recipes.remove(recipe)
      categoryRepository.persist(category)
    }

    // adds new categories
    val addedCategories =
      draft.categories.filter { draftCategory ->
        recipe.categories.none { recipeCategory -> draftCategory.id == recipeCategory.id }
      }

    for (category in addedCategories) {
      categoryRepository.findById(category.id)?.also {
        recipe.categories.add(it)
        it.recipes.add(recipe)
        categoryRepository.persist(it)
      }
    }

    // removes deleted tags
    val removedTags =
      recipe.tags.filter { recipeTag ->
        draft.tags.none { draftTag -> draftTag.equals(recipeTag.label, true) }
      }

    for (tag in removedTags) {
      recipe.tags.remove(tag)
      tag.recipes.removeIf { it.id == recipe.id }
      tagRepository.persist(tag)
    }

    // adds new tags
    val addedTags =
      draft.tags.filter { draftTag ->
        recipe.tags.none { recipeTag -> draftTag.equals(recipeTag.label, true) }
      }

    for (tag in addedTags) {
      val label = tag.lowercase().trim()
      val tagEntity =
        tagRepository.findByLabel(label)
          ?: TagEntity.create(label).also { tagRepository.persist(it) }
      recipe.tags.add(tagEntity)
      tagEntity.recipes.add(recipe)
      tagRepository.persist(tagEntity)
    }

    recipeRepository.persist(recipe)

    coverService.updateCovers()

    if (removedFiles.isNotEmpty()) fileDraftRepository.renumberAll()
  }
}
