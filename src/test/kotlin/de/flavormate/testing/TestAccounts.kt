/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.testing

import de.flavormate.shared.services.AccountCreateService
import io.quarkus.narayana.jta.QuarkusTransaction
import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import io.restassured.response.Response
import io.restassured.specification.RequestSpecification
import jakarta.enterprise.context.ApplicationScoped
import java.util.UUID

data class TestAccount(
  val id: String,
  val username: String,
  val password: String,
) {
  val email
    get() = "$username@example.org"
}

/** Meets the requirements for new passwords */
const val NEW_PASSWORD = "New-Passw0rd"

data class TestTokens(
  val access: String,
  val refresh: String,
)

/** Creates accounts with unique names, so tests don't have to clean up the shared database */
@ApplicationScoped
class TestAccounts(
  private val accountCreateService: AccountCreateService,
) {
  fun create(
    enabled: Boolean = true,
    verified: Boolean = true,
  ): TestAccount {
    val username = "user-${UUID.randomUUID()}"
    val password = "password"

    val id =
      QuarkusTransaction.requiringNew().call {
        accountCreateService
          .createAccount(
            username = username,
            displayName = username,
            password = password,
            email = "$username@example.org",
            enabled = enabled,
            verified = verified,
          )
          .id
      }

    return TestAccount(id = id, username = username, password = password)
  }
}

fun requestLogin(
  username: String,
  password: String,
): Response =
  given()
    .contentType(ContentType.JSON)
    .body(mapOf("username" to username, "password" to password))
    .post("/v3/auth/login")

fun login(
  username: String,
  password: String,
): TestTokens = requestLogin(username, password).then().statusCode(200).extract().toTokens()

fun login(account: TestAccount): TestTokens = login(account.username, account.password)

fun requestRefresh(tokens: TestTokens): Response =
  givenToken(tokens.refresh).post("/v3/auth/refresh")

fun io.restassured.response.ExtractableResponse<Response>.toTokens() =
  TestTokens(access = path("access_token"), refresh = path("refresh_token"))

fun givenToken(token: String): RequestSpecification = given().auth().oauth2(token)
