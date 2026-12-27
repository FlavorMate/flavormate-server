/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.auth.oidc

import de.flavormate.configuration.properties.FlavorMateProperties
import de.flavormate.core.auth.models.LoginForm
import de.flavormate.core.auth.models.TokenResponseDao
import de.flavormate.core.auth.services.AuthService
import de.flavormate.exceptions.FConflictException
import de.flavormate.exceptions.FUnauthorizedException
import de.flavormate.extensions.auth.oidc.dao.models.OIDCProviderEntity
import de.flavormate.extensions.auth.oidc.repositories.OIDCMappingRepository
import de.flavormate.extensions.auth.oidc.repositories.OIDCProviderRepository
import de.flavormate.extensions.auth.oidc.services.OIDCMutationService
import de.flavormate.features.account.repositories.AccountRepository
import de.flavormate.shared.services.AuthorizationDetails
import de.flavormate.testing.TestAccount
import de.flavormate.testing.TestAccounts
import io.quarkus.narayana.jta.QuarkusTransaction
import io.quarkus.test.junit.QuarkusTest
import jakarta.inject.Inject
import java.util.UUID
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

/** Uses the database, but a made-up token, because the tests have no identity provider */
@QuarkusTest
class OIDCLinkTest {
  @Inject lateinit var accounts: TestAccounts

  @Inject lateinit var accountRepository: AccountRepository

  @Inject lateinit var mappingRepository: OIDCMappingRepository

  @Inject lateinit var providerRepository: OIDCProviderRepository

  @Inject lateinit var properties: FlavorMateProperties

  private val issuer = "https://${UUID.randomUUID()}.example.com"

  private val tokens = TokenResponseDao.create("access", 300, "refresh")

  private lateinit var providerId: String

  @BeforeEach
  fun createProvider() {
    providerId =
      QuarkusTransaction.requiringNew().call {
        OIDCProviderEntity.create(issuer, "client")
          .apply {
            label = "Provider"
            // Only lists of providers check this, see OIDCControllerTest
            enabled = false
            urlDiscoveryFullEndpoint = issuer
            urlTokenEndpoint = issuer
          }
          .also { providerRepository.persist(it) }
          .id
      }
  }

  @Test
  fun `a login belongs to only one account`() {
    val first = accounts.create()
    val second = accounts.create()

    assertThat(link(first, "anna")).isEqualTo(tokens)
    assertThatThrownBy { link(second, "anna") }.isInstanceOf(FConflictException::class.java)

    assertThat(linkedAccounts("anna")).containsExactly(first.id)
  }

  @Test
  fun `linking the same account again changes nothing`() {
    val account = accounts.create()

    repeat(2) { assertThat(link(account, "anna")).isEqualTo(tokens) }

    assertThat(linkedAccounts("anna")).containsExactly(account.id)
  }

  @Test
  fun `an account can have several logins`() {
    val account = accounts.create()

    link(account, "anna")
    link(account, "anna-2")

    assertThat(linkedAccounts("anna") + linkedAccounts("anna-2"))
      .containsExactly(account.id, account.id)
  }

  @Test
  fun `unknown usernames are rejected like wrong passwords`() {
    assertThatThrownBy { link(TestAccount("", "unknown", ""), "anna") }
      .isInstanceOf(FUnauthorizedException::class.java)
  }

  private fun linkedAccounts(subject: String): List<String> =
    QuarkusTransaction.requiringNew().call {
      mappingRepository.list("providerId = ?1 and subject = ?2", providerId, subject).map {
        it.accountId
      }
    }

  private fun link(
    account: TestAccount,
    subject: String,
  ): TokenResponseDao {
    val form = LoginForm(account.username, account.password)
    val token = mock(AuthorizationDetails::class.java)
    `when`(token.issuer).thenReturn(issuer)
    `when`(token.audiences).thenReturn(setOf("client"))
    `when`(token.subject).thenReturn(subject)
    val authService = mock(AuthService::class.java)
    if (account.id.isEmpty()) {
      `when`(authService.login(form)).thenThrow(FUnauthorizedException("Wrong"))
    } else {
      `when`(authService.login(form)).thenReturn(tokens)
    }
    val service =
      OIDCMutationService(
        accountRepository = accountRepository,
        authService = authService,
        authorizationDetails = token,
        flavorMateProperties = properties,
        oidcMappingRepository = mappingRepository,
        oidcProviderRepository = providerRepository,
      )

    return QuarkusTransaction.requiringNew().call { service.link(form) }
  }
}
