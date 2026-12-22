/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.core.auth

import de.flavormate.core.auth.services.AuthTokenService
import de.flavormate.features.account.repositories.AccountRepository
import de.flavormate.features.recipe.daos.models.RecipeEntity
import de.flavormate.testing.TestAccounts
import io.quarkus.narayana.jta.QuarkusTransaction
import io.quarkus.test.junit.QuarkusTest
import io.smallrye.jwt.auth.principal.JWTParser
import jakarta.inject.Inject
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

@QuarkusTest
class AuthTokenServiceTest {
  @Inject lateinit var service: AuthTokenService

  @Inject lateinit var accountRepository: AccountRepository

  @Inject lateinit var accounts: TestAccounts

  @Inject lateinit var jwtParser: JWTParser

  @Test
  fun `every token has exactly the role of its purpose`() {
    val accountId = accounts.create().id
    val recipe = RecipeEntity()

    val tokens =
      QuarkusTransaction.requiringNew().call {
        val account = accountRepository.findById(accountId)!!
        mapOf(
          "Reset" to service.createAndSaveResetToken(account),
          "Verify" to service.createAndSaveVerifyToken(account),
          "Bring" to service.createAndSaveBringToken(account, recipe),
          "Share" to service.createAndSaveShareToken(account, recipe),
        )
      }

    for ((role, token) in tokens) {
      val jwt = jwtParser.parse(token)

      assertThat(jwt.groups).containsExactly(role)
      assertThat(jwt.subject).isEqualTo(accountId)
    }
  }

  @Test
  fun `tokens only give access to their resource`() {
    val recipe = RecipeEntity()
    val token = createShareToken(recipe)

    assertThat(service.validateAccess(token, recipe.id)).isTrue()
    assertThat(service.validateAccess(token, "other-recipe")).isFalse()
    assertThat(service.validateAccess("unknown-token", recipe.id)).isFalse()
  }

  @Test
  fun `tokens can be revoked`() {
    val token = createShareToken(RecipeEntity())
    assertThat(service.isRevoked(token)).isFalse()

    val revoked = QuarkusTransaction.requiringNew().call { service.revokeJWT(token) }

    assertThat(revoked).isTrue()
    // Uses a new persistence context, as a request would
    val isRevoked = QuarkusTransaction.requiringNew().call { service.isRevoked(token) }
    assertThat(isRevoked).isTrue()
  }

  @Test
  fun `unknown tokens count as revoked`() {
    assertThat(service.isRevoked("unknown-token")).isTrue()
    assertThat(QuarkusTransaction.requiringNew().call { service.revokeJWT("unknown") }).isFalse()
  }

  private fun createShareToken(recipe: RecipeEntity): String {
    val accountId = accounts.create().id

    return QuarkusTransaction.requiringNew().call {
      service.createAndSaveShareToken(accountRepository.findById(accountId)!!, recipe)
    }
  }
}
