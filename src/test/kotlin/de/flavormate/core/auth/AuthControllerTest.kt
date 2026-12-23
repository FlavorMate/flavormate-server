/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.core.auth

import de.flavormate.features.account.repositories.AccountRepository
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.ADMIN_PASSWORD
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.ADMIN_USERNAME
import de.flavormate.testing.TestAccounts
import de.flavormate.testing.TestTokens
import de.flavormate.testing.givenJson
import de.flavormate.testing.givenToken
import de.flavormate.testing.login
import de.flavormate.testing.requestLogin
import de.flavormate.testing.toTokens
import io.quarkus.narayana.jta.QuarkusTransaction
import io.quarkus.test.junit.QuarkusTest
import io.restassured.RestAssured.given
import io.restassured.path.json.JsonPath
import jakarta.inject.Inject
import java.util.Base64
import org.assertj.core.api.Assertions.assertThat
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.Test

@QuarkusTest
class AuthControllerTest {
  @Inject lateinit var accounts: TestAccounts

  @Inject lateinit var accountRepository: AccountRepository

  // Login

  @Test
  fun `login returns tokens for the account`() {
    val account = accounts.create()

    requestLogin(account.username, account.password)
      .then()
      .statusCode(200)
      .body("token_type", equalTo("Bearer"))
      .body("expires_in", equalTo(300))

    givenToken(login(account).access)
      .get("/v3/accounts/self")
      .then()
      .statusCode(200)
      .body("id", equalTo(account.id))
  }

  @Test
  fun `login rejects wrong credentials`() {
    val account = accounts.create()

    requestLogin(account.username, "wrong").then().statusCode(401)
    requestLogin("unknown-user", account.password).then().statusCode(401)
  }

  @Test
  fun `the case of the username does not matter`() {
    val account = accounts.create()

    requestLogin(account.username.uppercase(), account.password).then().statusCode(200)
    requestLogin(account.username, account.password.uppercase()).then().statusCode(401)
  }

  @Test
  fun `older accounts whose names differ only in their case have to be written exactly`() {
    val first = accounts.create()
    val second = accounts.create()
    val name = first.username.replaceFirstChar { it.uppercase() }
    QuarkusTransaction.requiringNew().run {
      accountRepository.update("username = ?1 where id = ?2", name, second.id)
    }

    for ((username, id) in mapOf(first.username to first.id, name to second.id)) {
      givenToken(login(username, first.password).access)
        .get("/v3/accounts/self")
        .then()
        .body("id", equalTo(id))
    }
    requestLogin(name.uppercase(), first.password).then().statusCode(401)
  }

  @Test
  fun `the first login ends with the first refresh or the next login`() {
    fun isFirstLogin(tokens: TestTokens) =
      givenToken(tokens.access)
        .get("/v3/accounts/self")
        .then()
        .extract()
        .path<Boolean>("firstLogin")

    val refreshed = login(accounts.create())
    assertThat(isFirstLogin(refreshed)).isTrue()
    assertThat(isFirstLogin(refresh(refreshed))).isFalse()

    val account = accounts.create()
    assertThat(isFirstLogin(login(account))).isTrue()
    assertThat(isFirstLogin(login(account))).isFalse()
  }

  @Test
  fun `a failed login does not reveal whether the username exists`() {
    val usernames =
      listOf(
        accounts.create().username,
        accounts.create(enabled = false).username,
        accounts.create(verified = false).username,
        "unknown-user",
      )

    val messages = usernames.map {
      requestLogin(it, "wrong").then().statusCode(401).extract().path<String>("message")
    }

    assertThat(messages.distinct()).hasSize(1)
  }

  @Test
  fun `login rejects accounts that are not enabled or verified`() {
    val disabled = accounts.create(enabled = false)
    val unverified = accounts.create(verified = false)

    requestLogin(disabled.username, disabled.password).then().statusCode(401)
    requestLogin(unverified.username, unverified.password).then().statusCode(401)
  }

  @Test
  fun `the configured admin can log in`() {
    val token = login(ADMIN_USERNAME, ADMIN_PASSWORD).access

    givenToken(token).get("/v3/admin/accounts").then().statusCode(200)
  }

  // Refresh

  @Test
  fun `refresh replaces the refresh token`() {
    val old = login(accounts.create())

    val new = refresh(old)

    assertThat(new.refresh).isNotEqualTo(old.refresh)
    givenToken(new.access).get("/v3/accounts/self").then().statusCode(200)
    // The old token was used and is worthless now
    givenToken(old.refresh).post("/v3/auth/refresh").then().statusCode(401)
    givenToken(new.refresh).post("/v3/auth/refresh").then().statusCode(200)
  }

  @Test
  fun `access and refresh tokens are not interchangeable`() {
    val tokens = login(accounts.create())

    givenToken(tokens.access).post("/v3/auth/refresh").then().statusCode(403)
    givenToken(tokens.refresh).get("/v3/accounts/self").then().statusCode(403)
  }

  @Test
  fun `refresh rejects accounts that were disabled after the login`() {
    val account = accounts.create()
    val tokens = login(account)
    val admin = login(ADMIN_USERNAME, ADMIN_PASSWORD).access

    givenJson(admin, mapOf("enabled" to false))
      .put("/v3/admin/account/${account.id}/activeState")
      .then()
      .statusCode(204)
    givenToken(tokens.refresh).post("/v3/auth/refresh").then().statusCode(401)

    // The session itself is kept, so it works again once the account is enabled
    givenJson(admin, mapOf("enabled" to true))
      .put("/v3/admin/account/${account.id}/activeState")
      .then()
      .statusCode(204)
    givenToken(tokens.refresh).post("/v3/auth/refresh").then().statusCode(200)
  }

  // Logout

  @Test
  fun `logout only ends the current session`() {
    val account = accounts.create()
    val first = login(account)
    val second = login(account)

    givenToken(first.refresh).post("/v3/auth/logout").then().statusCode(200)

    givenToken(first.refresh).post("/v3/auth/refresh").then().statusCode(401)
    givenToken(second.refresh).post("/v3/auth/refresh").then().statusCode(200)
  }

  @Test
  fun `logout all ends every session of the account but no others`() {
    val account = accounts.create()
    val first = login(account)
    val second = login(account)
    val other = login(accounts.create())

    givenToken(first.refresh).post("/v3/auth/logout/all").then().statusCode(200)

    givenToken(first.refresh).post("/v3/auth/refresh").then().statusCode(401)
    givenToken(second.refresh).post("/v3/auth/refresh").then().statusCode(401)
    givenToken(other.refresh).post("/v3/auth/refresh").then().statusCode(200)
  }

  // Sessions

  @Test
  fun `sessions lists only own sessions`() {
    val account = accounts.create()
    login(accounts.create())
    val token = login(account).access
    login(account)

    givenToken(token)
      .get("/v3/auth/sessions")
      .then()
      .statusCode(200)
      .body("metadata.totalElements", equalTo(2))
  }

  @Test
  fun `sessions do not contain the token hash`() {
    val session =
      givenToken(login(accounts.create()).access)
        .get("/v3/auth/sessions")
        .then()
        .extract()
        .path<Map<String, Any?>>("data[0]")

    assertThat(session).containsKey("id").doesNotContainKey("tokenHash")
  }

  @Test
  fun `access tokens name their session`() {
    val account = accounts.create()
    login(account)
    val tokens = login(account)
    val renewed = givenToken(tokens.refresh).post("/v3/auth/refresh").then().extract().toTokens()

    val sessions =
      givenToken(renewed.access)
        .get("/v3/auth/sessions?orderBy=CreatedOn")
        .then()
        .extract()
        .path<List<String>>("data.id")

    // The second login is the current session, also after it was renewed
    assertThat(sessions).hasSize(2)
    assertThat(listOf(tokens, renewed).map { getSessionId(it.access) })
      .containsOnly(sessions.last())
  }

  private fun getSessionId(token: String): String {
    val payload = Base64.getUrlDecoder().decode(token.split(".")[1])
    return JsonPath(payload.decodeToString()).getString("sid")
  }

  @Test
  fun `sessions only store the user agent of the app`() {
    val agent = "FlavorMate/3.0.0 (iPhone 14; iOS 15.4.1)"
    val account = accounts.create()
    val credentials = mapOf("username" to account.username, "password" to account.password)

    for (userAgent in listOf(agent, "curl/8")) {
      given()
        .contentType("application/json")
        .header("User-Agent", userAgent)
        .body(credentials)
        .post("/v3/auth/login")
        .then()
        .statusCode(200)
    }

    val agents =
      givenToken(login(account).access)
        .get("/v3/auth/sessions")
        .then()
        .extract()
        .path<List<String?>>("data.userAgent")

    assertThat(agents.filterNotNull()).containsExactly(agent)
  }

  @Test
  fun `sessions can only be deleted by their owner`() {
    val account = accounts.create()
    val tokens = login(account)
    val attacker = login(accounts.create())
    val sessionId =
      givenToken(tokens.access).get("/v3/auth/sessions").then().extract().path<String>("data[0].id")

    deleteSession(attacker, sessionId, expectedStatus = 404)
    deleteSession(tokens, sessionId, expectedStatus = 204)

    givenToken(tokens.refresh).post("/v3/auth/refresh").then().statusCode(401)
  }

  @Test
  fun `all sessions but the current one can be deleted`() {
    val account = accounts.create()
    val current = login(account)
    val old = login(account)

    givenToken(current.refresh).delete("/v3/auth/sessions").then().statusCode(204)

    givenToken(old.refresh).post("/v3/auth/refresh").then().statusCode(401)
    givenToken(current.refresh).post("/v3/auth/refresh").then().statusCode(200)
  }

  private fun refresh(tokens: TestTokens): TestTokens =
    givenToken(tokens.refresh).post("/v3/auth/refresh").then().statusCode(200).extract().toTokens()

  private fun deleteSession(
    tokens: TestTokens,
    id: String,
    expectedStatus: Int,
  ) {
    givenToken(tokens.access).delete("/v3/auth/sessions/$id").then().statusCode(expectedStatus)
  }
}
