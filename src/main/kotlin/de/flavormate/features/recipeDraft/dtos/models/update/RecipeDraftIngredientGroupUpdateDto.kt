/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.recipeDraft.dtos.models.update

import java.util.*

data class RecipeDraftIngredientGroupUpdateDto(
  override val id: String,
  val label: Optional<String>?,
  override val index: Int?,
  val ingredients: List<RecipeDraftIngredientGroupItemUpdateDto>?,
  override val delete: Boolean?,
) : RecipeDraftRowUpdateDto
