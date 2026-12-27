/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.core.features

import de.flavormate.testing.TestAccounts
import de.flavormate.testing.givenToken
import de.flavormate.testing.login
import io.quarkus.test.junit.QuarkusTest
import io.restassured.RestAssured.given
import jakarta.inject.Inject
import org.eclipse.microprofile.config.inject.ConfigProperty
import org.hamcrest.Matchers.containsInAnyOrder
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.Test

@QuarkusTest
class FeaturesTest {
  @Inject lateinit var accounts: TestAccounts

  @ConfigProperty(name = "quarkus.application.version") lateinit var version: String

  @Test
  fun `lists the enabled features`() {
    given()
      .get("/v3/features/")
      .then()
      .statusCode(200)
      .body(
        "",
        containsInAnyOrder(
          "Bring",
          "Recovery",
          "Registration",
          "Share",
          "Ratings",
          "Import",
          "Export",
        ),
      )
  }

  @Test
  fun `disabled features are not available`() {
    val token = login(accounts.create()).access

    givenToken(token).get("/v3/stories").then().statusCode(404)
    givenToken(token).get("/v3/story-drafts").then().statusCode(404)
  }

  @Test
  fun `returns the version of the server`() {
    given().get("/v3/version/").then().statusCode(200).body(equalTo(version))
  }
}
