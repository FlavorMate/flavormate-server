/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.recipeDraft.dtos.models

import java.time.Instant

interface RecipeDraftDto {
  val id: String
  val version: Long
  val createdOn: Instant
  val lastModifiedOn: Instant
  val label: String?
  val originId: String?
}
