/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.bring

import de.flavormate.testing.IsolatedEnvironmentResource.Companion.SERVER_URL
import de.flavormate.testing.TestAccounts
import de.flavormate.testing.TestIngredient
import de.flavormate.testing.createRecipe
import de.flavormate.testing.givenToken
import de.flavormate.testing.login
import io.quarkus.test.junit.QuarkusTest
import io.restassured.RestAssured.given
import io.restassured.path.json.JsonPath
import jakarta.inject.Inject
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

@QuarkusTest
class BringTest {
  @Inject lateinit var accounts: TestAccounts

  @Test
  fun `the link shows the recipe as ld+json without a login`() {
    val token = login(accounts.create()).access
    val recipeId =
      createRecipe(
        token,
        label = "Bread",
        ingredients = listOf(TestIngredient("Flour", 500.0), TestIngredient("Salt")),
      )
    val url =
      givenToken(token).post("/v3/bring/$recipeId").then().statusCode(200).extract().asString()
    assertThat(url).startsWith("$SERVER_URL/v3/bring/")

    val html = given().get(url.removePrefix(SERVER_URL)).then().statusCode(200).extract().asString()

    val json =
      JsonPath(
        html.substringAfter("""<script type="application/ld+json">""").substringBefore("</script>"),
      )
    assertThat(json.getString("'@type'")).isEqualTo("Recipe")
    assertThat(json.getString("name")).isEqualTo("Bread")
    assertThat(json.getString("recipeYield")).isEqualTo("2.0 portions")
    assertThat(json.getList<String>("recipeIngredient"))
      .containsExactlyInAnyOrder("500 Flour", "Salt")
  }

  @Test
  fun `only existing recipes can be shared`() {
    givenToken(login(accounts.create()).access).post("/v3/bring/unknown").then().statusCode(404)
  }
}
