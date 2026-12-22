/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.urlShortener

import de.flavormate.extensions.urlShortener.services.ShortenerService
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.SERVER_URL
import io.quarkus.narayana.jta.QuarkusTransaction
import io.quarkus.test.junit.QuarkusTest
import io.restassured.RestAssured.given
import jakarta.inject.Inject
import org.assertj.core.api.Assertions.assertThat
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.Test

@QuarkusTest
class ShortenerTest {
  @Inject lateinit var service: ShortenerService

  @Test
  fun `redirects to the original path`() {
    val url = shorten("/v3/some/path")

    assertThat(url).startsWith("$SERVER_URL/s/")
    given()
      .redirects()
      .follow(false)
      .get(url.removePrefix(SERVER_URL))
      .then()
      .statusCode(308)
      .header("Location", equalTo("$SERVER_URL/v3/some/path"))
  }

  @Test
  fun `reuses the url of a known path`() {
    assertThat(shorten("/v3/same")).isEqualTo(shorten("/v3/same"))
    assertThat(shorten("/v3/same")).isNotEqualTo(shorten("/v3/other"))
  }

  @Test
  fun `reports unknown urls as not found`() {
    given().get("/s/unknown").then().statusCode(404)
  }

  private fun shorten(path: String): String =
    QuarkusTransaction.requiringNew().call { service.generateUrl(path) }
}
