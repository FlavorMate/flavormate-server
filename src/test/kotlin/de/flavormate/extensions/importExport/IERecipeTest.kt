/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport

import de.flavormate.extensions.importExport.models.common.IENutrition
import de.flavormate.extensions.importExport.models.ieRecipe.IERecipe
import de.flavormate.extensions.importExport.models.ieRecipe.IERecipeIngredientGroup
import de.flavormate.extensions.importExport.models.ieRecipe.IERecipeIngredientGroupItem
import de.flavormate.extensions.importExport.models.ieRecipe.IERecipeServing
import de.flavormate.shared.enums.Course
import de.flavormate.shared.enums.Diet
import de.flavormate.shared.enums.Language
import java.time.Duration
import java.time.Instant
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class IERecipeTest {
  @Test
  fun `adds up the nutrition of all ingredients`() {
    val nutrition =
      createRecipe(
          IENutrition.empty.copy(energyKcal = 100.0, fat = 1.5),
          null,
          IENutrition.empty.copy(energyKcal = 50.0),
        )
        .calculateNutrition()

    assertThat(nutrition?.energyKcal).isEqualTo(150.0)
    assertThat(nutrition?.fat).isEqualTo(1.5)
    // Unknown is not the same as zero
    assertThat(nutrition?.salt).isNull()
  }

  @Test
  fun `recipes without nutrition return none`() {
    assertThat(createRecipe(null, IENutrition.empty).calculateNutrition()).isNull()
  }

  private fun createRecipe(vararg nutrition: IENutrition?) =
    IERecipe(
      language = Language.EN,
      id = "id",
      cookTime = Duration.ZERO,
      course = Course.MainDish,
      description = null,
      diet = Diet.Vegan,
      label = "Recipe",
      prepTime = Duration.ZERO,
      restTime = Duration.ZERO,
      serving = IERecipeServing(1.0, "portion"),
      instructionGroups = listOf(),
      ingredientGroups =
        nutrition.mapIndexed { index, it ->
          IERecipeIngredientGroup(null, index, listOf(IERecipeIngredientGroupItem(0, "Item", it)))
        },
      categories = listOf(),
      tags = listOf(),
      files = listOf(),
      cover = null,
      url = null,
      author = "author",
      createdOn = Instant.EPOCH,
      lastModifiedOn = Instant.EPOCH,
    )
}
