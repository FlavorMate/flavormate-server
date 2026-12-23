/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.flavormate.services.importer

import de.flavormate.exceptions.ErrorCode
import de.flavormate.exceptions.FBadRequestException
import de.flavormate.extensions.importExport.models.ieRecipeDraft.*
import de.flavormate.extensions.importExport.plugins.flavormate.models.*
import de.flavormate.utils.ValidatorUtils
import java.io.File

class IEPluginFlavorMateImporter {
  /** Sorts all rows by their index, as older exports contain them in any order. */
  fun import(
    input: IEFlavorMateRecipe,
    files: List<File>?,
  ): IERecipeDraft {
    val version = input.version ?: 1
    if (version > IEFlavorMateRecipe.VERSION) {
      throw FBadRequestException(
        message = "The file has the format version $version and needs a newer server!",
        code = ErrorCode.FILE_VERSION_UNSUPPORTED,
      )
    }

    return IERecipeDraft(
      language = input.language,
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
        input.ingredientGroups.sortedBy { it.index }.map { mapIngredientGroup(it, version) },
      categories = input.categories,
      tags = input.tags,
      files = files ?: emptyList(),
      cover = files?.find { it.name == input.cover },
      url = input.url,
    )
  }

  private fun mapServing(input: IEFlavorMateRecipeServing) =
    IERecipeDraftServing(amount = input.amount, label = input.label)

  private fun mapInstructionGroup(input: IEFlavorMateRecipeInstructionGroup) =
    IERecipeDraftInstructionGroup(
      index = input.index,
      label = input.label,
      instructions = input.instructions.sortedBy { it.index }.map { mapInstructionGroupItem(it) },
    )

  private fun mapInstructionGroupItem(input: IEFlavorMateRecipeInstructionGroupItem) =
    IERecipeDraftInstructionGroupItem(index = input.index, label = input.label)

  private fun mapIngredientGroup(
    input: IEFlavorMateRecipeIngredientGroup,
    version: Int,
  ) =
    IERecipeDraftIngredientGroup(
      index = input.index,
      label = input.label,
      ingredients =
        input.ingredients.sortedBy { it.index }.map { mapIngredientGroupItem(it, version) },
    )

  private fun mapIngredientGroupItem(
    input: IEFlavorMateRecipeIngredientGroupItem,
    version: Int,
  ) =
    IERecipeDraftIngredientGroupItem(
      index = input.index,
      label = input.label,
      nutrition = input.nutrition,
      isText = version == 1,
      amount = ValidatorUtils.requireNotNegative(input.amount, "amount"),
      unit = input.unit,
    )
}
