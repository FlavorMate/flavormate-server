/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.recipeDraft.daos.models

/** A group, ingredient or instruction of a draft */
interface RecipeDraftRow {
  val id: String

  /** Position within its list, starting at 0 */
  var index: Int
}
