/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.exceptions

import de.flavormate.testing.TestAccounts
import de.flavormate.testing.createDraft
import de.flavormate.testing.givenJson
import de.flavormate.testing.givenToken
import de.flavormate.testing.login
import de.flavormate.testing.projectFile
import de.flavormate.testing.requestLogin
import io.quarkus.test.junit.QuarkusTest
import io.restassured.RestAssured.given
import io.restassured.response.ValidatableResponse
import jakarta.inject.Inject
import java.util.Base64
import kotlin.io.path.readText
import org.assertj.core.api.Assertions.assertThat
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.emptyOrNullString
import org.hamcrest.Matchers.equalTo
import org.hamcrest.Matchers.not
import org.hamcrest.Matchers.startsWith
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

@QuarkusTest
class ExceptionHandlerTest {
  @Inject lateinit var accounts: TestAccounts

  @Test
  fun `own exceptions are returned with their details`() {
    given()
      .get("/test/exceptions/conflict")
      .then()
      .statusCode(409)
      .contentType("application/json")
      .body("statusCode", equalTo(409))
      .body("statusText", equalTo("CONFLICT"))
      .body("code", equalTo("CONFLICT"))
      .body("message", equalTo("Already exists"))
      .body("id", equalTo("some-id"))
      .body("request", containsString("/test/exceptions/conflict"))
  }

  @Test
  fun `unexpected exceptions do not reveal details`() {
    given()
      .get("/test/exceptions/unexpected")
      .then()
      .statusCode(500)
      .body("message", equalTo("An error occurred"))
      .body(not(containsString("internal details")))
  }

  @ParameterizedTest
  @ValueSource(strings = ["validation", "validation-text"])
  fun `validation errors are json and name the invalid parameter`(path: String) {
    given()
      .get("/test/exceptions/$path?name=")
      .then()
      .statusCode(400)
      .contentType("application/json")
      .body("message", startsWith("'name' "))
  }

  @Test
  fun `requests without a valid token have a body`() {
    val tokens = login(accounts.create())
    val wrongSignature = tokens.access.substringBeforeLast(".") + ".c2lnbmF0dXJl"

    given().get("/v3/recipes").then().isError(401, "TOKEN_INVALID")
    givenToken("garbage").get("/v3/recipes").then().isError(401, "TOKEN_INVALID")
    givenToken(createForeignToken()).get("/v3/recipes").then().isError(401, "TOKEN_INVALID")
    givenToken(wrongSignature)
      .get("/v3/recipes")
      .then()
      .isError(401, "TOKEN_INVALID")
      .header("WWW-Authenticate", "Bearer")
    // Valid, but not for this
    givenToken(tokens.refresh).get("/v3/recipes").then().isError(403, "FORBIDDEN")
    givenToken(tokens.access).get("/v3/admin/accounts").then().isError(403, "FORBIDDEN")
  }

  @Test
  fun `errors of the framework have a body`() {
    val token = login(accounts.create()).access

    givenToken(token).get("/v3/unknown").then().isError(404, "NOT_FOUND")
    givenToken(token).patch("/v3/recipes").then().isError(405, "INVALID_REQUEST")
    givenToken(token)
      .contentType("text/plain")
      .body("x")
      .put("/v3/recipe-drafts/x")
      .then()
      .isError(415, "INVALID_REQUEST")
    givenJson(token, "{").put("/v3/recipe-drafts/x").then().isError(400, "INVALID_REQUEST")
    givenToken(token).get("/v3/recipes?orderBy=x").then().isError(400, "INVALID_REQUEST")
    givenToken(token).get("/v3/recipes/search").then().isError(400, "INVALID_REQUEST")
    given().get("/test/exceptions/unexpected").then().isError(500, "INTERNAL_ERROR")
  }

  @Test
  fun `clients can tell errors with the same status apart`() {
    val account = accounts.create()
    val token = login(account).access
    val path = "/v3/accounts/${account.id}"
    val disabled = accounts.create(enabled = false)

    fun change(vararg fields: Pair<String, String>) =
      givenJson(token, mapOf(*fields)).put(path).then()

    requestLogin(account.username, "wrong").then().isError(401, "CREDENTIALS_INVALID")
    requestLogin(disabled.username, disabled.password).then().isError(401, "ACCOUNT_NOT_ENABLED")
    change("newPassword" to "New-Passw0rd").isError(400, "PASSWORD_REQUIRED")
    change("newPassword" to "New-Passw0rd", "oldPassword" to "x").isError(409, "PASSWORD_WRONG")
    change("newPassword" to "weak", "oldPassword" to account.password)
      .isError(400, "PASSWORD_TOO_WEAK")
    change("email" to disabled.email, "oldPassword" to account.password).isError(409, "EMAIL_TAKEN")
    givenToken(token)
      .post("/v3/recipe-drafts/${createDraft(token)}")
      .then()
      .isError(400, "DRAFT_INCOMPLETE")
  }

  /** Clients can only use the codes if they know them */
  @Test
  fun `all codes are documented`() {
    val documented =
      Regex("""\| `([A-Z_]+)` +\|""")
        .findAll(projectFile("docs/api/errors.md").readText())
        .map { it.groupValues[1] }
        .toList()

    assertThat(documented).containsExactlyInAnyOrderElementsOf(ErrorCode.entries.map { it.name })
  }

  private fun ValidatableResponse.isError(
    status: Int,
    code: String,
  ): ValidatableResponse =
    statusCode(status)
      .contentType("application/json")
      .body("statusCode", equalTo(status))
      .body("code", equalTo(code))
      .body("message", not(emptyOrNullString()))
      .body("request", containsString("http"))

  /** Looks like the token of an unknown identity provider */
  private fun createForeignToken(): String {
    val encode = { text: String ->
      Base64.getUrlEncoder().withoutPadding().encodeToString(text.toByteArray())
    }
    val header = encode("""{"alg": "RS256", "typ": "JWT"}""")
    val claims = encode("""{"iss": "https://example.org", "sub": "x", "exp": 9999999999}""")

    return "$header.$claims.c2ln"
  }
}
