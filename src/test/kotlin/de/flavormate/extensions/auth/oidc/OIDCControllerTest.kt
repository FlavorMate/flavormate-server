/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.auth.oidc

import io.quarkus.test.junit.QuarkusTest
import io.restassured.RestAssured.given
import org.hamcrest.Matchers.allOf
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.empty
import org.hamcrest.Matchers.startsWith
import org.junit.jupiter.api.Test

@QuarkusTest
class OIDCControllerTest {
  @Test
  fun `lists no providers if none are configured`() {
    given().get("/v3/oidc2/").then().statusCode(200).body("", empty<Any>())
  }

  @Test
  fun `forwards the login response to the app`() {
    given()
      .redirects()
      .follow(false)
      .get("/v3/oidc2/mobile-redirect?code=abc&state=xyz")
      .then()
      .statusCode(307)
      .header(
        "Location",
        allOf(
          startsWith("flavormate://oauth?"),
          containsString("code=abc"),
          containsString("state=xyz"),
        ),
      )
  }

  @Test
  fun `login requires a token`() {
    given().get("/v3/oidc2/login").then().statusCode(401)
  }
}
