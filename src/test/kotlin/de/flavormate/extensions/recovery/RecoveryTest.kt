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
import org.hamcrest.Matchers.notNullValue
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
      .body(containsString("Password changed"))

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
  fun `browsers show a page if the link no longer works`() {
    val account = accounts.create()
    val path = requestResetPath(account)
    given().formParam("password", NEW_PASSWORD).post(path).then().statusCode(200)

    // Tokens that have expired are rejected in the same place as ones with a wrong signature
    val wrongSignature = path.substringBeforeLast(".") + ".AAAA"
    for (link in listOf(path, wrongSignature, "/v3/recovery/password/reset/unknown")) {
      openInBrowser(link).statusCode(401).body(containsString("Bitte fordere in der App"))
    }
    openInBrowser("/s/unknown").statusCode(404).body(containsString("gelöscht"))

    // Other clients still get the error itself
    for (link in listOf(path, "/s/unknown")) {
      given().get(link).then().contentType(ContentType.JSON).body("code", notNullValue())
    }
  }

  @Test
  fun `the files of the page exist`() {
    val page = given().get(requestResetPath(accounts.create())).then().extract().asString()
    val files = Regex("""(?:href|src)="$SERVER_URL(/[^"]+\.(?:css|js|png))"""").findAll(page)

    assertThat(files.map { it.groupValues[1] }.toList())
      .contains("/css/page.css", "/css/card.css", "/js/password.js")
      .allSatisfy { given().get(it).then().statusCode(200) }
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
      .body(containsString("Passwort geändert"))
  }

  @ParameterizedTest
  @CsvSource("en, valid for %d minutes", "de, ist %d Minuten gültig")
  fun `the mail states the lifetime, shows the logo and has a text version`(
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

    val mail = mailbox.getMailsSentTo(account.email).single()
    val lifetime = text.format(jwtProperties.resetToken().duration().toMinutes())
    assertThat(mail.html)
      .contains(lifetime)
      .contains("<html lang=\"$language\">")
      .contains("src=\"$SERVER_URL/icons/icon.png\"")
      .doesNotContain("localhost")
    assertThat(mail.text)
      .contains(lifetime, account.username, SERVER_URL + mailbox.linkSentTo(account.email))
      .doesNotContain("<", "&")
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

  private fun openInBrowser(path: String) =
    given()
      .header("Accept", "text/html,application/xhtml+xml,*/*;q=0.8")
      .header("Accept-Language", "de")
      .get(path)
      .then()
      .contentType(ContentType.HTML)
      .body(containsString("Link nicht mehr gültig"))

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
        .statusCode(307)
        .extract()
        .header("Location")

    assertThat(location).startsWith("$SERVER_URL/v3/recovery/password/reset/")
    return location.removePrefix(SERVER_URL)
  }
}
