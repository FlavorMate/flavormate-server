/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.urlShortener

import de.flavormate.core.cron.TokenCron
import de.flavormate.features.token.repositories.TokenRepository
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.SERVER_URL
import de.flavormate.testing.TestAccounts
import de.flavormate.testing.createRecipe
import de.flavormate.testing.getJson
import de.flavormate.testing.givenToken
import de.flavormate.testing.login
import de.flavormate.utils.JwtUtils
import io.quarkus.narayana.jta.QuarkusTransaction
import io.quarkus.test.junit.QuarkusTest
import io.restassured.RestAssured.given
import jakarta.inject.Inject
import java.time.Instant
import javax.sql.DataSource
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@QuarkusTest
class ShortenerTest {
  @Inject lateinit var accounts: TestAccounts

  @Inject lateinit var dataSource: DataSource

  @Inject lateinit var tokenCron: TokenCron

  @Inject lateinit var tokenRepository: TokenRepository

  private lateinit var token: String

  @BeforeEach
  fun createAccount() {
    token = login(accounts.create()).access
  }

  @Test
  fun `redirects to the original path`() {
    val recipeId = createRecipe(token)
    val link = share(recipeId)

    val location = follow(link).statusCode(308).extract().header("Location")

    assertThat(location).startsWith("$SERVER_URL/v3/share/").endsWith("/$recipeId/web")
    given().get(location.removePrefix(SERVER_URL)).then().statusCode(200)
  }

  @Test
  fun `reports unknown urls as not found`() {
    given().get("/s/unknown").then().statusCode(404)
  }

  /** Whoever gets hold of the database or a backup must not be able to open the links */
  @Test
  fun `the database reveals neither the link nor its token`() {
    val link = share(createRecipe(token))
    val shareToken = tokenOf(link)

    val rows =
      dataSource.connection.use { connection ->
        connection
          .createStatement()
          .executeQuery("SELECT s::text FROM v3__ext__url_shortener s")
          .use { result ->
            buildList { while (result.next()) add(result.getString(1)) }
          }
      }

    assertThat(rows).isNotEmpty().noneMatch { shareToken in it }
    assertThat(rows).noneMatch { link.substringAfterLast("/") in it }
  }

  @Test
  fun `the link is deleted together with its token`() {
    val link = share(createRecipe(token))
    val id = getJson(token, "/v3/tokens").getString("data[0].id")

    givenToken(token).delete("/v3/tokens/$id").then().statusCode(204)

    follow(link).statusCode(404)
  }

  @Test
  fun `expired links are deleted`() {
    val recipeId = createRecipe(token)
    val expired = share(recipeId)
    val valid = share(recipeId)
    val hash = JwtUtils.hashJWT(tokenOf(expired))
    QuarkusTransaction.requiringNew().run {
      tokenRepository.findByToken(hash)!!.expiredAt = Instant.now().minusSeconds(3600)
    }

    tokenCron.run()

    follow(expired).statusCode(404)
    follow(valid).statusCode(308)
  }

  private fun share(recipeId: String): String =
    givenToken(token).post("/v3/share/$recipeId").then().statusCode(200).extract().asString().also {
      assertThat(it).startsWith("$SERVER_URL/s/")
    }

  private fun follow(link: String) =
    given().redirects().follow(false).get(link.removePrefix(SERVER_URL)).then()

  private fun tokenOf(link: String): String =
    follow(link).extract().header("Location").substringAfter("/v3/share/").substringBefore("/")

  @Test
  fun `unknown tokens are not found`() {
    givenToken(token).delete("/v3/tokens/unknown").then().statusCode(404)
  }
}
