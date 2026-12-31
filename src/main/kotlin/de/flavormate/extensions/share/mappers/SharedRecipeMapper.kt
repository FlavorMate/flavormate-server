/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.share.mappers

import de.flavormate.extensions.share.models.SharedImage
import de.flavormate.extensions.share.models.SharedIngredient
import de.flavormate.extensions.share.models.SharedIngredientGroup
import de.flavormate.extensions.share.models.SharedInstructionGroup
import de.flavormate.extensions.share.models.SharedInstructionPart
import de.flavormate.extensions.share.models.SharedRecipe
import de.flavormate.extensions.share.models.SharedServing
import de.flavormate.features.category.daos.models.CategoryEntity
import de.flavormate.features.recipe.daos.models.RecipeEntity
import de.flavormate.features.recipe.daos.models.ServingEntity
import de.flavormate.features.recipe.daos.models.ingredient.IngredientEntity
import de.flavormate.features.recipe.daos.models.ingredient.IngredientGroupEntity
import de.flavormate.features.recipe.daos.models.instruction.InstructionGroupEntity
import de.flavormate.shared.enums.Course
import de.flavormate.shared.enums.Diet
import de.flavormate.shared.services.TemplateService
import de.flavormate.utils.DurationUtils
import de.flavormate.utils.beautify
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import org.apache.commons.lang3.StringUtils

class SharedRecipeMapper(
  private val templateService: TemplateService,
) {
  fun map(
    input: RecipeEntity,
    images: List<SharedImage>,
  ): SharedRecipe =
    SharedRecipe(
      id = input.id,
      label = input.label,
      images = images,
      description = input.description,
      prepTime = input.prepTime.takeIf { it.seconds != 0L }?.let { mapDuration(it) },
      cookTime = input.cookTime.takeIf { it.seconds != 0L }?.let { mapDuration(it) },
      restTime = input.restTime.takeIf { it.seconds != 0L }?.let { mapDuration(it) },
      serving = mapServing(input.serving),
      ingredientGroups =
        input.ingredientGroups.sortedBy { it.index }.map { mapIngredientGroup(it) },
      instructionGroups =
        input.instructionGroups.sortedBy { it.index }.map { mapInstructionGroup(it) },
      diet = input.diet,
      dietLabel = mapDiet(input.diet),
      course = input.course,
      courseLabel = mapCourse(input.course),
      categories = input.categories.map { mapCategory(it) },
      tags = input.tags.map { it.label },
      author = input.ownedBy.displayName,
      createdOn = mapDateTime(input.createdOn),
      url = input.url,
    )

  private fun mapDuration(input: Duration): String =
    DurationUtils.beautify(input, templateService.messages)

  private fun mapServing(input: ServingEntity): SharedServing =
    SharedServing(
      amount = input.amount,
      amountLabel = input.amount.beautify(templateService.locale).orEmpty(),
      label = input.label,
    )

  private fun mapIngredientGroup(input: IngredientGroupEntity): SharedIngredientGroup =
    SharedIngredientGroup(
      label = input.label,
      ingredients = input.ingredients.sortedBy { it.index }.map { mapIngredient(it) },
    )

  private fun mapIngredient(input: IngredientEntity): SharedIngredient {
    // The app does not show amounts of 0 either
    val amount = input.amount?.takeIf { it > 0 }

    return SharedIngredient(
      amount = amount,
      amountLabel =
        listOf(amount?.beautify(templateService.locale), input.unit?.getLabel(amount))
          .filter(StringUtils::isNotBlank)
          .joinToString(" "),
      unitOne = input.unit?.getLabel(1.0),
      unitOther = input.unit?.getLabel(2.0),
      label = input.label,
    )
  }

  private fun mapInstructionGroup(input: InstructionGroupEntity): SharedInstructionGroup =
    SharedInstructionGroup(
      label = input.label,
      instructions = input.instructions.sortedBy { it.index }.map { mapInstruction(it.label) },
    )

  /** Amounts in double square brackets, such as `[[250]]`, are scaled with the serving */
  private fun mapInstruction(input: String): List<SharedInstructionPart> = buildList {
    var end = 0
    for (match in AMOUNT_PATTERN.findAll(input)) {
      val amount = match.groupValues[1].replace(',', '.').toDouble()

      add(SharedInstructionPart(input.substring(end, match.range.first)))
      add(SharedInstructionPart(amount.beautify(templateService.locale).orEmpty(), amount))
      end = match.range.last + 1
    }
    add(SharedInstructionPart(input.substring(end)))
  }

  private fun mapDiet(input: Diet): String =
    when (input) {
      Diet.Meat -> templateService.getMessage { it.diet_meat() }
      Diet.Fish -> templateService.getMessage { it.diet_fish() }
      Diet.Vegetarian -> templateService.getMessage { it.diet_vegetarian() }
      Diet.Vegan -> templateService.getMessage { it.diet_vegan() }
    }

  private fun mapCourse(input: Course): String =
    when (input) {
      Course.Appetizer -> templateService.getMessage { it.course_appetizer() }
      Course.Dessert -> templateService.getMessage { it.course_dessert() }
      Course.Drink -> templateService.getMessage { it.course_drink() }
      Course.MainDish -> templateService.getMessage { it.course_mainDish() }
      Course.SideDish -> templateService.getMessage { it.course_sideDish() }
      Course.Bakery -> templateService.getMessage { it.course_bakery() }
    }

  private fun mapCategory(input: CategoryEntity): String =
    input.localizations
      .filter { it.id.language == templateService.locale.language }
      .firstNotNullOf { it.value }

  private fun mapDateTime(input: Instant): String {
    val formatter =
      DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(templateService.locale)
    return formatter.format(input.atZone(ZoneId.systemDefault()))
  }

  companion object {
    /** Everything else in brackets is part of the text */
    private val AMOUNT_PATTERN = Regex("""\[\[\s*(\d+(?:[.,]\d+)?)\s*]]""")
  }
}
