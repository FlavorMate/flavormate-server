/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.category

import de.flavormate.testing.SeededIds.CATEGORY_CAKES
import de.flavormate.testing.TestAccounts
import de.flavormate.testing.createRecipe
import de.flavormate.testing.createRecipeWithImage
import de.flavormate.testing.getJson
import de.flavormate.testing.givenToken
import de.flavormate.testing.login
import io.quarkus.test.junit.QuarkusTest
import jakarta.inject.Inject
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource

@QuarkusTest
class CategoryTest {
  @Inject lateinit var accounts: TestAccounts

  private lateinit var token: String

  @BeforeEach
  fun createAccount() {
    token = login(accounts.create()).access
  }

  @ParameterizedTest
  @CsvSource("en, Cakes", "de, Kuchen")
  fun `labels are translated`(
    language: String,
    label: String,
  ) {
    createRecipe(token, categories = listOf(CATEGORY_CAKES))

    assertThat(
        getJson(token, "/v3/categories/$CATEGORY_CAKES?language=$language").getString("label"),
      )
      .isEqualTo(label)
    assertThat(
        getJson(token, "/v3/categories?language=$language&pageSize=-1")
          .getList<String>("data.label"),
      )
      .contains(label)
  }

  @Test
  fun `only categories with recipes are listed`() {
    createRecipe(token, categories = listOf(CATEGORY_CAKES))

    val categories = getJson(token, "/v3/categories?language=en&pageSize=-1")

    assertThat(categories.getList<String>("data.id")).contains(CATEGORY_CAKES)
    assertThat(categories.getList<Int>("data.recipeCount")).allMatch { it > 0 }
  }

  @Test
  fun `the newest image becomes the cover`() {
    createRecipeWithImage(token, categories = listOf(CATEGORY_CAKES))
    val newest = createRecipeWithImage(token, categories = listOf(CATEGORY_CAKES))

    val category = getJson(token, "/v3/categories/$CATEGORY_CAKES?language=en")

    assertThat(category.getString("cover.path")).contains(newest)
    assertThat(
        getJson(token, "/v3/categories/$CATEGORY_CAKES/recipes?pageSize=-1")
          .getList<String>("data.id"),
      )
      .contains(newest)
      .hasSize(category.getInt("recipeCount"))
  }

  @Test
  fun `groups contain all categories sorted by label`() {
    val groups = getJson(token, "/v3/category-groups?language=de&pageSize=-1")

    val categories = groups.getList<List<String>>("data.categories.label")
    assertThat(categories.flatten()).contains("Kuchen").doesNotContain("Cakes")
    assertThat(categories).allSatisfy { assertThat(it).isSorted() }
  }

  @ParameterizedTest
  @ValueSource(strings = ["de", "en"])
  fun `groups can be sorted by their translated label`(language: String) {
    val path = "/v3/category-groups?language=$language&pageSize=-1"
    val unsorted = getJson(token, path).getList<String>("data.label")

    val ascending = getJson(token, "$path&orderBy=Label")
    val descending = getJson(token, "$path&orderBy=Label&orderDirection=Descending")

    // The database decides how umlauts are sorted, so only compare both directions
    val labels = ascending.getList<String>("data.label")
    assertThat(labels).containsExactlyInAnyOrderElementsOf(unsorted).doesNotHaveDuplicates()
    assertThat(descending.getList<String>("data.label")).isEqualTo(labels.reversed())
    assertThat(ascending.getInt("metadata.totalElements")).isEqualTo(labels.size)
  }

  @Test
  fun `the search can be sorted by label`() {
    val path = "/v3/categories/search?language=en&query=c&pageSize=-1"

    val ascending = getJson(token, "$path&orderBy=Label").getList<String>("data.label")
    val descending =
      getJson(token, "$path&orderBy=Label&orderDirection=Descending").getList<String>("data.label")

    assertThat(ascending).hasSizeGreaterThan(1)
    assertThat(descending).isEqualTo(ascending.reversed())
    // Columns a list does not support are ignored
    assertThat(getJson(token, "$path&orderBy=CreatedOn").getList<String>("data.label"))
      .containsExactlyInAnyOrderElementsOf(ascending)
  }

  @Test
  fun `units are returned in the requested language`() {
    val german = getJson(token, "/v3/units?language=de&pageSize=-1").getList<String>("data.labelSg")
    val english =
      getJson(token, "/v3/units?language=en&pageSize=-1").getList<String>("data.labelSg")

    assertThat(german).contains("Teelöffel").doesNotContain("teaspoon")
    assertThat(english).contains("teaspoon").doesNotContain("Teelöffel")
  }

  @Test
  fun `a language is required`() {
    givenToken(token).get("/v3/categories").then().statusCode(400)
    givenToken(token).get("/v3/category-groups").then().statusCode(400)
    givenToken(token).get("/v3/units").then().statusCode(400)
  }
}
