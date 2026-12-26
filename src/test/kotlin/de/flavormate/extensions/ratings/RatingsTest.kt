/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.ratings

import de.flavormate.testing.TestAccounts
import de.flavormate.testing.awaitLiveUpdate
import de.flavormate.testing.createRecipe
import de.flavormate.testing.getJson
import de.flavormate.testing.givenJson
import de.flavormate.testing.givenToken
import de.flavormate.testing.login
import io.quarkus.test.junit.QuarkusTest
import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import jakarta.inject.Inject
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

@QuarkusTest
class RatingsTest {
  @Inject lateinit var accounts: TestAccounts

  @Test
  fun `combines the ratings of all accounts`() {
    val (first, second) = List(2) { login(accounts.create()).access }
    val recipeId = createRecipe(first)

    rate(first, recipeId, 1)
    rate(second, recipeId, 4)
    // Replaces the previous rating
    rate(first, recipeId, 5)

    val ratings = getJson(first, "/v3/ratings/$recipeId")
    assertThat(ratings.getInt("total")).isEqualTo(2)
    assertThat(ratings.getInt("star1")).isZero()
    assertThat(ratings.getInt("star4")).isEqualTo(1)
    assertThat(ratings.getInt("star5")).isEqualTo(1)
    assertThat(ratings.getDouble("average")).isEqualTo(4.5)
    assertThat(ratings.getDouble("ownRating")).isEqualTo(5.0)
  }

  @Test
  fun `deletes only the own rating`() {
    val (first, second) = List(2) { login(accounts.create()).access }
    val recipeId = createRecipe(first)
    rate(first, recipeId, 2)
    rate(second, recipeId, 3)

    givenToken(first).delete("/v3/ratings/$recipeId").then().statusCode(204)

    val ratings = getJson(first, "/v3/ratings/$recipeId")
    assertThat(ratings.getInt("total")).isEqualTo(1)
    assertThat(ratings.getDouble("average")).isEqualTo(3.0)
    assertThat(ratings.getString("ownRating")).isNull()
  }

  @Test
  fun `clients are told when ratings change`() {
    val token = login(accounts.create()).access
    val other = accounts.create()
    val otherToken = login(other).access
    val recipeId = createRecipe(token)

    fun totalAfter(action: () -> Unit) =
      awaitLiveUpdate(
        token,
        "/v3/websocket/common",
        onMessage = {
          val response = givenToken(token).get("/v3/ratings/$recipeId")
          // There is no content without ratings
          if (response.statusCode == 204) 0 else response.jsonPath().getInt("total")
        },
        action,
      )

    assertThat(totalAfter { rate(otherToken, recipeId, 4) }).isEqualTo("NewRatings" to 1)
    val deleted = totalAfter {
      givenToken(otherToken).delete("/v3/ratings/$recipeId").then().statusCode(204)
    }
    assertThat(deleted).isEqualTo("NewRatings" to 0)

    // Together with their account
    rate(otherToken, recipeId, 4)
    val accountDeleted = totalAfter {
      givenJson(otherToken, mapOf("password" to other.password))
        .post("/v3/accounts/self/delete")
        .then()
        .statusCode(204)
    }
    assertThat(accountDeleted).isEqualTo("NewRatings" to 0)
  }

  @Test
  fun `unknown recipes can't be rated`() {
    val token = login(accounts.create()).access

    givenJson(token, mapOf("rating" to 3)).put("/v3/ratings/unknown").then().statusCode(404)
    givenToken(token).get("/v3/ratings/unknown").then().statusCode(404)
    givenToken(token).delete("/v3/ratings/unknown").then().statusCode(404)
  }

  @ParameterizedTest
  @ValueSource(strings = ["0", "6", "-1", "4.5", "null"])
  fun `only 1 to 5 stars are accepted`(rating: String) {
    val token = login(accounts.create()).access
    val recipeId = createRecipe(token)

    givenToken(token)
      .contentType(ContentType.JSON)
      .body("""{"rating": $rating}""")
      .put("/v3/ratings/$recipeId")
      .then()
      .statusCode(400)

    givenToken(token).get("/v3/ratings/$recipeId").then().statusCode(204)
  }

  @Test
  fun `ratings need a login`() {
    given().get("/v3/ratings/some-recipe").then().statusCode(401)
    given().delete("/v3/ratings/some-recipe").then().statusCode(401)
  }

  private fun rate(
    token: String,
    recipeId: String,
    rating: Int,
  ) {
    givenJson(token, mapOf("rating" to rating)).put("/v3/ratings/$recipeId").then().statusCode(204)
  }
}
