/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.share

import de.flavormate.core.auth.services.AuthTokenService
import de.flavormate.features.account.repositories.AccountRepository
import de.flavormate.features.recipe.daos.models.RecipeEntity
import de.flavormate.features.role.enums.RoleTypes
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.ADMIN_PASSWORD
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.ADMIN_USERNAME
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.SERVER_URL
import de.flavormate.testing.TestAccounts
import de.flavormate.testing.createRecipe
import de.flavormate.testing.givenJson
import de.flavormate.testing.givenToken
import de.flavormate.testing.login
import de.flavormate.utils.JwtUtils
import io.quarkus.narayana.jta.QuarkusTransaction
import io.quarkus.test.junit.QuarkusTest
import io.restassured.RestAssured.given
import jakarta.inject.Inject
import java.time.Duration
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

/**
 * Tests the access to links that carry their token in the path. The recipe does not exist, so a
 * request that passes all checks results in a 404.
 */
@QuarkusTest
class ShareAccessTest {
  @Inject lateinit var tokenService: AuthTokenService

  @Inject lateinit var accountRepository: AccountRepository

  @Inject lateinit var accounts: TestAccounts

  private val recipe = RecipeEntity()

  @ParameterizedTest
  @ValueSource(strings = ["web", "in-app?language=en", "file/some-file"])
  fun `only opens the shared recipe`(page: String) {
    val token = createToken()

    given().get("/v3/share/$token/${recipe.id}/$page").then().statusCode(404)
    given().get("/v3/share/$token/other-recipe/$page").then().statusCode(401)
  }

  @Test
  fun `rejects revoked tokens`() {
    val token = createToken()
    QuarkusTransaction.requiringNew().run { tokenService.revokeJWT(token) }

    given().get("/v3/share/$token/${recipe.id}/web").then().statusCode(401)
  }

  @Test
  fun `rejects valid tokens that are not stored in the database`() {
    val token =
      JwtUtils.generateToken(
        issuer = SERVER_URL,
        accountId = accounts.create().id,
        roles = setOf(RoleTypes.Share),
        duration = Duration.ofMinutes(5),
      )

    given().get("/v3/share/$token/${recipe.id}/web").then().statusCode(401)
  }

  @Test
  fun `rejects tokens with another purpose`() {
    val shareToken = createToken()
    val accessToken = login(accounts.create()).access

    given().get("/v3/bring/$shareToken/${recipe.id}").then().statusCode(403)
    given().get("/v3/share/$accessToken/${recipe.id}/web").then().statusCode(403)
  }

  private fun createToken(): String {
    val accountId = accounts.create().id

    return QuarkusTransaction.requiringNew().call {
      tokenService.createAndSaveShareToken(accountRepository.findById(accountId)!!, recipe)
    }
  }

  @Test
  fun `shared recipes do not reveal the username`() {
    val account = accounts.create()
    QuarkusTransaction.requiringNew().run {
      accountRepository.update("displayName = ?1 where id = ?2", "Anna", account.id)
    }
    val accessToken = login(account).access
    val recipeId = createRecipe(accessToken)
    val link =
      givenToken(accessToken)
        .post("/v3/share/$recipeId")
        .then()
        .statusCode(200)
        .extract()
        .asString()
    val page =
      given()
        .redirects()
        .follow(false)
        .get(link.removePrefix(SERVER_URL))
        .header("Location")
        .removePrefix(SERVER_URL)

    val answer =
      given()
        .get(page.removeSuffix("/web") + "/in-app?language=en")
        .then()
        .statusCode(200)
        .extract()

    assertThat(answer.jsonPath().getMap<String, Any>("ownedBy"))
      .isEqualTo(mapOf("displayName" to "Anna"))
    assertThat(answer.asString()).doesNotContain(account.username)
  }

  @Test
  fun `links of disabled accounts do not work until the account is enabled again`() {
    val account = accounts.create()
    val accessToken = login(account).access
    val recipeId = createRecipe(accessToken)
    // A share link is a short link, whose target contains the token
    val page =
      given()
        .redirects()
        .follow(false)
        .get(pathOf(accessToken, "share", recipeId))
        .header("Location")
        .removePrefix(SERVER_URL)
    val links = listOf(page, pathOf(accessToken, "bring", recipeId))

    fun statuses() = links.map { given().get(it).statusCode }
    assertThat(statuses()).containsOnly(200)

    setEnabled(account.id, false)
    assertThat(statuses()).containsOnly(401)

    setEnabled(account.id, true)
    assertThat(statuses()).containsOnly(200)
  }

  private fun pathOf(
    accessToken: String,
    type: String,
    recipeId: String,
  ): String =
    givenToken(accessToken)
      .post("/v3/$type/$recipeId")
      .then()
      .statusCode(200)
      .extract()
      .asString()
      .removePrefix(SERVER_URL)

  private fun setEnabled(
    accountId: String,
    enabled: Boolean,
  ) {
    givenJson(login(ADMIN_USERNAME, ADMIN_PASSWORD).access, mapOf("enabled" to enabled))
      .put("/v3/admin/account/$accountId/activeState")
      .then()
      .statusCode(204)
  }
}
