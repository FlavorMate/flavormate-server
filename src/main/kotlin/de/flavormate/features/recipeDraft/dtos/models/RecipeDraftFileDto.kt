/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.recipeDraft.dtos.models

data class RecipeDraftFileDto(
  val id: String,
  /** Position within the images of the draft, starting at 0 without gaps */
  val index: Int,
  val temporary: Boolean,
  val path: String,
)
