/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.core.auth.services

import de.flavormate.core.auth.models.LoginForm
import de.flavormate.core.auth.models.TokenResponseDao
import de.flavormate.exceptions.ErrorCode
import de.flavormate.exceptions.FNotFoundException
import de.flavormate.exceptions.FUnauthorizedException
import de.flavormate.features.account.dao.models.AccountEntity
import de.flavormate.features.account.repositories.AccountRepository
import de.flavormate.shared.models.api.Pagination
import de.flavormate.shared.services.AuthorizationDetails
import io.quarkus.elytron.security.common.BcryptUtil
import jakarta.enterprise.context.ApplicationScoped
import jakarta.transaction.Transactional
import java.util.UUID

@ApplicationScoped
class AuthService(
  private val accountRepository: AccountRepository,
  private val authorizationDetails: AuthorizationDetails,
  private val sessionService: AuthSessionService,
) {
  private val unknownAccountPassword =
    BcryptUtil.bcryptHash(UUID.randomUUID().toString().toCharArray())

  @Transactional
  fun login(loginForm: LoginForm): TokenResponseDao {
    val account = accountRepository.findByUsername(loginForm.username)

    // Also for unknown usernames, otherwise the faster answer would reveal them
    val matches =
      BcryptUtil.matches(
        loginForm.password.toCharArray(),
        account?.password ?: unknownAccountPassword,
      )

    if (account == null || !matches) {
      throw FUnauthorizedException(
        message = "Invalid username or password",
        code = ErrorCode.CREDENTIALS_INVALID,
      )
    }

    // Only for those who know the password, because it reveals that the account exists
    requireActive(account)

    return sessionService.login(account)
  }

  @Transactional
  fun loginOIDC(accountId: String): TokenResponseDao {
    val account =
      accountRepository.findById(accountId)
        ?: throw FNotFoundException(message = "Account with id $accountId not found")

    requireActive(account)

    return sessionService.login(account)
  }

  @Transactional fun logout() = sessionService.logout()

  @Transactional fun logoutAll() = sessionService.logoutAll()

  @Transactional
  fun renewRefreshToken(): TokenResponseDao {
    val account = authorizationDetails.accountRequired

    // The account might have been disabled since the login
    requireActive(account)

    val jwt = authorizationDetails.token
    // Generate new tokens
    return sessionService.refreshToken(jwt, account)
  }

  fun getAllSessions(pagination: Pagination) = sessionService.getAllSessions(pagination)

  @Transactional fun deleteSession(id: String) = sessionService.deleteSession(id = id)

  @Transactional fun deleteAllSessionsButCurrent() = sessionService.deleteAllSessionsButCurrent()

  private fun requireActive(account: AccountEntity) {
    if (!account.enabled) {
      throw FUnauthorizedException(
        message = "Account not enabled by an administrator yet",
        code = ErrorCode.ACCOUNT_NOT_ENABLED,
      )
    }
    if (!account.verified) {
      throw FUnauthorizedException(
        message = "Account not validated. Please check your email",
        code = ErrorCode.ACCOUNT_NOT_VERIFIED,
      )
    }
  }
}
