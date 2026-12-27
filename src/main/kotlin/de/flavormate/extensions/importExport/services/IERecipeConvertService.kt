/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.services

import de.flavormate.extensions.importExport.models.common.IENutrition
import de.flavormate.extensions.importExport.models.ieRecipe.*
import de.flavormate.features.category.daos.models.CategoryEntity
import de.flavormate.features.recipe.daos.models.NutritionEntity
import de.flavormate.features.recipe.daos.models.RecipeEntity
import de.flavormate.features.recipe.daos.models.RecipeFileEntity
import de.flavormate.features.recipe.daos.models.ServingEntity
import de.flavormate.features.recipe.daos.models.ingredient.IngredientEntity
import de.flavormate.features.recipe.daos.models.ingredient.IngredientGroupEntity
import de.flavormate.features.recipe.daos.models.instruction.InstructionEntity
import de.flavormate.features.recipe.daos.models.instruction.InstructionGroupEntity
import de.flavormate.features.unit.daos.models.UnitRefEntity
import de.flavormate.features.unit.repositories.UnitConversionRepository
import de.flavormate.shared.enums.FilePath
import de.flavormate.shared.enums.ImageResolution
import de.flavormate.shared.enums.Language
import de.flavormate.shared.services.FileService
import de.flavormate.shared.services.LanguageDetectorService
import de.flavormate.utils.beautify
import jakarta.enterprise.context.RequestScoped
import jakarta.transaction.Transactional
import java.io.File
import kotlin.io.path.exists
import org.apache.commons.lang3.StringUtils

@RequestScoped
class IERecipeConvertService(
  private val fileService: FileService,
  private val languageDetectorService: LanguageDetectorService,
  private val unitConversionRepository: UnitConversionRepository,
) {
  @Transactional
  fun convert(input: RecipeEntity): IERecipe {
    val language = getLanguage(input.instructionGroups) ?: Language.EN

    return IERecipe(
      language = language,
      id = input.id,
      cookTime = input.cookTime,
      course = input.course,
      description = input.description,
      diet = input.diet,
      label = input.label,
      prepTime = input.prepTime,
      restTime = input.restTime,
      serving = mapServing(input.serving),
      instructionGroups =
        input.instructionGroups.sortedBy { it.index }.map { mapInstructionGroup(it) },
      ingredientGroups =
        input.ingredientGroups.sortedBy { it.index }.map { mapIngredientGroup(it) },
      categories = input.categories.map { mapCategory(it, language) },
      tags = input.tags.map { it.label },
      files = input.sortedFiles.mapNotNull { mapFile(it) },
      cover = input.coverFile?.let { mapFile(it) },
      url = input.url,
      author = input.ownedBy.displayName,
      createdOn = input.createdOn,
      lastModifiedOn = input.lastModifiedOn,
    )
  }

  private fun getLanguage(input: List<InstructionGroupEntity>): Language? {
    val text = input.flatMap { it.instructions }.joinToString("\n") { it.label }
    return languageDetectorService.getLanguage(text)
  }

  private fun mapCategory(
    input: CategoryEntity,
    language: Language,
  ): String {
    input.translate(language.value)
    return input.label
  }

  private fun mapServing(input: ServingEntity): IERecipeServing =
    IERecipeServing(amount = input.amount, label = input.label)

  private fun mapInstructionGroup(input: InstructionGroupEntity): IERecipeInstructionGroup =
    IERecipeInstructionGroup(
      label = input.label,
      index = input.index,
      instructions = input.instructions.sortedBy { it.index }.map { mapInstructionGroupItem(it) },
    )

  private fun mapInstructionGroupItem(input: InstructionEntity): IERecipeInstructionGroupItem =
    IERecipeInstructionGroupItem(label = input.label, index = input.index)

  private fun mapIngredientGroup(input: IngredientGroupEntity): IERecipeIngredientGroup =
    IERecipeIngredientGroup(
      label = input.label,
      index = input.index,
      ingredients = input.ingredients.sortedBy { it.index }.map { mapIngredientGroupItem(it) },
    )

  private fun mapIngredientGroupItem(input: IngredientEntity): IERecipeIngredientGroupItem {
    val amountLabel: String? = input.amount?.beautify

    val unitLabel = input.unit?.getLongLabel(input.amount)

    val label =
      listOfNotNull(amountLabel, unitLabel, input.label)
        .filter(StringUtils::isNotBlank)
        .joinToString(" ")

    return IERecipeIngredientGroupItem(
      label = label,
      index = input.index,
      nutrition = input.nutrition?.let { mapNutrition(it) }?.takeUnless { it.isEmpty },
      grams = getGrams(input),
      amount = input.amount,
      unit = input.unit?.labelSg,
      name = input.label,
    )
  }

  private fun getGrams(input: IngredientEntity): Double? {
    val amount = input.amount ?: return null
    val unitRef = input.unit?.unitRef?.id ?: return null

    if (unitRef == UnitRefEntity.GRAM_ID) return amount

    return unitConversionRepository.findFactor(unitRef, UnitRefEntity.GRAM_ID)?.times(amount)
  }

  private fun mapNutrition(input: NutritionEntity): IENutrition {
    val product = input.openFoodFactsId

    if (product != null) {
      return IENutrition(
        openFoodFactsId = product.id,
        carbohydrates = product.carbohydrates,
        energyKcal = product.energyKcal,
        fat = product.fat,
        saturatedFat = product.saturatedFat,
        sugars = product.sugars,
        fiber = product.fiber,
        proteins = product.proteins,
        salt = product.salt,
        sodium = product.sodium,
      )
    }

    return IENutrition(
      openFoodFactsId = null,
      carbohydrates = input.carbohydrates,
      energyKcal = input.energyKcal,
      fat = input.fat,
      saturatedFat = input.saturatedFat,
      sugars = input.sugars,
      fiber = input.fiber,
      proteins = input.proteins,
      salt = input.salt,
      sodium = input.sodium,
    )
  }

  private fun mapFile(input: RecipeFileEntity): File? {
    val filePath =
      fileService.readPath(FilePath.Recipe, input.id).resolve(ImageResolution.Original.path)

    return filePath.takeIf { it.exists() }?.toFile()
  }
}
