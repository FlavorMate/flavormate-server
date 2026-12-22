/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.core.cron

import de.flavormate.core.auth.dao.models.SessionEntity
import de.flavormate.core.auth.repositories.AccountSessionRepository
import de.flavormate.features.account.repositories.AccountRepository
import de.flavormate.features.token.daos.TokenEntity
import de.flavormate.features.token.enums.TokenType
import de.flavormate.features.token.repositories.TokenRepository
import de.flavormate.testing.TestAccounts
import io.quarkus.narayana.jta.QuarkusTransaction
import io.quarkus.test.junit.QuarkusTest
import jakarta.inject.Inject
import java.time.Duration
import java.util.UUID
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

@QuarkusTest
class TokenCronTest {
  @Inject lateinit var tokenCron: TokenCron

  @Inject lateinit var tokenRepository: TokenRepository

  @Inject lateinit var sessionRepository: AccountSessionRepository

  @Inject lateinit var accountRepository: AccountRepository

  @Inject lateinit var accounts: TestAccounts

  @Test
  fun `only deletes expired tokens`() {
    val expired = createToken(Duration.ofHours(-1))
    val valid = createToken(Duration.ofHours(1))
    val unlimited = createToken(null)

    tokenCron.run()

    assertThat(exists(expired)).isFalse()
    assertThat(exists(valid)).isTrue()
    assertThat(exists(unlimited)).isTrue()
  }

  @Test
  fun `only deletes expired sessions`() {
    val expired = createSession(Duration.ofMinutes(-1))
    val valid = createSession(Duration.ofMinutes(1))

    tokenCron.run()

    assertThat(sessionExists(expired)).isFalse()
    assertThat(sessionExists(valid)).isTrue()
  }

  private fun createSession(expiresIn: Duration): String {
    val accountId = accounts.create().id

    return QuarkusTransaction.requiringNew().call {
      SessionEntity.create(
          tokenHash = UUID.randomUUID().toString(),
          expiresIn = expiresIn,
          account = accountRepository.findById(accountId)!!,
          userAgent = null,
        )
        .also { sessionRepository.persist(it) }
        .id
    }
  }

  private fun sessionExists(id: String): Boolean = sessionRepository.count("id = ?1", id) > 0

  private fun createToken(duration: Duration?): String {
    val accountId = accounts.create().id
    val hash = UUID.randomUUID().toString()

    QuarkusTransaction.requiringNew().run {
      tokenRepository.persist(
        TokenEntity.create(
          hashedToken = hash,
          type = TokenType.SHARE,
          securedResource = "recipe",
          issuer = accountRepository.findById(accountId),
          duration = duration,
        ),
      )
    }

    return hash
  }

  private fun exists(hash: String): Boolean = tokenRepository.count("id = ?1", hash) > 0
}
