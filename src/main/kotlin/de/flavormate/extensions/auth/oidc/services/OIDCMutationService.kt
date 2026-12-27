/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.auth.oidc.services

import de.flavormate.configuration.properties.FlavorMateProperties
import de.flavormate.core.auth.models.LoginForm
import de.flavormate.core.auth.models.TokenResponseDao
import de.flavormate.core.auth.services.AuthService
import de.flavormate.exceptions.ErrorCode
import de.flavormate.exceptions.FConflictException
import de.flavormate.exceptions.FForbiddenException
import de.flavormate.exceptions.FNotFoundException
import de.flavormate.extensions.auth.oidc.client.OIDCClient
import de.flavormate.extensions.auth.oidc.dao.models.OIDCMappingEntity
import de.flavormate.extensions.auth.oidc.dto.models.OIDCExchangeForm
import de.flavormate.extensions.auth.oidc.repositories.OIDCMappingRepository
import de.flavormate.extensions.auth.oidc.repositories.OIDCProviderRepository
import de.flavormate.features.account.repositories.AccountRepository
import de.flavormate.shared.services.AuthorizationDetails
import jakarta.enterprise.context.RequestScoped

@RequestScoped
class OIDCMutationService(
  private val accountRepository: AccountRepository,
  private val authService: AuthService,
  private val authorizationDetails: AuthorizationDetails,
  private val flavorMateProperties: FlavorMateProperties,
  private val oidcMappingRepository: OIDCMappingRepository,
  private val oidcProviderRepository: OIDCProviderRepository,
) {
  fun login(): TokenResponseDao {
    requireProviderToken()

    val issuer = authorizationDetails.issuer
    val audiences = authorizationDetails.audiences
    val subject = authorizationDetails.subject

    val mapping =
      oidcMappingRepository.findByIssuerAndAudiencesAndSubject(issuer, audiences, subject)
        ?: throw FNotFoundException(
          "No mapping found for issuer '$issuer' and subject '$subject'",
          code = ErrorCode.LOGIN_NOT_LINKED,
        )

    mapping.name = authorizationDetails.name
    mapping.email = authorizationDetails.email

    return authService.loginOIDC(accountId = mapping.accountId)
  }

  fun link(form: LoginForm): TokenResponseDao {
    requireProviderToken()

    val token = authService.login(form)

    // At this point the credentials are valid
    val account =
      accountRepository.findByUsername(form.username)
        ?: throw FNotFoundException(message = "Account not found")

    val issuer = authorizationDetails.issuer
    val audiences = authorizationDetails.audiences

    val subject = authorizationDetails.subject

    val provider =
      oidcProviderRepository.findByIssuerAndClientIds(issuer, audiences)
        ?: throw FNotFoundException(message = "Provider not found")

    val existing = oidcMappingRepository.findByProviderIdAndSubject(provider.id, subject)

    if (existing != null) {
      if (existing.accountId == account.id) return token

      throw FConflictException(
        message = "This login is already linked to another account",
        code = ErrorCode.LOGIN_ALREADY_LINKED,
      )
    }

    OIDCMappingEntity.create(
        providerId = provider.id,
        subject = subject,
        accountId = account.id,
        name = authorizationDetails.name,
        email = authorizationDetails.email,
      )
      .also { oidcMappingRepository.persist(it) }

    return token
  }

  /** Tokens of the server itself are valid, too, but do not belong to a provider */
  private fun requireProviderToken() {
    if (authorizationDetails.issuer == flavorMateProperties.auth().jwt().issuer()) {
      throw FForbiddenException("The ID token of an identity provider is required")
    }
  }

  fun exchangeToken(form: OIDCExchangeForm): String {
    val provider =
      oidcProviderRepository.findByIssuerAndClientId(form.issuer, form.clientId)
        ?: throw FNotFoundException(message = "Provider not found")

    return OIDCClient.exchangeToken(provider, form)
  }

  fun deleteLink(
    providerId: String,
    subject: String,
  ) {
    val self = authorizationDetails.accountRequired

    val deleted =
      oidcMappingRepository.deleteByAccountIdAndProviderId(
        accountId = self.id,
        providerId = providerId,
        subject = subject,
      )

    if (!deleted) throw FNotFoundException(message = "Link not found!")
  }
}
