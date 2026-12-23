/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.recipeDraft.dtos.models

import java.time.Instant

data class RecipeDraftDtoPreview(
  override val id: String,
  override val version: Long,
  override val createdOn: Instant,
  override val lastModifiedOn: Instant,
  override val label: String? = null,
  override val originId: String? = null,
) : RecipeDraftDto
