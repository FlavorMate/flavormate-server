/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.core.cron

import de.flavormate.exceptions.FNotFoundException
import de.flavormate.features.account.repositories.AccountRepository
import de.flavormate.features.role.enums.RoleTypes
import de.flavormate.features.role.models.RoleEntity
import de.flavormate.features.role.repositories.RoleRepository
import io.quarkus.logging.Log
import io.quarkus.runtime.Startup
import jakarta.enterprise.context.ApplicationScoped
import jakarta.transaction.Transactional

@ApplicationScoped
class AccountCron(
  private val accountRepository: AccountRepository,
  private val roleRepository: RoleRepository,
) {
  @Startup
  @Transactional
  fun addIERoles() {
    val roleImport =
      roleRepository.findByRole(RoleTypes.Import)
        ?: throw FNotFoundException(message = "Role not found!")

    val roleExport =
      roleRepository.findByRole(RoleTypes.Export)
        ?: throw FNotFoundException(message = "Role not found!")

    assignMissingRole(roleImport, RoleTypes.Import)
    assignMissingRole(roleExport, RoleTypes.Export)
  }

  private fun assignMissingRole(
    role: RoleEntity,
    type: RoleTypes,
  ) {
    // Load all accounts at once: assigning the role removes them from the query result, so paging
    // would skip accounts
    val accounts = accountRepository.findByNoRole(type).list()

    if (accounts.isEmpty()) return

    Log.info("Assigning role $type to users that dont have it yet")

    for (account in accounts) {
      account.roles.add(role)
      accountRepository.persist(account)
      Log.info("Assigned role $type to user: ${account.username}")
    }
  }
}
