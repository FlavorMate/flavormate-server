/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.registration

import de.flavormate.features.account.repositories.AccountRepository
import de.flavormate.features.token.repositories.TokenRepository
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.ADMIN_PASSWORD
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.ADMIN_USERNAME
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.SERVER_URL
import de.flavormate.testing.NEW_PASSWORD
import de.flavormate.testing.TestAccounts
import de.flavormate.testing.createRecipe
import de.flavormate.testing.givenJson
import de.flavormate.testing.linkSentTo
import de.flavormate.testing.login
import de.flavormate.testing.requestLogin
import io.quarkus.mailer.MockMailbox
import io.quarkus.narayana.jta.QuarkusTransaction
import io.quarkus.test.junit.QuarkusTest
import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import io.restassured.response.Response
import jakarta.inject.Inject
import java.time.Instant
import java.util.UUID
import org.assertj.core.api.Assertions.assertThat
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.containsStringIgnoringCase
import org.hamcrest.Matchers.not
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

@QuarkusTest
class RegistrationTest {
  @Inject lateinit var accounts: TestAccounts

  @Inject lateinit var accountRepository: AccountRepository

  @Inject lateinit var tokenRepository: TokenRepository

  @Inject lateinit var mailbox: MockMailbox

  @Test
  fun `new accounts have to be verified by mail and enabled by an admin`() {
    val username = "new-${UUID.randomUUID()}"
    val email = "$username@example.org"

    register(username, email).then().statusCode(200)
    requestLogin(username, NEW_PASSWORD).then().statusCode(401)

    val path = verificationPath(email)
    given()
      .get(path)
      .then()
      .statusCode(200)
      .body(containsString("Email address confirmed"))
      .body(containsString("An admin still has to activate your account"))
      .body(not(containsStringIgnoringCase("password")))
    requestLogin(username, NEW_PASSWORD).then().statusCode(401)

    val id = accountRepository.findByUsername(username)!!.id
    givenJson(login(ADMIN_USERNAME, ADMIN_PASSWORD).access, mapOf("enabled" to true))
      .put("/v3/admin/account/$id/activeState")
      .then()
      .statusCode(204)
    requestLogin(username, NEW_PASSWORD).then().statusCode(200)
    given().get(path).then().statusCode(200).body(containsString("You can now log in"))
  }

  @Test
  fun `the mail has a text version with the link`() {
    val username = "new-${UUID.randomUUID()}"
    val email = "$username@example.org"
    register(username, email).then().statusCode(200)

    assertThat(mailbox.getMailsSentTo(email).single().text)
      .contains("Hi $username,", "an admin still has to activate your account")
      .contains(SERVER_URL + mailbox.linkSentTo(email))
      .doesNotContain("<", "&")
  }

  @Test
  fun `browsers show a page if the link is invalid`() {
    given()
      .header("Accept", "text/html")
      .get("/v3/registration/verify/unknown")
      .then()
      .statusCode(401)
      .contentType(ContentType.HTML)
      .body(containsString("Please register again"))
  }

  @Test
  fun `usernames and mail addresses are unique`() {
    val existing = accounts.create()
    val unusedName = "new-${UUID.randomUUID()}"

    register(existing.username, "$unusedName@example.org").then().statusCode(409)
    register(unusedName, existing.email).then().statusCode(409)
    register(existing.username.uppercase(), "$unusedName@example.org").then().statusCode(409)
    register(unusedName, existing.email.uppercase()).then().statusCode(409)

    assertThat(mailbox.getMailsSentTo("$unusedName@example.org")).isEmpty()
  }

  @ParameterizedTest
  @ValueSource(
    strings = ["", " ", "example.org", "a@b@example.org", "a b@example.org", "a@", "@b.org"],
  )
  fun `invalid mail addresses are rejected`(email: String) {
    val username = "new-${UUID.randomUUID()}"

    register(username, email).then().statusCode(400).body("message", containsString("email"))

    assertThat(accountRepository.findByUsername(username)).isNull()
  }

  @Test
  fun `spaces around mail addresses are removed`() {
    val username = "new-${UUID.randomUUID()}"

    register(username, " $username@example.org ").then().statusCode(200)

    assertThat(mailbox.getMailsSentTo("$username@example.org")).hasSize(1)
    assertThat(accountRepository.findByEmail("$username@example.org")).isNotNull()
  }

  @ParameterizedTest
  @ValueSource(strings = ["", "password", "Passw0r!"])
  fun `passwords have to meet the requirements`(password: String) {
    val username = "new-${UUID.randomUUID()}"
    val status = if (password == "Passw0r!") 200 else 400

    register(username, "$username@example.org", password).then().statusCode(status)

    assertThat(accountRepository.findByUsername(username) != null).isEqualTo(status == 200)
  }

  @Test
  fun `registering again is possible after the link has expired`() {
    val username = "new-${UUID.randomUUID()}"
    val email = "$username@example.org"
    register(username, email).then().statusCode(200)
    val oldId = accountRepository.findByUsername(username)!!.id
    val oldPath = verificationPath(email)

    register(username, email, OTHER_PASSWORD).then().statusCode(409)
    expireLink(oldId)
    mailbox.clear()
    register(username, email, OTHER_PASSWORD).then().statusCode(200)

    // The old link does not verify the new account
    given().get(oldPath)
    assertThat(accountRepository.count("username = ?1 and verified = true", username)).isZero()

    given().get(verificationPath(email)).then().statusCode(200)
    val id = accountRepository.findByUsername(username)!!.id
    assertThat(id).isNotEqualTo(oldId)
    enable(id)
    requestLogin(username, NEW_PASSWORD).then().statusCode(401)
    requestLogin(username, OTHER_PASSWORD).then().statusCode(200)
  }

  @Test
  fun `expired registrations release both username and mail address`() {
    val first = "new-${UUID.randomUUID()}"
    val second = "new-${UUID.randomUUID()}"
    for (name in listOf(first, second)) {
      register(name, "$name@example.org").then().statusCode(200)
    }
    expireLink(accountRepository.findByUsername(first)!!.id)

    // The second one is still pending
    register(first, "$second@example.org").then().statusCode(409)
    assertThat(accountRepository.findByUsername(first)).isNotNull()

    expireLink(accountRepository.findByUsername(second)!!.id)
    register(first, "$second@example.org").then().statusCode(200)
    assertThat(accountRepository.findByUsername(second)).isNull()
    assertThat(accountRepository.findByEmail("$first@example.org")).isNull()
  }

  @Test
  fun `admins can create an account in place of an expired registration`() {
    val username = "new-${UUID.randomUUID()}"
    val email = "$username@example.org"
    register(username, email).then().statusCode(200)
    expireLink(accountRepository.findByUsername(username)!!.id)

    givenJson(
        login(ADMIN_USERNAME, ADMIN_PASSWORD).access,
        mapOf(
          "username" to username,
          "displayName" to username,
          "password" to OTHER_PASSWORD,
          "email" to email,
        ),
      )
      .post("/v3/admin/account")
      .then()
      .statusCode(204)

    requestLogin(username, OTHER_PASSWORD).then().statusCode(200)
  }

  @Test
  fun `verified accounts and accounts with recipes are never replaced`() {
    val notEnabled = accounts.create(enabled = false)
    register(notEnabled.username, notEnabled.email).then().statusCode(409)

    val unverified = accounts.create(verified = false)
    val recipeId = createRecipe(login(accounts.create()).access)
    givenJson(
        login(ADMIN_USERNAME, ADMIN_PASSWORD).access,
        mapOf("newOwner" to unverified.id),
      )
      .put("/v3/recipes/$recipeId/transfer")
      .then()
      .statusCode(204)
    register(unverified.username, unverified.email).then().statusCode(409)

    assertThat(accountRepository.count("id in ?1", listOf(notEnabled.id, unverified.id)))
      .isEqualTo(2)
  }

  private fun expireLink(accountId: String) {
    val expired =
      QuarkusTransaction.requiringNew().call {
        tokenRepository.update(
          "expiredAt = ?1 where securedResource = ?2",
          Instant.now().minusSeconds(60),
          accountId,
        )
      }
    assertThat(expired).isEqualTo(1)
  }

  private fun enable(accountId: String) {
    givenJson(login(ADMIN_USERNAME, ADMIN_PASSWORD).access, mapOf("enabled" to true))
      .put("/v3/admin/account/$accountId/activeState")
      .then()
      .statusCode(204)
  }

  private fun register(
    username: String,
    email: String,
    password: String = NEW_PASSWORD,
  ): Response =
    given()
      .contentType(ContentType.JSON)
      .body(
        mapOf(
          "username" to username,
          "displayName" to username,
          "password" to password,
          "email" to email,
        ),
      )
      .post("/v3/registration/")

  private fun verificationPath(email: String): String =
    given()
      .redirects()
      .follow(false)
      .get(mailbox.linkSentTo(email))
      .then()
      .statusCode(307)
      .extract()
      .header("Location")
      .removePrefix(SERVER_URL)

  private companion object {
    const val OTHER_PASSWORD = "Other-Passw0rd"
  }
}
