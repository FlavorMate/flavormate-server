/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.admin.services

import de.flavormate.features.admin.dto.AccountForm
import de.flavormate.features.admin.dto.AccountPasswordForm
import de.flavormate.features.admin.dto.AccountStateForm
import de.flavormate.shared.models.api.Pagination
import jakarta.enterprise.context.RequestScoped
import jakarta.transaction.Transactional

@RequestScoped
class AdminService(
  val mutationService: AdminMutationService,
  val queryService: AdminQueryService,
) {
  // Queries
  fun getAdminAccounts(pagination: Pagination) =
    queryService.getAdminAccounts(pagination = pagination)

  // Mutations
  @Transactional
  fun setPassword(
    id: String,
    form: AccountPasswordForm,
  ) = mutationService.setPassword(id = id, newPassword = form.password)

  @Transactional
  fun setActiveState(
    id: String,
    form: AccountStateForm,
  ) = mutationService.setActiveState(id = id, enabled = form.enabled)

  @Transactional
  fun addRole(
    id: String,
    role: String,
  ) = mutationService.addRole(id = id, role = role)

  @Transactional
  fun removeRole(
    id: String,
    role: String,
  ) = mutationService.removeRole(id = id, role = role)

  @Transactional fun deleteAccount(id: String) = mutationService.deleteAccount(id = id)

  @Transactional
  fun createAccount(form: AccountForm) =
    mutationService.createAccount(
      displayName = form.displayName,
      username = form.username,
      password = form.password,
      email = form.email,
    )
}
