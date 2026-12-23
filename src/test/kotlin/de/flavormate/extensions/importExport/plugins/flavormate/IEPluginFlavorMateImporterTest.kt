/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.flavormate

import de.flavormate.extensions.importExport.plugins.flavormate.models.IEFlavorMateRecipe
import de.flavormate.extensions.importExport.plugins.flavormate.models.IEFlavorMateRecipeIngredientGroup
import de.flavormate.extensions.importExport.plugins.flavormate.models.IEFlavorMateRecipeIngredientGroupItem
import de.flavormate.extensions.importExport.plugins.flavormate.models.IEFlavorMateRecipeInstructionGroup
import de.flavormate.extensions.importExport.plugins.flavormate.models.IEFlavorMateRecipeInstructionGroupItem
import de.flavormate.extensions.importExport.plugins.flavormate.models.IEFlavorMateRecipeServing
import de.flavormate.extensions.importExport.plugins.flavormate.services.importer.IEPluginFlavorMateImporter
import de.flavormate.shared.enums.Course
import de.flavormate.shared.enums.Diet
import de.flavormate.shared.enums.Language
import java.time.Duration
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class IEPluginFlavorMateImporterTest {
  /** Exports of older versions list the rows in any order, but with the right index */
  @Test
  fun `rows are sorted by their index`() {
    val order = listOf(2, 0, 1)
    val recipe =
      IEFlavorMateRecipe(
        version = null,
        language = Language.EN,
        cookTime = Duration.ZERO,
        course = Course.MainDish,
        description = null,
        diet = Diet.Vegan,
        label = "Soup",
        prepTime = Duration.ZERO,
        restTime = Duration.ZERO,
        serving = IEFlavorMateRecipeServing(1.0, "portion"),
        ingredientGroups =
          order.map { group ->
            IEFlavorMateRecipeIngredientGroup(
              "$group",
              group,
              order.map { IEFlavorMateRecipeIngredientGroupItem(it, null, null, "$it", null) },
            )
          },
        instructionGroups =
          order.map { group ->
            IEFlavorMateRecipeInstructionGroup(
              "$group",
              group,
              order.map { IEFlavorMateRecipeInstructionGroupItem("$it", it) },
            )
          },
        categories = listOf(),
        tags = listOf(),
        url = null,
      )

    val draft = IEPluginFlavorMateImporter().import(recipe, null)

    val sorted = listOf("0", "1", "2")
    assertThat(draft.ingredientGroups.map { it.label }).isEqualTo(sorted)
    assertThat(draft.ingredientGroups[0].ingredients.map { it.label }).isEqualTo(sorted)
    assertThat(draft.instructionGroups.map { it.label }).isEqualTo(sorted)
    assertThat(draft.instructionGroups[0].instructions.map { it.label }).isEqualTo(sorted)
  }
}
