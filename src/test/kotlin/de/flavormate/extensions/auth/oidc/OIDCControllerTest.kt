/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.auth.oidc

import de.flavormate.testing.TestAccounts
import de.flavormate.testing.givenToken
import de.flavormate.testing.login
import io.quarkus.test.junit.QuarkusTest
import io.restassured.RestAssured.given
import io.smallrye.jwt.build.Jwt
import jakarta.inject.Inject
import org.hamcrest.Matchers.allOf
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.empty
import org.hamcrest.Matchers.equalTo
import org.hamcrest.Matchers.startsWith
import org.junit.jupiter.api.Test

@QuarkusTest
class OIDCControllerTest {
  @Inject lateinit var accounts: TestAccounts

  @Test
  fun `lists no providers if none are configured`() {
    given().get("/v3/oidc2/").then().statusCode(200).body("", empty<Any>())
  }

  @Test
  fun `forwards the login response to the app`() {
    given()
      .redirects()
      .follow(false)
      .get("/v3/oidc2/mobile-redirect?code=abc&state=xyz")
      .then()
      .statusCode(307)
      .header(
        "Location",
        allOf(
          startsWith("flavormate://oauth?"),
          containsString("code=abc"),
          containsString("state=xyz"),
        ),
      )
  }

  @Test
  fun `login and links require a token`() {
    given().get("/v3/oidc2/login").then().statusCode(401)
    given().get("/v3/oidc2/link").then().statusCode(401)
    given().delete("/v3/oidc2/link/provider/subject").then().statusCode(401)
  }

  @Test
  fun `tokens of the server itself are no login of a provider`() {
    val account = accounts.create()
    val credentials = mapOf("username" to account.username, "password" to account.password)
    val token = login(account).access

    givenToken(token).get("/v3/oidc2/login").then().statusCode(403)
    givenToken(token)
      .contentType("application/json")
      .body(credentials)
      .post("/v3/oidc2/link")
      .then()
      .statusCode(403)
  }

  @Test
  fun `tokens of unknown providers are rejected`() {
    val tokens =
      listOf(
        Jwt.issuer("https://unknown.example.com").subject("anna").sign(),
        Jwt.issuer("https://unknown.example.com").subject("anna").audience("client").sign(),
      )

    for (token in tokens) {
      givenToken(token).get("/v3/oidc2/login").then().statusCode(401)
    }
  }

  @Test
  fun `users can manage their links`() {
    val token = login(accounts.create()).access

    givenToken(token)
      .get("/v3/oidc2/link")
      .then()
      .statusCode(200)
      .body("metadata.totalElements", equalTo(0))
    givenToken(token)
      .delete("/v3/oidc2/link/provider/subject")
      .then()
      .statusCode(200)
      .body(equalTo("false"))
  }
}
