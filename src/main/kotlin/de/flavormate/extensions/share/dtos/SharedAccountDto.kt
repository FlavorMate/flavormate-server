/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.share.dtos

import de.flavormate.features.account.dtos.models.AccountNameDto

data class SharedAccountDto(
  override val displayName: String,
) : AccountNameDto
