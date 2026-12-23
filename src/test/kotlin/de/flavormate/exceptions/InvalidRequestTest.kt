/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.exceptions

import de.flavormate.testing.TestAccounts
import de.flavormate.testing.createDraft
import de.flavormate.testing.givenToken
import de.flavormate.testing.login
import io.quarkus.test.junit.QuarkusTest
import io.restassured.http.ContentType
import jakarta.inject.Inject
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource

/** Mistakes of the client answer `400` and name the parameter, `500` is for errors of the server */
@QuarkusTest
class InvalidRequestTest {
  @Inject lateinit var accounts: TestAccounts

  private lateinit var token: String

  @BeforeEach
  fun createAccount() {
    token = login(accounts.create()).access
  }

  @ParameterizedTest
  @CsvSource(
    "page,       /v3/recipes?page=-1",
    "page,       /v3/recipes?page=2147483647&pageSize=100",
    "page,       /v3/search?query=soup&language=en&filter=Recipe&page=-1",
    "query,      /v3/recipes/search",
    "query,      /v3/recipes/search?query=",
    "resolution, /v3/recipes/unknown/cover",
    "resolution, /v3/recipes/unknown/files/unknown",
    "language,   /v3/search?query=soup&filter=Recipe",
    "filter,     /v3/search?query=soup&language=en",
    "filter,     /v3/search?query=soup&language=en&filter=",
    "filter,     /v3/search?query=soup&language=en&filter=Nothing",
    "orderBy,    /v3/recipes?orderBy=Nothing",
    "orderDirection, /v3/recipes?orderBy=Label&orderDirection=Up",
    "pageSize,   /v3/recipes?page=1&pageSize=many",
    "diet,       /v3/highlights?diet=Meaty",
    "resolution, /v3/recipes/unknown/cover?resolution=W1",
  )
  fun `invalid parameters are named`(
    name: String,
    path: String,
  ) {
    givenToken(token).get(path).then().statusCode(400).body("message", containsString("'$name'"))
  }

  @Test
  fun `unknown paths are not found`() {
    givenToken(token)
      .get("/v3/unknown?orderBy=Nothing")
      .then()
      .statusCode(404)
      .body("statusCode", equalTo(404))
  }

  @ParameterizedTest
  @ValueSource(
    strings =
      [
        "/v3/recipes?page=1000&pageSize=100",
        "/v3/recipes?page=-1&pageSize=0",
      ],
  )
  fun `unusual but valid parameters are accepted`(path: String) {
    givenToken(token).get(path).then().statusCode(200)
  }

  @ParameterizedTest
  @CsvSource(
    delimiter = '|',
    quoteCharacter = '`',
    value =
      [
        """{"diet": "Meaty"}                                 | 'diet' is missing or has an invalid value""",
        """{"serving": {"amount": "many"}}                   | 'serving.amount' is missing or has an invalid value""",
        """{"ingredientGroups": [{"id": "1", "index": "x"}]} | 'ingredientGroups[0].index' is missing or has an invalid value""",
        """[]                                                | The request body has the wrong format""",
      ],
  )
  fun `invalid values in a body are named`(
    body: String,
    message: String,
  ) {
    givenToken(token)
      .contentType(ContentType.JSON)
      .body(body)
      .put("/v3/recipe-drafts/${createDraft(token)}")
      .then()
      .statusCode(400)
      .contentType(ContentType.JSON)
      .body("statusCode", equalTo(400))
      .body("statusText", equalTo("BAD_REQUEST"))
      .body("message", equalTo(message))
      .body("request", containsString("/v3/recipe-drafts/"))
  }
}
