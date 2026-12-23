/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.account.services.id

import de.flavormate.core.auth.services.AuthSessionService
import de.flavormate.exceptions.FConflictException
import de.flavormate.exceptions.FForbiddenException
import de.flavormate.exceptions.FNotFoundException
import de.flavormate.features.account.dtos.models.AccountUpdateDto
import de.flavormate.features.account.repositories.AccountRepository
import de.flavormate.shared.services.AuthorizationDetails
import de.flavormate.utils.ValidatorUtils
import io.quarkus.elytron.security.common.BcryptUtil
import jakarta.enterprise.context.RequestScoped

@RequestScoped
class AccountIdMutationService(
  private val accountRepository: AccountRepository,
  private val authorizationDetails: AuthorizationDetails,
  private val sessionService: AuthSessionService,
) {
  fun putAccountsId(
    id: String,
    form: AccountUpdateDto,
  ) {
    val account =
      accountRepository.findById(id) ?: throw FNotFoundException(message = "Account not found!")

    if (!authorizationDetails.isAdminOrOwner(account)) {
      throw FForbiddenException(message = "You are not allowed to update this account!")
    }

    if (form.diet != null) {
      account.diet = form.diet
    }

    if (form.email != null) {
      val email = form.email.trim()

      // Existing addresses were not always checked
      if (email != account.email) {
        ValidatorUtils.requireEmail(email)

        if (accountRepository.existsByEmailExcept(email = email, id = account.id)) {
          throw FConflictException(message = "Email address is already in use!")
        }

        account.email = email
      }
    }

    if (form.oldPassword != null && form.newPassword != null) {
      if (!BcryptUtil.matches(form.oldPassword.toCharArray(), account.password)) {
        throw FConflictException(message = "Old password does not match!")
      }

      ValidatorUtils.requireSecurePassword(form.newPassword)

      account.password = BcryptUtil.bcryptHash(form.newPassword.toCharArray())
      sessionService.endSessionsAfterPasswordChange(account.id)
    }

    accountRepository.persist(account)
  }
}
