/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.exceptions

import io.quarkus.test.junit.QuarkusTest
import io.restassured.RestAssured.given
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.equalTo
import org.hamcrest.Matchers.not
import org.hamcrest.Matchers.startsWith
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

@QuarkusTest
class ExceptionHandlerTest {
  @Test
  fun `own exceptions are returned with their details`() {
    given()
      .get("/test/exceptions/conflict")
      .then()
      .statusCode(409)
      .contentType("application/json")
      .body("statusCode", equalTo(409))
      .body("statusText", equalTo("CONFLICT"))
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
  fun `unknown paths are not found`() {
    given().get("/v3/unknown").then().statusCode(404)
  }
}
