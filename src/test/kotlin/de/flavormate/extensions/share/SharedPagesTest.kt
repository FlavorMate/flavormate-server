/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.share

import de.flavormate.testing.IsolatedEnvironmentResource.Companion.SERVER_URL
import de.flavormate.testing.SeededIds.CATEGORY_CAKES
import de.flavormate.testing.SeededIds.UNIT_GRAM_EN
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
import org.hamcrest.Matchers.containsString
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

/** Public pages that contain the text of a recipe, which can be written by any user */
@QuarkusTest
class SharedPagesTest {
  @Inject lateinit var accounts: TestAccounts

  @Test
  fun `the share page does not run code from a recipe`() {
    val token = login(accounts.create()).access
    val shortUrl = create(token, "/v3/share/${createMaliciousRecipe(token)}")
    val url =
      given().redirects().follow(false).get(shortUrl.removePrefix(SERVER_URL)).header("Location")

    assertIsSafe(getPage(url))
  }

  @Test
  fun `the bring page does not run code from a recipe`() {
    val token = login(accounts.create()).access

    assertIsSafe(getPage(create(token, "/v3/bring/${createMaliciousRecipe(token)}")))
  }

  @Test
  fun `the pages keep the order of ingredients`() {
    val token = login(accounts.create()).access
    val labels = List(12) { "Ingredient-$it!" }
    val recipeId = createRecipe(token, ingredients = labels.map { TestIngredient(it) })

    val sharePage = getPage(getShareUrl(token, recipeId)).substringAfter("<body")
    assertThat(labels.sortedBy { sharePage.indexOf(it) }).isEqualTo(labels)

    val bringPage = getPage(create(token, "/v3/bring/$recipeId"))
    assertThat(labels.sortedBy { bringPage.indexOf(it) }).isEqualTo(labels)
  }

  @ParameterizedTest
  @CsvSource("de, '0,50'", "en, 0.50")
  fun `amounts use the format of the language`(
    language: String,
    amount: String,
  ) {
    val token = login(accounts.create()).access
    val ingredient = TestIngredient("Salt", 0.5, UNIT_GRAM_EN)
    val url = getShareUrl(token, createRecipe(token, ingredients = listOf(ingredient)))

    given()
      .header("Accept-Language", language)
      .get(url.removePrefix(SERVER_URL))
      .then()
      .statusCode(200)
      .body(containsString("$amount g"))
  }

  @ParameterizedTest
  @CsvSource("de, Zutaten", "fr, Ingredients", "'fr, de;q=0.5', Zutaten")
  fun `the share page falls back to a supported language`(
    language: String,
    text: String,
  ) {
    val token = login(accounts.create()).access
    val url = getShareUrl(token, createRecipe(token, categories = listOf(CATEGORY_CAKES)))

    val html =
      given()
        .header("Accept-Language", language)
        .get(url.removePrefix(SERVER_URL))
        .then()
        .statusCode(200)
        .extract()
        .asString()
    assertThat(html).contains(text)
  }

  private fun getShareUrl(
    token: String,
    recipeId: String,
  ): String {
    val shortUrl = create(token, "/v3/share/$recipeId")
    return given()
      .redirects()
      .follow(false)
      .get(shortUrl.removePrefix(SERVER_URL))
      .header("Location")
  }

  private fun createMaliciousRecipe(token: String) =
    createRecipe(token, label = LABEL, instructions = listOf(LABEL))

  private fun create(
    token: String,
    path: String,
  ): String = givenToken(token).post(path).then().statusCode(200).extract().asString()

  private fun getPage(url: String): String =
    given().get(url.removePrefix(SERVER_URL)).then().statusCode(200).extract().asString()

  private fun assertIsSafe(html: String) {
    assertThat(html).doesNotContain("<script>alert", "<!--<script")

    // The data itself must not change
    val json =
      html.substringAfter("""<script type="application/ld+json">""").substringBefore("</script>")
    assertThat(JsonPath(json).getString("name")).isEqualTo(LABEL)
  }

  companion object {
    private const val LABEL = """Soup </script><script>alert("1 & 2")</script> <!--<script>"""
  }
}
