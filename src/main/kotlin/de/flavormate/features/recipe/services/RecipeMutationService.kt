/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.recipe.services

import de.flavormate.exceptions.FForbiddenException
import de.flavormate.exceptions.FNotFoundException
import de.flavormate.features.account.repositories.AccountRepository
import de.flavormate.features.category.repositories.CategoryRepository
import de.flavormate.features.recipe.dtos.models.RecipeTransferDto
import de.flavormate.features.recipe.repositories.RecipeRepository
import de.flavormate.features.recipeDraft.daos.mapper.RecipeDraftEntityRecipeEntityMapper
import de.flavormate.features.recipeDraft.daos.models.RecipeDraftFileEntity
import de.flavormate.features.recipeDraft.repositories.RecipeDraftFileRepository
import de.flavormate.features.recipeDraft.repositories.RecipeDraftRepository
import de.flavormate.features.websocket.enums.CommonWebSocketType
import de.flavormate.features.websocket.services.CommonWebSocketService
import de.flavormate.shared.enums.FilePath
import de.flavormate.shared.services.AuthorizationDetails
import de.flavormate.shared.services.CoverService
import de.flavormate.shared.services.FileService
import de.flavormate.shared.services.TransactionService
import jakarta.enterprise.context.RequestScoped

@RequestScoped
class RecipeMutationService(
  private val accountRepository: AccountRepository,
  private val authorizationDetails: AuthorizationDetails,
  private val recipeDraftRepository: RecipeDraftRepository,
  private val recipeDraftFileRepository: RecipeDraftFileRepository,
  private val recipeRepository: RecipeRepository,
  private val recipeFileService: FileService,
  private val transactionService: TransactionService,
  private val categoryRepository: CategoryRepository,
  private val connections: CommonWebSocketService,
  private val coverService: CoverService,
) {
  fun delete(id: String) {
    transactionService.initialize()

    val recipe =
      recipeRepository.findById(id) ?: throw FNotFoundException(message = "Recipe not found!")

    if (!authorizationDetails.isAdminOrOwner(recipe)) {
      throw FForbiddenException(message = "You are not allowed to delete this recipe!")
    }

    recipe.files.forEach {
      transactionService.pendingOperations.add {
        recipeFileService.deleteFolder(FilePath.Recipe, it.id)
      }
    }

    transactionService.pendingOperations.add {
      connections.sendMessage(CommonWebSocketType.NewRecipes)
    }

    recipeRepository.deleteById(id)

    coverService.updateCovers()
  }

  // Returns the created draft id
  fun createDraft(id: String): String {
    val recipe =
      recipeRepository.findById(id) ?: throw FNotFoundException(message = "Recipe not found!")

    if (!authorizationDetails.isAdminOrOwner(recipe)) {
      throw FForbiddenException(message = "You are not allowed to create a draft for this recipe!")
    }

    val self = authorizationDetails.accountRequired

    val draftEntity = recipeDraftRepository.findByOriginIdAndOwnedBy(id, accountId = self.id)

    if (draftEntity != null) return draftEntity.id

    val entity =
      RecipeDraftEntityRecipeEntityMapper.mapNotNullOwned(input = recipe, account = self).also {
        recipeDraftRepository.persist(it)
      }

    recipe.categories.forEach {
      it.recipeDrafts.add(entity)
      categoryRepository.persist(it)
    }

    for (recipeFile in recipe.files.sortedBy { it.createdOn }) {
      val entityFile =
        RecipeDraftFileEntity.createFromRecipe(
            account = self,
            recipeDraft = entity,
            recipeFile = recipeFile,
          )
          .also { recipeDraftFileRepository.persist(it) }

      if (recipe.coverChosen && recipe.coverFile?.id == recipeFile.id) {
        entity.coverFileId = entityFile.id
      }

      recipeFileService.copyFolder(
        FilePath.Recipe,
        recipeFile.id,
        FilePath.RecipeDraft,
        entityFile.id,
      )
    }

    return entity.id
  }

  fun putRecipesIdTransfer(
    id: String,
    form: RecipeTransferDto,
  ) {
    val recipe =
      recipeRepository.findById(id) ?: throw FNotFoundException(message = "Recipe not found!")

    if (!authorizationDetails.isAdmin()) {
      throw FForbiddenException(message = "You are not allowed to transfer this recipe!")
    }

    val account =
      accountRepository.findById(form.newOwner)
        ?: throw FNotFoundException(message = "Account not found!")

    recipe.ownedBy = account
    recipe.ownedById = account.id

    // Images are deleted together with their owner
    for (file in recipe.files) {
      file.ownedBy = account
      file.ownedById = account.id
    }

    recipeRepository.persist(recipe)
  }
}
