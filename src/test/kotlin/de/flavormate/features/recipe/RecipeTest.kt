/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.recipe

import de.flavormate.shared.enums.FilePath
import de.flavormate.shared.services.FileService
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.ADMIN_PASSWORD
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.ADMIN_USERNAME
import de.flavormate.testing.SeededIds.CATEGORY_CAKES
import de.flavormate.testing.TestAccounts
import de.flavormate.testing.createBook
import de.flavormate.testing.createDraft
import de.flavormate.testing.createRecipe
import de.flavormate.testing.createRecipeWithImage
import de.flavormate.testing.editRecipe
import de.flavormate.testing.fillDraft
import de.flavormate.testing.getDraft
import de.flavormate.testing.getJson
import de.flavormate.testing.getRecipe
import de.flavormate.testing.givenJson
import de.flavormate.testing.givenToken
import de.flavormate.testing.login
import de.flavormate.testing.newId
import de.flavormate.testing.publishDraft
import de.flavormate.testing.uniqueLabel
import de.flavormate.testing.updateDraft
import de.flavormate.testing.uploadDraftImage
import io.quarkus.test.junit.QuarkusTest
import jakarta.inject.Inject
import kotlin.random.Random
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource

@QuarkusTest
class RecipeTest {
  @Inject lateinit var accounts: TestAccounts

  @Inject lateinit var fileService: FileService

  private lateinit var token: String

  private lateinit var otherToken: String

  @BeforeEach
  fun createAccounts() {
    token = login(accounts.create()).access
    otherToken = login(accounts.create()).access
  }

  @Test
  fun `a recipe contains all of its images from old to new`() {
    val draftId = createDraft(token)
    fillDraft(token, draftId)
    val uploaded = List(9) { uploadDraftImage(token, draftId) }

    assertThat(getDraft(token, draftId).getList<String>("files.id")).isEqualTo(uploaded)

    val recipeId = publishDraft(token, draftId)
    val sorted =
      getJson(token, "/v3/recipes/$recipeId/files?orderBy=CreatedOn&pageSize=0")
        .getList<String>("data.id")
    assertThat(sorted).hasSize(9)
    assertThat(getRecipe(token, recipeId).getList<String>("files.id")).isEqualTo(sorted)
  }

  @Test
  fun `groups and rows are sorted by their index`() {
    val draftId = createDraft(token)
    fillDraft(token, draftId)
    val sorted = List(12) { "Row $it" }
    // Created in a different order than the one they are shown in
    val rows =
      sorted
        .mapIndexed { index, label -> mapOf("id" to newId(), "index" to index, "label" to label) }
        .shuffled(Random(1))
    updateDraft(
      token,
      draftId,
      "ingredientGroups" to rows.map { it + ("ingredients" to copyRows(rows)) },
      "instructionGroups" to rows.map { it + ("instructions" to copyRows(rows)) },
    )

    val draft = getDraft(token, draftId)
    val recipe = getRecipe(token, publishDraft(token, draftId))

    for (json in listOf(draft, recipe)) {
      for ((groups, items) in
        listOf("ingredientGroups" to "ingredients", "instructionGroups" to "instructions")) {
        // The draft had one group before
        val labels = json.getList<String?>("$groups.label").filterNotNull()
        assertThat(labels).isEqualTo(sorted)
        assertThat(json.getList<Int>("$groups.index")).isSorted()
        assertThat(json.getList<List<String>>("$groups.$items.label").filter { it.size > 1 })
          .hasSize(12)
          .allSatisfy { assertThat(it).isEqualTo(sorted) }
      }
    }
  }

  private fun copyRows(rows: List<Map<String, Any>>) = rows.map { it + ("id" to newId()) }

  @Test
  fun `recipes are visible for everyone`() {
    val recipeId = createRecipe(token, label = "Shared")

    assertThat(getRecipe(otherToken, recipeId).getString("label")).isEqualTo("Shared")
  }

  @Test
  fun `search ignores the case and sorts by label`() {
    val marker = uniqueLabel("Search")
    for (label in listOf("b $marker", "C $marker", "a $marker")) createRecipe(token, label = label)

    val result =
      getJson(
        token,
        "/v3/recipes/search?query=${marker.uppercase()}&orderBy=Label&orderDirection=Descending",
      )

    assertThat(result.getList<String>("data.label"))
      .containsExactly("C $marker", "b $marker", "a $marker")
    assertThat(result.getInt("metadata.totalElements")).isEqualTo(3)
  }

  @Test
  fun `wildcards have no meaning in a search`() {
    val marker = uniqueLabel("Search")
    val id = createRecipe(token, label = "$marker 100%_\\ rye")
    createRecipe(token, label = "$marker 100 g rye")

    fun search(query: String) =
      givenToken(token)
        .queryParam("query", query)
        .get("/v3/recipes/search")
        .then()
        .statusCode(200)
        .extract()
        .path<List<String>>("data.id")

    for (query in listOf("$marker 100%", "$marker 100%_", "$marker 100%_\\")) {
      assertThat(search(query)).describedAs(query).containsExactly(id)
    }
    assertThat(search("$marker%rye")).isEmpty()
    assertThat(search("$marker 100____ rye")).isEmpty()
  }

  @Test
  fun `images are only accessible through their own recipe`() {
    val recipeId = createRecipeWithImage(token)
    val otherId = createRecipe(token)
    val path = getRecipe(token, recipeId).getString("files[0].path")

    givenToken(token).get("$path?resolution=Original").then().statusCode(200)
    givenToken(token)
      .get("${path.replace(recipeId, otherId)}?resolution=Original")
      .then()
      .statusCode(404)
  }

  @ParameterizedTest
  @CsvSource(
    "Vegan, Vegan",
    "Vegetarian, Vegan Vegetarian",
    "Fish, Vegan Vegetarian Fish",
    "Meat, Vegan Vegetarian Fish Meat",
  )
  fun `random recipes match the diet`(
    diet: String,
    allowed: String,
  ) {
    for (recipeDiet in listOf("Vegan", "Vegetarian", "Fish", "Meat")) {
      createRecipe(token, diet = recipeDiet, course = "Drink")
    }

    val result = getJson(token, "/v3/recipes/random?diet=$diet&course=Drink&pageSize=-1")

    assertThat(result.getList<String>("data.diet").toSet()).isEqualTo(allowed.split(" ").toSet())
    assertThat(result.getInt("metadata.totalElements")).isEqualTo(result.getList<Any>("data").size)
  }

  @Test
  fun `random recipes don't need a course`() {
    val recipeId = createRecipe(token)

    val result = getJson(token, "/v3/recipes/random?diet=Vegan&pageSize=-1")

    assertThat(result.getList<String>("data.id")).contains(recipeId)
  }

  @ParameterizedTest
  @ValueSource(strings = ["", "?diet=Unknown"])
  fun `random recipes need valid parameters`(parameters: String) {
    val status = if ("Unknown" in parameters) 404 else 400

    givenToken(token).get("/v3/recipes/random$parameters").then().statusCode(status)
  }

  @ParameterizedTest
  @ValueSource(strings = ["", "?language=", "?language=fr", "?language=EN"])
  fun `recipes need a supported language`(parameters: String) {
    val recipeId = createRecipe(token, categories = listOf(CATEGORY_CAKES))

    givenToken(token).get("/v3/recipes/$recipeId$parameters").then().statusCode(400)
  }

  @Test
  fun `only the owner or an admin can edit and delete a recipe`() {
    val recipeId = createRecipe(token)

    givenToken(otherToken).post("/v3/recipes/$recipeId").then().statusCode(403)
    givenToken(otherToken).delete("/v3/recipes/$recipeId").then().statusCode(403)
    getRecipe(token, recipeId)

    givenToken(adminToken()).delete("/v3/recipes/$recipeId").then().statusCode(200)
    givenToken(token).get("/v3/recipes/$recipeId?language=en").then().statusCode(404)
  }

  @Test
  fun `deleting a recipe removes it everywhere`() {
    val tag = uniqueLabel("tag")
    val recipeId =
      createRecipeWithImage(token, tags = listOf(tag), categories = listOf(CATEGORY_CAKES))
    val fileId = getRecipe(token, recipeId).getString("cover.id")
    val tagId = getRecipe(token, recipeId).getString("tags[0].id")
    val bookId = createBook(token)
    givenToken(token).put("/v3/books/$bookId/recipes/$recipeId").then().statusCode(204)
    val draftId = editRecipe(token, recipeId)

    givenToken(token).delete("/v3/recipes/$recipeId").then().statusCode(200)

    givenToken(token).get("/v3/recipes/$recipeId?language=en").then().statusCode(404)
    givenToken(token).get("/v3/recipe-drafts/$draftId?language=en").then().statusCode(404)
    val book = getJson(token, "/v3/books/$bookId")
    assertThat(book.getInt("recipeCount")).isZero()
    assertThat(book.getString("cover")).isNull()
    assertThat(getJson(token, "/v3/tags/$tagId").getInt("recipeCount")).isZero()
    assertThat(
        getJson(token, "/v3/categories/$CATEGORY_CAKES/recipes?pageSize=-1")
          .getList<String>("data.id"),
      )
      .doesNotContain(recipeId)
    assertThat(fileService.readPath(FilePath.Recipe, fileId)).doesNotExist()
  }

  @Test
  fun `only admins can transfer a recipe`() {
    val newOwner = accounts.create()
    val recipeId = createRecipe(token)
    val form = mapOf("newOwner" to newOwner.id)

    givenJson(token, form).put("/v3/recipes/$recipeId/transfer").then().statusCode(403)
    givenJson(adminToken(), form).put("/v3/recipes/$recipeId/transfer").then().statusCode(204)

    assertThat(getRecipe(token, recipeId).getString("ownedBy.id")).isEqualTo(newOwner.id)
    givenToken(token).delete("/v3/recipes/$recipeId").then().statusCode(403)
    givenToken(login(newOwner).access).delete("/v3/recipes/$recipeId").then().statusCode(200)
  }

  @Test
  fun `recipes can only be transferred to existing accounts`() {
    val recipeId = createRecipe(token)

    givenJson(adminToken(), mapOf("newOwner" to "unknown"))
      .put("/v3/recipes/$recipeId/transfer")
      .then()
      .statusCode(404)
  }

  private fun adminToken() = login(ADMIN_USERNAME, ADMIN_PASSWORD).access
}
