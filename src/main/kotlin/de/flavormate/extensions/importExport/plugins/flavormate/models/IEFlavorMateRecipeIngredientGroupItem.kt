/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.flavormate.models

import de.flavormate.extensions.importExport.models.common.IENutrition

/** @param unit Name of the unit in any language */
data class IEFlavorMateRecipeIngredientGroupItem(
  val index: Int,
  val amount: Double?,
  val unit: String?,
  val label: String,
  val nutrition: IENutrition?,
)
