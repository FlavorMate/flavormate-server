/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.account.dtos.models

interface AccountDto : AccountNameDto {
  val id: String
  val username: String
  val avatar: AccountFileDto?
}
