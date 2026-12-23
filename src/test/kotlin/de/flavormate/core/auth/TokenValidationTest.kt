/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.core.auth

import de.flavormate.features.role.enums.RoleTypes
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.ADMIN_PASSWORD
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.ADMIN_USERNAME
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.SERVER_URL
import de.flavormate.testing.TestAccounts
import de.flavormate.testing.givenJson
import de.flavormate.testing.givenToken
import de.flavormate.testing.login
import de.flavormate.testing.requestLogin
import io.quarkus.test.junit.QuarkusTest
import io.restassured.RestAssured.given
import io.smallrye.jwt.build.Jwt
import io.smallrye.jwt.build.JwtClaimsBuilder
import jakarta.inject.Inject
import java.security.KeyPairGenerator
import java.time.Instant
import org.junit.jupiter.api.Test

/** Tests which tokens are accepted by protected endpoints */
@QuarkusTest
class TokenValidationTest {
  @Inject lateinit var accounts: TestAccounts

  @Test
  fun `accepts valid tokens`() {
    request(claims().expiresAt(Instant.now().plusSeconds(60)).sign(), expectedStatus = 200)
  }

  @Test
  fun `rejects requests without a valid token`() {
    given().get("/v3/accounts/self").then().statusCode(401)
    request("not-a-token", expectedStatus = 401)
    given()
      .header("Authorization", "Basic dXNlcjpwYXNzd29yZA==")
      .get("/v3/accounts/self")
      .then()
      .statusCode(401)
  }

  @Test
  fun `rejects expired tokens`() {
    request(claims().expiresAt(Instant.now().minusSeconds(3600)).sign(), expectedStatus = 401)
  }

  @Test
  fun `rejects tokens signed with another key`() {
    val otherKey = KeyPairGenerator.getInstance("RSA").generateKeyPair().private

    request(claims().sign(otherKey), expectedStatus = 401)
  }

  @Test
  fun `rejects tokens of unknown issuers`() {
    request(claims(issuer = "https://unknown.example.org").sign(), expectedStatus = 401)
  }

  @Test
  fun `rejects tokens without the required role`() {
    request(claims(role = RoleTypes.Share).sign(), expectedStatus = 403)
  }

  @Test
  fun `admin endpoints are only available to admins`() {
    val userToken = login(accounts.create()).access

    givenToken(userToken).get("/v3/admin/accounts").then().statusCode(403)
    given().get("/v3/admin/accounts").then().statusCode(401)
  }

  @Test
  fun `accounts disabled by an admin can not log in anymore`() {
    val account = accounts.create()
    val adminToken = login(ADMIN_USERNAME, ADMIN_PASSWORD).access

    givenJson(adminToken, mapOf("enabled" to false))
      .put("/v3/admin/account/${account.id}/activeState")
      .then()
      .statusCode(204)

    requestLogin(account.username, account.password).then().statusCode(401)
  }

  private fun claims(
    issuer: String = SERVER_URL,
    role: RoleTypes = RoleTypes.User,
  ): JwtClaimsBuilder = Jwt.issuer(issuer).subject(accounts.create().id).groups(role.name)

  private fun request(
    token: String,
    expectedStatus: Int,
  ) {
    givenToken(token).get("/v3/accounts/self").then().statusCode(expectedStatus)
  }
}
