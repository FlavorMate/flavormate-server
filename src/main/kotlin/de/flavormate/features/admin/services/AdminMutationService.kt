/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.admin.services

import de.flavormate.core.auth.repositories.AccountSessionRepository
import de.flavormate.core.auth.services.AuthSessionService
import de.flavormate.exceptions.FForbiddenException
import de.flavormate.exceptions.FNotFoundException
import de.flavormate.features.account.repositories.AccountRepository
import de.flavormate.shared.services.AccountCreateService
import de.flavormate.shared.services.AuthorizationDetails
import de.flavormate.shared.services.CoverService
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

  fun toggleActiveState(id: String) {
    val account =
      accountRepository.findById(id) ?: throw FNotFoundException(message = "Account not found!")

    if (!authorizationDetails.isAdmin()) {
      throw FForbiddenException(
        message = "You are not allowed to update the state of this account!",
      )
    }

    account.enabled = !account.enabled

    accountRepository.persist(account)
  }

  fun deleteAccount(id: String) {
    if (!authorizationDetails.isAdmin()) {
      throw FForbiddenException(message = "You are not allowed to delete this account!")
    }

    // Everything else is deleted by the database, but sessions block the deletion of their account
    accountSessionRepository.deleteByAccountId(id)
    accountRepository.deleteById(id)

    coverService.updateCovers()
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
