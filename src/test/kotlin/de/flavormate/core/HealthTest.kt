/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.core

import io.quarkus.test.junit.QuarkusTest
import io.restassured.RestAssured.given
import org.hamcrest.Matchers.containsStringIgnoringCase
import org.hamcrest.Matchers.equalTo
import org.hamcrest.Matchers.hasItem
import org.junit.jupiter.api.Test

/** The Docker image uses this check, so it must not need a login */
@QuarkusTest
class HealthTest {
  @Test
  fun `the health check includes the database`() {
    given()
      .get("/q/health")
      .then()
      .statusCode(200)
      .body("status", equalTo("UP"))
      .body("checks.name", hasItem(containsStringIgnoringCase("database")))
  }

  @Test
  fun `the server can be checked without the database`() {
    given().get("/q/health/live").then().statusCode(200).body("status", equalTo("UP"))
  }
}
