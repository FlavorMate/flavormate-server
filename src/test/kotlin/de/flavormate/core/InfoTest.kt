/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.core

import de.flavormate.testing.IsolatedEnvironmentResource.Companion.ADMIN_PASSWORD
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.ADMIN_USERNAME
import de.flavormate.testing.TestAccounts
import de.flavormate.testing.givenToken
import de.flavormate.testing.login
import io.quarkus.test.junit.QuarkusTest
import io.restassured.RestAssured.given
import jakarta.inject.Inject
import org.assertj.core.api.Assertions.assertThat
import org.hamcrest.Matchers.notNullValue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

@QuarkusTest
class InfoTest {
  @Inject lateinit var accounts: TestAccounts

  @ParameterizedTest
  @ValueSource(strings = ["/q/info", "/q/info/", "/q//info", "/q/./info", "/q/info;a=b"])
  fun `technical information is only for admins`(path: String) {
    val user = login(accounts.create()).access

    val anonymous = given().urlEncodingEnabled(false).get(path)
    assertThat(anonymous.statusCode).isIn(401, 404)
    assertThat(givenToken(user).urlEncodingEnabled(false).get(path).statusCode).isIn(403, 404)
  }

  @Test
  fun `admins see the versions`() {
    givenToken(login(ADMIN_USERNAME, ADMIN_PASSWORD).access)
      .get("/q/info")
      .then()
      .statusCode(200)
      .body("java.version", notNullValue())
  }

  @Test
  fun `the version of the server is public`() {
    given().get("/v3/version").then().statusCode(200)
  }
}
