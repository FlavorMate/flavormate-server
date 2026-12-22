/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.exceptions

import de.flavormate.testing.TestAccounts
import de.flavormate.testing.givenToken
import de.flavormate.testing.login
import io.quarkus.test.junit.QuarkusTest
import jakarta.inject.Inject
import org.hamcrest.Matchers.containsString
import org.junit.jupiter.api.BeforeEach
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
    "page,       /v3/search/soup?language=en&filter=Recipe&page=-1",
    "query,      /v3/recipes/search",
    "query,      /v3/recipes/search?query=",
    "resolution, /v3/recipes/unknown/cover",
    "resolution, /v3/recipes/unknown/files/unknown",
    "language,   /v3/search/soup?filter=Recipe",
    "filter,     /v3/search/soup?language=en",
    "filter,     /v3/search/soup?language=en&filter=",
  )
  fun `invalid parameters are named`(
    name: String,
    path: String,
  ) {
    givenToken(token).get(path).then().statusCode(400).body("message", containsString("'$name'"))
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
}
