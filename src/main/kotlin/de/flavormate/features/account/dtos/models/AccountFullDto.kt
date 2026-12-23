/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.account.dtos.models

import de.flavormate.shared.enums.Diet
import java.time.Instant

data class AccountFullDto(
  override val id: String,
  override val displayName: String,
  override val username: String,
  override val avatar: AccountFileDto? = null,
  val diet: Diet,
  val email: String,
  val enabled: Boolean,
  val verified: Boolean,
  val firstLogin: Boolean,
  val createdOn: Instant,
  val lastActivity: Instant?,
  val roles: List<String>,
) : AccountDto
