/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.models.ieRecipe

import de.flavormate.extensions.importExport.models.common.IENutrition

/** @param grams The weight of the ingredient, null if its unit cannot be converted. */
data class IERecipeIngredientGroupItem(
  val index: Int,
  val label: String,
  val nutrition: IENutrition?,
  val grams: Double? = null,
) {
  /**
   * The nutrition of the whole amount. It is unknown for products of Open Food Facts without a
   * weight.
   */
  fun calculateNutrition(): IENutrition? {
    if (nutrition?.openFoodFactsId.isNullOrBlank()) return nutrition

    return grams?.let { nutrition.multiply(it / 100) }
  }
}
