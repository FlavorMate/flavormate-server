/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.core.auth.dtos.models

import java.time.Instant

data class SessionDto(
  val id: String,
  val createdAt: Instant,
  val lastModifiedAt: Instant,
  val expiresAt: Instant,
  val revoked: Boolean,
  val userAgent: String?,
)
