/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.recipeDraft.dtos.models.update

import java.util.*

data class RecipeDraftIngredientGroupItemUpdateDto(
  override val id: String,
  override val index: Int?,
  val amount: Optional<Double>?,
  val label: Optional<String>?,
  val unit: Optional<String>?,
  val nutrition: RecipeDraftIngredientGroupItemNutritionUpdateDto?,
  override val delete: Boolean?,
) : RecipeDraftRowUpdateDto
