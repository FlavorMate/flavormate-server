/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.recovery

import de.flavormate.configuration.properties.auth.jwt.JWTProperties
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.SERVER_URL
import de.flavormate.testing.NEW_PASSWORD
import de.flavormate.testing.TestAccount
import de.flavormate.testing.TestAccounts
import de.flavormate.testing.linkSentTo
import de.flavormate.testing.login
import de.flavormate.testing.requestLogin
import de.flavormate.testing.requestRefresh
import io.quarkus.mailer.MockMailbox
import io.quarkus.test.junit.QuarkusTest
import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import jakarta.inject.Inject
import org.assertj.core.api.Assertions.assertThat
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

@QuarkusTest
class RecoveryTest {
  @Inject lateinit var accounts: TestAccounts

  @Inject lateinit var jwtProperties: JWTProperties

  @Inject lateinit var mailbox: MockMailbox

  @Test
  fun `resets the password with the link of the mail`() {
    val account = accounts.create()
    val path = requestResetPath(account)

    given().get(path).then().statusCode(200)
    given()
      .formParam("password", NEW_PASSWORD)
      .post(path)
      .then()
      .statusCode(200)
      .body(containsString("Password was successfully changed!"))

    requestLogin(account.username, account.password).then().statusCode(401)
    requestLogin(account.username, NEW_PASSWORD).then().statusCode(200)
  }

  @Test
  fun `resetting the password ends all sessions`() {
    val account = accounts.create()
    val tokens = login(account)
    val path = requestResetPath(account)
    requestRefresh(login(account)).then().statusCode(200)

    given().formParam("password", NEW_PASSWORD).post(path).then().statusCode(200)

    requestRefresh(tokens).then().statusCode(401)
    requestRefresh(login(account.username, NEW_PASSWORD)).then().statusCode(200)
  }

  @Test
  fun `the link only works once`() {
    val account = accounts.create()
    val path = requestResetPath(account)
    given().formParam("password", NEW_PASSWORD).post(path).then().statusCode(200)

    given().get(path).then().statusCode(401)
    given().formParam("password", "Other-Passw0rd").post(path).then().statusCode(401)

    requestLogin(account.username, NEW_PASSWORD).then().statusCode(200)
  }

  @Test
  fun `the link still works after a rejected password`() {
    val account = accounts.create()
    val tokens = login(account)
    val path = requestResetPath(account)

    given().formParam("password", "password").post(path).then().statusCode(400)
    given().formParam("password", "").post(path).then().statusCode(400)
    given().formParam("other", "").post(path).then().statusCode(400)
    requestRefresh(tokens).then().statusCode(200)

    given().formParam("password", NEW_PASSWORD).post(path).then().statusCode(200)
    requestLogin(account.username, NEW_PASSWORD).then().statusCode(200)
  }

  @Test
  fun `uses the language of the request`() {
    val path = requestResetPath(accounts.create())

    given()
      .header("Accept-Language", "de")
      .formParam("password", NEW_PASSWORD)
      .post(path)
      .then()
      .body(containsString("Passwort wurde erfolgreich geändert!"))
  }

  @ParameterizedTest
  @CsvSource("en, valid for %d minutes", "de, für %d Minuten gültig")
  fun `the mail states the configured lifetime and shows the logo`(
    language: String,
    text: String,
  ) {
    val account = accounts.create()

    given()
      .header("Accept-Language", language)
      .contentType(ContentType.JSON)
      .body(mapOf("email" to account.email))
      .put("/v3/recovery/password/reset")
      .then()
      .statusCode(200)

    assertThat(mailbox.getMailsSentTo(account.email).single().html)
      .contains(text.format(jwtProperties.resetToken().duration().toMinutes()))
      .contains("src=\"$SERVER_URL/icons/icon.png\"")
      .doesNotContain("localhost")
  }

  @Test
  fun `addresses are only accepted as json object`() {
    val email = accounts.create().email

    given()
      .contentType(ContentType.TEXT)
      .body(email)
      .put("/v3/recovery/password/reset")
      .then()
      .statusCode(415)

    assertThat(mailbox.getMailsSentTo(email)).isEmpty()
  }

  @Test
  fun `unknown addresses get no mail but the same answer`() {
    val email = "unknown@example.org"

    for (address in listOf(email, accounts.create().email)) {
      given()
        .contentType(ContentType.JSON)
        .body(mapOf("email" to address))
        .put("/v3/recovery/password/reset")
        .then()
        .statusCode(200)
        .body(equalTo("true"))
    }

    assertThat(mailbox.getMailsSentTo(email)).isEmpty()
  }

  @Test
  fun `the mail is sent to the address of the account and not to the one of the request`() {
    val account = accounts.create()
    val requested = account.email.uppercase()

    given()
      .contentType(ContentType.JSON)
      .body(mapOf("email" to requested))
      .put("/v3/recovery/password/reset")
      .then()
      .statusCode(200)

    assertThat(mailbox.getMailsSentTo(account.email)).hasSize(1)
    assertThat(mailbox.getMailsSentTo(requested)).isEmpty()
  }

  /** Requests a mail and follows its short link to the actual page */
  private fun requestResetPath(account: TestAccount): String {
    given()
      .contentType(ContentType.JSON)
      .body(mapOf("email" to account.email))
      .put("/v3/recovery/password/reset")
      .then()
      .statusCode(200)

    val location =
      given()
        .redirects()
        .follow(false)
        .get(mailbox.linkSentTo(account.email))
        .then()
        .statusCode(308)
        .extract()
        .header("Location")

    assertThat(location).startsWith("$SERVER_URL/v3/recovery/password/reset/")
    return location.removePrefix(SERVER_URL)
  }
}
