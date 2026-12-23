/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.models.ieRecipe

import de.flavormate.extensions.importExport.models.common.IENutrition

/**
 * @param label Amount, unit and name as text.
 * @param grams The weight of the ingredient, null if its unit cannot be converted.
 * @param amount The amount without a unit.
 * @param unit The name of the unit.
 * @param name The label without amount and unit.
 */
data class IERecipeIngredientGroupItem(
  val index: Int,
  val label: String,
  val nutrition: IENutrition?,
  val grams: Double? = null,
  val amount: Double? = null,
  val unit: String? = null,
  val name: String = label,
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
