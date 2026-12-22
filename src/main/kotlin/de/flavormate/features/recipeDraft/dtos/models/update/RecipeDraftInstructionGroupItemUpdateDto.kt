/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.recipeDraft.dtos.models.update

import java.util.*

data class RecipeDraftInstructionGroupItemUpdateDto(
  override val id: String,
  override val index: Int?,
  val label: Optional<String>?,
  override val delete: Boolean?,
) : RecipeDraftRowUpdateDto
