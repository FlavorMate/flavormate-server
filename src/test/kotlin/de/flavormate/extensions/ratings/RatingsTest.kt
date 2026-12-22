/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.ratings

import de.flavormate.testing.TestAccounts
import de.flavormate.testing.createRecipe
import de.flavormate.testing.getJson
import de.flavormate.testing.givenJson
import de.flavormate.testing.givenToken
import de.flavormate.testing.login
import io.quarkus.test.junit.QuarkusTest
import jakarta.inject.Inject
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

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
  fun `unknown recipes can't be rated`() {
    givenJson(login(accounts.create()).access, mapOf("rating" to 3))
      .put("/v3/ratings/unknown")
      .then()
      .statusCode(404)
  }

  private fun rate(
    token: String,
    recipeId: String,
    rating: Int,
  ) {
    givenJson(token, mapOf("rating" to rating)).put("/v3/ratings/$recipeId").then().statusCode(204)
  }
}
