/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.recipeDraft.dtos.models.update

/** A change of a group, ingredient or instruction */
interface RecipeDraftRowUpdateDto {
  val id: String
  val index: Int?

  // CRUD flag
  val delete: Boolean?
}
