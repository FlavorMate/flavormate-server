/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.search

import de.flavormate.testing.TestAccounts
import de.flavormate.testing.createBook
import de.flavormate.testing.createRecipe
import de.flavormate.testing.createRecipeWithImage
import de.flavormate.testing.getJson
import de.flavormate.testing.givenToken
import de.flavormate.testing.login
import de.flavormate.testing.uniqueLabel
import io.quarkus.test.junit.QuarkusTest
import jakarta.inject.Inject
import org.assertj.core.api.Assertions.assertThat
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

@QuarkusTest
class SearchTest {
  @Inject lateinit var accounts: TestAccounts

  private lateinit var token: String

  @BeforeEach
  fun createAccount() {
    token = login(accounts.create()).access
  }

  @Test
  fun `private books are only found by their owner`() {
    val label = uniqueLabel("Book")
    val private = createBook(token, "$label private")
    val visible = createBook(token, "$label visible", visible = true)
    val other = login(accounts.create()).access

    assertThat(search(token, label).ids()).containsExactlyInAnyOrder(private, visible)
    assertThat(search(other, label).ids()).containsExactly(visible)
  }

  @Test
  fun `categories are found once in the requested language`() {
    assertThat(search(token, "Cakes", language = "en").sources()).containsExactly("Category")
    assertThat(search(token, "Cakes", language = "de")).isEmpty()
    assertThat(search(token, "Kuchen", language = "de").sources()).contains("Category")
  }

  @Test
  fun `only searches the requested types`() {
    val label = uniqueLabel("Mixed")
    val recipeId = createRecipe(token, label = label)
    val bookId = createBook(token, label)

    assertThat(search(token, label).ids()).containsExactlyInAnyOrder(recipeId, bookId)
    assertThat(search(token, label, filter = "Recipe").ids()).containsExactly(recipeId)
    assertThat(search(token, label, filter = "Book").ids()).containsExactly(bookId)
  }

  @Test
  fun `better matches come first`() {
    val label = uniqueLabel("Match")
    createRecipe(token, label = "$label with more text")
    createRecipe(token, label = label)

    assertThat(search(token, label.lowercase()).map { it["label"] })
      .containsExactly(label, "$label with more text")
  }

  @ParameterizedTest
  @ValueSource(strings = ["accounts", "books", "categories", "tags"])
  fun `wildcards have no meaning in the search of a single type`(type: String) {
    for (query in listOf("%", "_")) {
      givenToken(token)
        .queryParam("query", query)
        .queryParam("language", "en")
        .get("/v3/$type/search")
        .then()
        .statusCode(200)
        .body("metadata.totalElements", equalTo(0))
    }
  }

  @Test
  fun `wildcards have no meaning`() {
    val label = uniqueLabel("Wildcard")
    createRecipe(token, label = label)

    assertThat(search(token, label)).hasSize(1)
    assertThat(search(token, label.replace(" ", "_"))).isEmpty()
  }

  @Test
  fun `results link to their cover`() {
    val label = uniqueLabel("Cover")
    createRecipeWithImage(token, label = label)

    val cover = search(token, label).single()["cover"]

    givenToken(token).get("$cover?resolution=Original").then().statusCode(200)
  }

  private fun search(
    token: String,
    term: String,
    language: String = "en",
    filter: String = "Account,Book,Category,Recipe,Story,Tag",
  ): List<Map<String, String>> =
    givenToken(token)
      .queryParam("query", term)
      .queryParam("language", language)
      .queryParam("filter", filter)
      .get("/v3/search")
      .then()
      .statusCode(200)
      .extract()
      .jsonPath()
      .getList("data")

  private fun List<Map<String, String>>.ids() = map { it["id"] }

  private fun List<Map<String, String>>.sources() = map { it["source"] }

  /** They have a meaning in a path, so they only work as a parameter */
  @ParameterizedTest
  @ValueSource(strings = [".", "..", "\\", "/", "100 %", "a+b", "?&#"])
  fun `special characters can be searched`(text: String) {
    val label = "${uniqueLabel("Special")} $text"
    val recipeId = createRecipe(token, label = label)

    assertThat(search(token, label).ids()).containsExactly(recipeId)
    assertThat(search(token, text, filter = "Recipe").map { it["label"]!! }).isNotEmpty().allMatch {
      text in it
    }
  }

  @Test
  fun `a search needs a term`() {
    for (query in listOf("", "&query=", "&query=%20")) {
      givenToken(token)
        .urlEncodingEnabled(false)
        .get("/v3/search?language=en&filter=Recipe$query")
        .then()
        .statusCode(400)
    }
  }

  @Test
  fun `the term can still be part of the path`() {
    val label = uniqueLabel("Path")
    val recipeId = createRecipe(token, label = label)

    val result = getJson(token, "/v3/search/$label?language=en&filter=Recipe")

    assertThat(result.getList<String>("data.id")).containsExactly(recipeId)
  }
}
