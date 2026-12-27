/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.models.ieRecipeDraft

import de.flavormate.extensions.importExport.models.common.IENutrition

/**
 * @param isText Whether amount and unit have to be read from the [label]. Otherwise it is only the
 *   name of the ingredient.
 */
data class IERecipeDraftIngredientGroupItem(
  val index: Int,
  val label: String?,
  val nutrition: IENutrition?,
  val isText: Boolean = true,
  val amount: Double? = null,
  val unit: String? = null,
)
