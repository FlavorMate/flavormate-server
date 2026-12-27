/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.testing

import io.restassured.http.ContentType
import io.restassured.path.json.JsonPath
import io.restassured.specification.RequestSpecification
import java.util.UUID

data class TestIngredient(
  val label: String,
  val amount: Double? = null,
  val unit: String? = null,
  val nutrition: Map<String, Any>? = null,
)

/** Ids of rows that are inserted by the migrations */
object SeededIds {
  const val CATEGORY_CAKES = "84031d37-a902-4a01-b1dd-b322afa86b7a"
  const val CATEGORY_COOKIES = "6a4d618e-e085-4336-834d-6c5e662452b1"
  const val UNIT_GRAM_EN = "c4e31f89-ee0f-4e36-a4f4-a884b1da655f"
  const val UNIT_KILOGRAM_EN = "5e5bdde4-d4cd-4dd4-8803-ea800887edca"
}

fun givenJson(
  token: String,
  body: Any,
): RequestSpecification = givenToken(token).contentType(ContentType.JSON).body(body)

/** Fails if the request is not successful */
fun getJson(
  token: String,
  path: String,
): JsonPath = givenToken(token).get(path).then().statusCode(200).extract().jsonPath()

fun uniqueLabel(prefix: String): String = "$prefix ${UUID.randomUUID()}"

fun newId(): String = UUID.randomUUID().toString()

fun createDraft(token: String): String =
  givenToken(token).post("/v3/recipe-drafts").then().statusCode(200).extract().asString()

fun updateDraft(
  token: String,
  draftId: String,
  vararg changes: Pair<String, Any?>,
) {
  givenJson(token, mapOf(*changes)).put("/v3/recipe-drafts/$draftId").then().statusCode(204)
}

fun getDraft(
  token: String,
  draftId: String,
): JsonPath = getJson(token, "/v3/recipe-drafts/$draftId?language=en")

/** Returns the id of the recipe */
fun publishDraft(
  token: String,
  draftId: String,
): String =
  givenToken(token).post("/v3/recipe-drafts/$draftId").then().statusCode(200).extract().asString()

/** Returns the id of the draft */
fun editRecipe(
  token: String,
  recipeId: String,
): String =
  givenToken(token).post("/v3/recipes/$recipeId").then().statusCode(200).extract().asString()

fun getRecipe(
  token: String,
  recipeId: String,
): JsonPath = getJson(token, "/v3/recipes/$recipeId?language=en")

/** Fills a draft the way the app does: rows are created first and get their values afterwards. */
fun fillDraft(
  token: String,
  draftId: String,
  label: String = "Recipe",
  diet: String = "Vegan",
  course: String = "MainDish",
  categories: List<String> = listOf(),
  tags: List<String> = listOf(),
  ingredients: List<TestIngredient> = listOf(TestIngredient("Salt")),
  instructions: List<String> = listOf("Mix everything"),
) {
  updateDraft(
    token,
    draftId,
    "label" to label,
    "diet" to diet,
    "course" to course,
    "cookTime" to "PT20M",
    "serving" to mapOf("amount" to 2, "label" to "portions"),
    "categories" to categories,
    "tags" to tags,
  )

  val group = mapOf("id" to newId())
  val rows = ingredients.map { newId() to it }

  updateDraft(
    token,
    draftId,
    "ingredientGroups" to listOf(group),
    "instructionGroups" to listOf(group),
  )
  updateDraft(
    token,
    draftId,
    "ingredientGroups" to
      listOf(
        group +
          ("ingredients" to rows.map { (id, row) -> mapOf("id" to id, "label" to row.label) }),
      ),
    "instructionGroups" to
      listOf(
        group + ("instructions" to instructions.map { mapOf("id" to newId(), "label" to it) }),
      ),
  )
  updateDraft(
    token,
    draftId,
    "ingredientGroups" to
      listOf(
        group +
          ("ingredients" to
            rows.map { (id, row) ->
              mapOf("id" to id, "amount" to row.amount, "unit" to row.unit) +
                listOfNotNull(row.nutrition?.let { "nutrition" to it })
            }),
      ),
  )
}

/** Creates and publishes a recipe, returns its id */
fun createRecipe(
  token: String,
  label: String = "Recipe",
  diet: String = "Vegan",
  course: String = "MainDish",
  categories: List<String> = listOf(),
  tags: List<String> = listOf(),
  ingredients: List<TestIngredient> = listOf(TestIngredient("Salt")),
  instructions: List<String> = listOf("Mix everything"),
): String {
  val draftId = createDraft(token)
  fillDraft(
    token,
    draftId,
    label,
    diet,
    course,
    categories,
    tags,
    ingredients,
    instructions,
  )
  return publishDraft(token, draftId)
}

/** Creates a book, returns its id */
fun createBook(
  token: String,
  label: String = "Book",
  visible: Boolean = false,
): String {
  val id =
    givenJson(token, mapOf("label" to label))
      .post("/v3/books")
      .then()
      .statusCode(200)
      .extract()
      .asString()
  if (visible) {
    givenJson(token, mapOf("visible" to true)).put("/v3/books/$id").then().statusCode(204)
  }
  return id
}
