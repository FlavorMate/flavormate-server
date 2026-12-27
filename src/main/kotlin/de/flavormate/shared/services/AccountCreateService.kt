/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.shared.services

import de.flavormate.exceptions.ErrorCode
import de.flavormate.exceptions.FConflictException
import de.flavormate.exceptions.FNotFoundException
import de.flavormate.features.account.dao.models.AccountEntity
import de.flavormate.features.account.repositories.AccountRepository
import de.flavormate.features.role.enums.RoleTypes
import de.flavormate.features.role.repositories.RoleRepository
import de.flavormate.features.token.repositories.TokenRepository
import de.flavormate.utils.ValidatorUtils
import io.quarkus.elytron.security.common.BcryptUtil
import jakarta.enterprise.context.RequestScoped

@RequestScoped
class AccountCreateService(
  private val accountRepository: AccountRepository,
  private val lockService: LockService,
  private val roleRepository: RoleRepository,
  private val tokenRepository: TokenRepository,
) {
  /**
   * Creates an account.
   *
   * Replaces registrations with the same username or email address if their verification link has
   * expired. They could never be used otherwise, because the link cannot be sent again.
   */
  fun createAccount(
    username: String,
    displayName: String,
    password: String,
    email: String,
    enabled: Boolean = false,
    verified: Boolean = false,
  ): AccountEntity {
    val username = ValidatorUtils.requireNotBlank(username, "username")
    val displayName = ValidatorUtils.requireNotBlank(displayName, "displayName")

    // The database would accept names that differ only in their case
    lockService.lock(username, email)

    val existing = accountRepository.findAllByUsernameOrEmail(username = username, email = email)

    if (!existing.all(::isExpiredRegistration)) {
      throw FConflictException(message = "Account already exists!", code = ErrorCode.ACCOUNT_EXISTS)
    }

    if (existing.isNotEmpty()) {
      existing.forEach(accountRepository::delete)
      // Hibernate would otherwise create the new account before deleting the old one
      accountRepository.flush()
    }

    val roleUser =
      roleRepository.findByRole(RoleTypes.User)
        ?: throw FNotFoundException(message = "Role not found!")
    val roleImport =
      roleRepository.findByRole(RoleTypes.Import)
        ?: throw FNotFoundException(message = "Role not found!")
    val roleExport =
      roleRepository.findByRole(RoleTypes.Export)
        ?: throw FNotFoundException(message = "Role not found!")

    return AccountEntity()
      .apply {
        this.displayName = displayName
        this.username = username
        this.email = email
        this.password = BcryptUtil.bcryptHash(password.toCharArray())
        this.enabled = enabled
        this.verified = verified
        this.roles = mutableSetOf(roleUser, roleImport, roleExport)
        this.ownedBy = this
      }
      .also { accountRepository.persist(it) }
  }

  /**
   * While the link is valid, the account must not be replaced. Somebody else could otherwise change
   * the password before the owner of the email address opens it.
   *
   * Unverified accounts cannot log in, but admins can transfer recipes to them.
   */
  private fun isExpiredRegistration(account: AccountEntity): Boolean =
    !account.verified &&
      account.sessions.isEmpty() &&
      account.recipes.isEmpty() &&
      account.stories.isEmpty() &&
      account.books.isEmpty() &&
      !tokenRepository.existsValidVerifyToken(account.id)
}
