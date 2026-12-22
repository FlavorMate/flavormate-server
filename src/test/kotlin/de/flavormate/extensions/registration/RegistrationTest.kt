/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.registration

import de.flavormate.features.account.repositories.AccountRepository
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.ADMIN_PASSWORD
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.ADMIN_USERNAME
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.SERVER_URL
import de.flavormate.testing.NEW_PASSWORD
import de.flavormate.testing.TestAccounts
import de.flavormate.testing.givenToken
import de.flavormate.testing.linkSentTo
import de.flavormate.testing.login
import de.flavormate.testing.requestLogin
import io.quarkus.mailer.MockMailbox
import io.quarkus.test.junit.QuarkusTest
import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import io.restassured.response.Response
import jakarta.inject.Inject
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

  @Inject lateinit var mailbox: MockMailbox

  @Test
  fun `new accounts have to be verified by mail and enabled by an admin`() {
    val username = "new-${UUID.randomUUID()}"
    val email = "$username@example.org"

    register(username, email).then().statusCode(200)
    requestLogin(username, NEW_PASSWORD).then().statusCode(401)

    given()
      .get(verificationPath(email))
      .then()
      .statusCode(200)
      .body(containsString("Account was successfully activated!"))
      .body(not(containsStringIgnoringCase("password")))
    requestLogin(username, NEW_PASSWORD).then().statusCode(401)

    val id = accountRepository.findByUsername(username)!!.id
    givenToken(login(ADMIN_USERNAME, ADMIN_PASSWORD).access)
      .put("/v3/admin/account/$id/activeState")
      .then()
      .statusCode(204)
    requestLogin(username, NEW_PASSWORD).then().statusCode(200)
  }

  @Test
  fun `usernames and mail addresses are unique`() {
    val existing = accounts.create()
    val unusedName = "new-${UUID.randomUUID()}"

    register(existing.username, "$unusedName@example.org").then().statusCode(409)
    register(unusedName, existing.email).then().statusCode(409)

    assertThat(mailbox.getMailsSentTo("$unusedName@example.org")).isEmpty()
  }

  @ParameterizedTest
  @ValueSource(
    strings = ["", " ", "example.org", "a@b@example.org", "a b@example.org", "a@", "@b.org"],
  )
  fun `invalid mail addresses are rejected`(email: String) {
    val username = "new-${UUID.randomUUID()}"

    register(username, email).then().statusCode(400).body("message", containsString("email"))

    assertThat(accountRepository.existsByUsername(username)).isFalse()
  }

  @Test
  fun `spaces around mail addresses are removed`() {
    val username = "new-${UUID.randomUUID()}"

    register(username, " $username@example.org ").then().statusCode(200)

    assertThat(mailbox.getMailsSentTo("$username@example.org")).hasSize(1)
    assertThat(accountRepository.existsByEmail("$username@example.org")).isTrue()
  }

  @ParameterizedTest
  @ValueSource(strings = ["", "password", "Passw0r!"])
  fun `passwords have to meet the requirements`(password: String) {
    val username = "new-${UUID.randomUUID()}"
    val status = if (password == "Passw0r!") 200 else 400

    register(username, "$username@example.org", password).then().statusCode(status)

    assertThat(accountRepository.existsByUsername(username)).isEqualTo(status == 200)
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
      .statusCode(308)
      .extract()
      .header("Location")
      .removePrefix(SERVER_URL)
}
