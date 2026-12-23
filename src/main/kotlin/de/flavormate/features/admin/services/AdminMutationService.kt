/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.admin.services

import de.flavormate.core.auth.repositories.AccountSessionRepository
import de.flavormate.core.auth.services.AuthSessionService
import de.flavormate.exceptions.FBadRequestException
import de.flavormate.exceptions.FConflictException
import de.flavormate.exceptions.FForbiddenException
import de.flavormate.exceptions.FNotFoundException
import de.flavormate.features.account.dao.models.AccountEntity
import de.flavormate.features.account.repositories.AccountRepository
import de.flavormate.features.role.enums.RoleTypes
import de.flavormate.features.role.repositories.RoleRepository
import de.flavormate.shared.extensions.findByIdForUpdate
import de.flavormate.shared.services.AccountCreateService
import de.flavormate.shared.services.AuthorizationDetails
import de.flavormate.shared.services.CoverService
import de.flavormate.shared.services.LockService
import de.flavormate.utils.ValidatorUtils
import io.quarkus.elytron.security.common.BcryptUtil
import jakarta.enterprise.context.RequestScoped

@RequestScoped
class AdminMutationService(
  private val accountRepository: AccountRepository,
  private val accountSessionRepository: AccountSessionRepository,
  private val authorizationDetails: AuthorizationDetails,
  private val accountCreateService: AccountCreateService,
  private val coverService: CoverService,
  private val lockService: LockService,
  private val roleRepository: RoleRepository,
  private val sessionService: AuthSessionService,
) {
  fun setPassword(
    id: String,
    newPassword: String,
  ) {
    val account =
      accountRepository.findById(id) ?: throw FNotFoundException(message = "Account not found!")

    if (!authorizationDetails.isAdmin()) {
      throw FForbiddenException(
        message = "You are not allowed to update the password of this account!",
      )
    }

    ValidatorUtils.requireSecurePassword(newPassword)

    account.password = BcryptUtil.bcryptHash(newPassword.toCharArray())
    sessionService.endSessionsAfterPasswordChange(account.id)

    accountRepository.persist(account)
  }

  fun setActiveState(
    id: String,
    enabled: Boolean,
  ) {
    val account = findAccountForUpdate(id)

    if (!authorizationDetails.isAdmin()) {
      throw FForbiddenException(
        message = "You are not allowed to update the state of this account!",
      )
    }

    if (!enabled) requireOtherAdmin(account)

    account.enabled = enabled
    accountRepository.persist(account)
  }

  fun deleteAccount(id: String) {
    if (!authorizationDetails.isAdmin()) {
      throw FForbiddenException(message = "You are not allowed to delete this account!")
    }

    requireOtherAdmin(findAccountForUpdate(id))

    // Everything else is deleted by the database, but sessions block the deletion of their account
    accountSessionRepository.deleteByAccountId(id)
    accountRepository.deleteById(id)
    coverService.updateCovers()
  }

  fun addRole(
    id: String,
    role: String,
  ) {
    val type = requireAssignable(role)
    val account = findAccountForUpdate(id)

    if (account.roles.any { it.role == type }) return

    val entity =
      roleRepository.findByRole(type) ?: throw FNotFoundException(message = "Role not found!")
    account.roles.add(entity)
  }

  /** Sessions stay, because renewing the access token also updates its roles. */
  fun removeRole(
    id: String,
    role: String,
  ) {
    val type = requireAssignable(role)
    val account = findAccountForUpdate(id)

    if (type == RoleTypes.Admin) requireOtherAdmin(account)

    account.roles.removeIf { it.role == type }
  }

  private fun requireAssignable(role: String): RoleTypes {
    if (!authorizationDetails.isAdmin()) {
      throw FForbiddenException(message = "You are not allowed to change the roles of an account!")
    }

    return RoleTypes.assignable.find { it.name == role }
      ?: throw FBadRequestException(
        message = "'role' has to be one of ${RoleTypes.assignable.joinToString()}",
      )
  }

  /** Several requests at the same time have to wait for each other instead of failing. */
  private fun findAccountForUpdate(id: String): AccountEntity =
    accountRepository.findByIdForUpdate(id)
      ?: throw FNotFoundException(message = "Account not found!")

  /** The server creates an admin only if there are no accounts, so one has to remain. */
  private fun requireOtherAdmin(account: AccountEntity) {
    if (account.roles.none { it.role == RoleTypes.Admin }) return

    lockService.lock("admins")
    if (!accountRepository.existsActiveAdminExcept(account.id)) {
      throw FConflictException(
        message = "The last admin cannot be disabled, deleted or lose this role!",
      )
    }
  }

  fun createAccount(
    displayName: String,
    username: String,
    password: String,
    email: String,
  ) {
    if (!authorizationDetails.isAdmin()) {
      throw FForbiddenException(message = "You are not allowed to create an account!")
    }

    ValidatorUtils.requireSecurePassword(password)

    accountCreateService.createAccount(
      username = username,
      displayName = displayName,
      password = password,
      email = ValidatorUtils.requireEmail(email),
      enabled = true,
      verified = true,
    )
  }
}
