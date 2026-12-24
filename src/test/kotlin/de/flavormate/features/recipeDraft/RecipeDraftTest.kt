/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.recipeDraft

import de.flavormate.features.recipeDraft.repositories.RecipeDraftRepository
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.ADMIN_PASSWORD
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.ADMIN_USERNAME
import de.flavormate.testing.SeededIds.CATEGORY_CAKES
import de.flavormate.testing.SeededIds.CATEGORY_COOKIES
import de.flavormate.testing.SeededIds.UNIT_GRAM_EN
import de.flavormate.testing.TestAccounts
import de.flavormate.testing.TestIngredient
import de.flavormate.testing.createDraft
import de.flavormate.testing.createRecipe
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
import io.quarkus.narayana.jta.QuarkusTransaction
import io.quarkus.test.junit.QuarkusTest
import io.restassured.path.json.JsonPath
import jakarta.inject.Inject
import java.time.Duration
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import org.assertj.core.api.Assertions.assertThat
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

@QuarkusTest
class RecipeDraftTest {
  @Inject lateinit var accounts: TestAccounts

  @Inject lateinit var draftRepository: RecipeDraftRepository

  private lateinit var token: String

  @BeforeEach
  fun createAccount() {
    token = login(accounts.create()).access
  }

  // Updates

  @Test
  fun `fields that are not sent stay unchanged`() {
    val id = createDraft(token)
    updateDraft(
      token,
      id,
      "label" to "Soup",
      "description" to "Warm",
      "url" to "https://example.org/soup",
      "prepTime" to "PT10M",
      "serving" to mapOf("amount" to 4, "label" to "plates"),
      "tags" to listOf("winter"),
    )

    updateDraft(token, id, "cookTime" to "PT1H", "serving" to mapOf("amount" to 2))

    val draft = getDraft(token, id)
    assertThat(draft.getString("label")).isEqualTo("Soup")
    assertThat(draft.getString("description")).isEqualTo("Warm")
    assertThat(draft.getString("url")).isEqualTo("https://example.org/soup")
    assertThat(draft.duration("prepTime")).isEqualTo(Duration.ofMinutes(10))
    assertThat(draft.duration("cookTime")).isEqualTo(Duration.ofHours(1))
    assertThat(draft.getDouble("serving.amount")).isEqualTo(2.0)
    assertThat(draft.getString("serving.label")).isEqualTo("plates")
    assertThat(draft.getList<String>("tags")).containsExactly("winter")
  }

  @Test
  fun `null and blank values clear a field`() {
    val id = createDraft(token)
    updateDraft(token, id, "label" to "Soup", "description" to "Warm", "url" to "https://a.org")

    updateDraft(token, id, "label" to "  ", "description" to null, "url" to null)

    val draft = getDraft(token, id)
    assertThat(draft.getString("label")).isNull()
    assertThat(draft.getString("description")).isNull()
    assertThat(draft.getString("url")).isNull()
  }

  @ParameterizedTest
  @ValueSource(strings = ["javascript:alert(1)", "data:text/html,x", "ftp://a.org", "a.org"])
  fun `only web addresses are accepted as url`(url: String) {
    val id = createDraft(token)
    updateDraft(token, id, "url" to "https://example.org/soup?utm_source=mail")

    givenJson(token, mapOf("url" to url)).put("/v3/recipe-drafts/$id").then().statusCode(400)

    assertThat(getDraft(token, id).getString("url")).isEqualTo("https://example.org/soup")
  }

  @Test
  fun `a rejected update saves nothing`() {
    val id = createDraft(token)
    updateDraft(token, id, "label" to "Soup")

    givenJson(token, mapOf("label" to "Cake", "url" to "javascript:alert(1)"))
      .put("/v3/recipe-drafts/$id")
      .then()
      .statusCode(400)

    assertThat(getDraft(token, id).getString("label")).isEqualTo("Soup")
  }

  @Test
  fun `publishing drops invalid urls of older drafts`() {
    val id = createDraft(token)
    fillDraft(token, id)
    QuarkusTransaction.requiringNew().run {
      draftRepository.findById(id)!!.url = "javascript:alert(1)"
    }

    assertThat(getRecipe(token, publishDraft(token, id)).getString("url")).isNull()
  }

  @Test
  fun `tags are saved in kebab case`() {
    val id = createDraft(token)

    updateDraft(token, id, "tags" to listOf("Quick & Easy", "Süßes", "!!"))

    assertThat(getDraft(token, id).getList<String>("tags")).containsExactly("quick-easy", "süßes")
  }

  @Test
  fun `categories are replaced by the sent ones`() {
    val id = createDraft(token)
    updateDraft(token, id, "categories" to listOf(CATEGORY_CAKES))

    updateDraft(token, id, "categories" to listOf(CATEGORY_COOKIES))

    assertThat(getDraft(token, id).getList<String>("categories.id"))
      .containsExactly(CATEGORY_COOKIES)
  }

  @Test
  fun `new groups and rows are appended with the sent id`() {
    val id = createDraft(token)
    val groups = List(3) { newId() }

    // Instruction groups must not influence the index of ingredient groups
    updateDraft(token, id, "instructionGroups" to listOf(mapOf("id" to newId())))
    for (group in groups) {
      updateDraft(
        token,
        id,
        "ingredientGroups" to listOf(mapOf("id" to group, "label" to "Group")),
      )
    }

    val draft = getDraft(token, id)
    assertThat(draft.sortedIds("ingredientGroups")).isEqualTo(groups)
    assertThat(draft.getList<Int>("ingredientGroups.index")).containsExactlyInAnyOrder(0, 1, 2)
  }

  @Test
  fun `rows can be changed, moved and deleted`() {
    val id = createDraft(token)
    val group = mapOf("id" to newId())
    val (first, second, third) = List(3) { newId() }
    updateDraft(token, id, "instructionGroups" to listOf(group))
    updateInstructions(
      id,
      group,
      mapOf("id" to first, "label" to "first"),
      mapOf("id" to second, "label" to "second"),
      mapOf("id" to third, "label" to "third"),
    )

    updateInstructions(
      id,
      group,
      mapOf("id" to first, "index" to 2),
      mapOf("id" to second, "delete" to true),
      mapOf("id" to third, "index" to 1, "label" to "changed"),
    )

    val draft = getDraft(token, id)
    assertThat(draft.sortedIds("instructionGroups[0].instructions")).containsExactly(third, first)
    assertThat(draft.sortedLabels("instructionGroups[0].instructions"))
      .containsExactly("changed", "first")
  }

  @Test
  fun `ids of other drafts are not reused`() {
    val group = mapOf("id" to newId())
    val otherDraft = createDraft(token)
    updateDraft(token, otherDraft, "ingredientGroups" to listOf(group))
    val id = createDraft(token)

    updateDraft(token, id, "ingredientGroups" to listOf(group))

    assertThat(getDraft(token, otherDraft).getList<String>("ingredientGroups.id"))
      .containsExactly(group["id"])
    assertThat(getDraft(token, id).getList<String>("ingredientGroups.id"))
      .hasSize(1)
      .doesNotContain(group["id"])
  }

  @Test
  fun `new groups and rows are saved with all their values`() {
    val id = createDraft(token)
    val flour =
      mapOf(
        "id" to newId(),
        "label" to "Flour",
        "index" to 1,
        "amount" to 500,
        "unit" to UNIT_GRAM_EN,
        "nutrition" to mapOf("energyKcal" to 340),
      )
    val salt = mapOf("id" to newId(), "label" to "Salt", "index" to 0)
    val step = mapOf("id" to newId(), "label" to "Mix")

    updateDraft(
      token,
      id,
      "ingredientGroups" to
        listOf(mapOf("id" to newId(), "label" to "Dough", "ingredients" to listOf(flour, salt))),
      "instructionGroups" to listOf(mapOf("id" to newId(), "instructions" to listOf(step))),
    )

    val draft = getDraft(token, id)
    assertThat(draft.getString("ingredientGroups[0].label")).isEqualTo("Dough")
    assertThat(draft.sortedIds("ingredientGroups[0].ingredients"))
      .containsExactly(salt["id"], flour["id"])
    val row = draft.row("ingredientGroups[0].ingredients", "Flour")
    assertThat((row["amount"] as Number).toDouble()).isEqualTo(500.0)
    assertThat((row["unit"] as Map<*, *>)["id"]).isEqualTo(UNIT_GRAM_EN)
    assertThat(((row["nutrition"] as Map<*, *>)["energyKcal"] as Number).toDouble())
      .isEqualTo(340.0)
    assertThat(draft.sortedIds("instructionGroups[0].instructions")).containsExactly(step["id"])
  }

  @Test
  fun `deleting unknown groups and rows changes nothing`() {
    val id = createDraft(token)
    val group = mapOf("id" to newId())
    val unknown = listOf(mapOf("id" to newId(), "delete" to true))
    updateDraft(
      token,
      id,
      "ingredientGroups" to listOf(group),
      "instructionGroups" to listOf(group),
    )

    updateDraft(token, id, "ingredientGroups" to unknown, "instructionGroups" to unknown)
    updateDraft(
      token,
      id,
      "ingredientGroups" to listOf(group + ("ingredients" to unknown)),
      "instructionGroups" to listOf(group + ("instructions" to unknown)),
    )

    val draft = getDraft(token, id)
    assertThat(draft.getList<Any>("ingredientGroups")).hasSize(1)
    assertThat(draft.getList<Any>("ingredientGroups[0].ingredients")).isEmpty()
    assertThat(draft.getList<Any>("instructionGroups")).hasSize(1)
    assertThat(draft.getList<Any>("instructionGroups[0].instructions")).isEmpty()
  }

  /** The app sends the number of rows as index of a new row */
  @ParameterizedTest
  @ValueSource(booleans = [true, false])
  fun `rows added after a deletion are the last ones`(sendIndex: Boolean) {
    val id = createDraft(token)
    val group = mapOf("id" to newId())
    val rows = List(4) { newId() }
    val added = newId()
    updateInstructions(id, group, *rows.map { mapOf("id" to it) }.toTypedArray())
    updateInstructions(
      id,
      group,
      mapOf("id" to rows[0], "delete" to true),
      mapOf("id" to rows[2], "delete" to true),
    )

    updateInstructions(
      id,
      group,
      if (sendIndex) mapOf("id" to added, "index" to 2) else mapOf("id" to added),
    )

    val draft = getDraft(token, id)
    assertThat(draft.sortedIds("instructionGroups[0].instructions"))
      .containsExactly(rows[1], rows[3], added)
    assertThat(draft.getList<Int>("instructionGroups[0].instructions.index"))
      .containsExactlyInAnyOrder(0, 1, 2)
  }

  // Access

  @Test
  fun `drafts are only accessible by their owner`() {
    val id = createDraft(token)
    val other = login(accounts.create()).access

    givenToken(other).get("/v3/recipe-drafts/$id?language=en").then().statusCode(403)
    givenJson(other, mapOf("label" to "x")).put("/v3/recipe-drafts/$id").then().statusCode(403)
    givenToken(other).post("/v3/recipe-drafts/$id").then().statusCode(403)
    givenToken(other).delete("/v3/recipe-drafts/$id").then().statusCode(403)

    assertThat(getJson(other, "/v3/recipe-drafts").getList<Any>("data")).isEmpty()
    assertThat(getJson(token, "/v3/recipe-drafts").getList<String>("data.id")).containsExactly(id)
  }

  @Test
  fun `deleted drafts are gone`() {
    val id = createDraft(token)
    updateDraft(token, id, "categories" to listOf(CATEGORY_CAKES))

    givenToken(token).delete("/v3/recipe-drafts/$id").then().statusCode(204)

    givenToken(token).get("/v3/recipe-drafts/$id?language=en").then().statusCode(404)
  }

  // Publishing

  @Test
  fun `publishing turns the draft into a recipe`() {
    val draftId = createDraft(token)
    fillDraft(
      token,
      draftId,
      label = "Cake",
      diet = "Vegetarian",
      course = "Dessert",
      categories = listOf(CATEGORY_CAKES),
      tags = listOf("Birthday"),
      ingredients = INGREDIENTS,
      instructions = listOf("Mix", "Bake"),
    )
    updateDraft(token, draftId, "description" to "Sweet", "restTime" to "PT30M")

    val recipe = getRecipe(token, publishDraft(token, draftId))

    assertThat(recipe.getString("label")).isEqualTo("Cake")
    assertThat(recipe.getString("description")).isEqualTo("Sweet")
    assertThat(recipe.getString("diet")).isEqualTo("Vegetarian")
    assertThat(recipe.getString("course")).isEqualTo("Dessert")
    assertThat(recipe.duration("restTime")).isEqualTo(Duration.ofMinutes(30))
    assertThat(recipe.getDouble("serving.amount")).isEqualTo(2.0)
    assertThat(recipe.getList<String>("categories.label")).containsExactly("Cakes")
    assertThat(recipe.getList<String>("tags.label")).containsExactly("birthday")
    assertThat(recipe.sortedLabels("instructionGroups[0].instructions"))
      .containsExactly("Mix", "Bake")
    assertThat(recipe.sortedLabels("ingredientGroups[0].ingredients"))
      .containsExactly("Flour", "Salt")

    val flour = recipe.row("ingredientGroups[0].ingredients", "Flour")
    assertThat((flour["amount"] as Number).toDouble()).isEqualTo(500.0)
    assertThat((flour["unit"] as Map<*, *>)["id"]).isEqualTo(UNIT_GRAM_EN)
    assertThat(((flour["nutrition"] as Map<*, *>)["energyKcal"] as Number).toDouble())
      .isEqualTo(340.0)

    givenToken(token).get("/v3/recipe-drafts/$draftId?language=en").then().statusCode(404)
  }

  @Test
  fun `incomplete drafts can't be published`() {
    val id = createDraft(token)

    val message =
      givenToken(token)
        .post("/v3/recipe-drafts/$id")
        .then()
        .statusCode(400)
        .extract()
        .jsonPath()
        .getString("message")
    assertThat(message)
      .contains("label", "course", "diet", "serving", "ingredientGroups", "instructionGroups")
      .contains("prepTime", "cookTime", "restTime")

    fillDraft(token, id)
    publishDraft(token, id)
  }

  @ParameterizedTest
  @ValueSource(strings = ["prepTime", "cookTime", "restTime"])
  fun `one duration is enough for publishing`(field: String) {
    val id = createDraft(token)
    fillDraft(token, id)
    updateDraft(token, id, "cookTime" to "PT0S")

    givenToken(token)
      .post("/v3/recipe-drafts/$id")
      .then()
      .statusCode(400)
      .body("code", equalTo("DRAFT_INCOMPLETE"))

    updateDraft(token, id, field to "PT5M")
    assertThat(getRecipe(token, publishDraft(token, id)).duration(field))
      .isEqualTo(Duration.ofMinutes(5))
  }

  @ParameterizedTest
  @ValueSource(strings = ["ingredient", "instruction"])
  fun `rows without a label can't be published`(type: String) {
    val id = createDraft(token)
    fillDraft(token, id)
    val groupId = getDraft(token, id).getString("${type}Groups[0].id")
    updateDraft(
      token,
      id,
      "${type}Groups" to
        listOf(mapOf("id" to groupId, "${type}s" to listOf(mapOf("id" to newId())))),
    )

    givenToken(token).post("/v3/recipe-drafts/$id").then().statusCode(400)
  }

  @ParameterizedTest
  @ValueSource(strings = ["ingredientGroups", "instructionGroups"])
  fun `empty groups can be published and edited again`(field: String) {
    val id = createDraft(token)
    fillDraft(token, id)
    updateDraft(token, id, field to listOf(mapOf("id" to newId(), "label" to "Empty")))

    val recipeId = publishDraft(token, id)
    assertThat(getRecipe(token, recipeId).getList<String>("$field.label")).contains("Empty")

    assertThat(publishDraft(token, editRecipe(token, recipeId))).isEqualTo(recipeId)
    assertThat(getRecipe(token, recipeId).getList<String>("$field.label")).contains("Empty")
  }

  @Test
  fun `editing and publishing without changes keeps the recipe`() {
    val recipeId =
      createRecipe(
        token,
        label = "Cake",
        categories = listOf(CATEGORY_CAKES),
        tags = listOf("birthday"),
        ingredients = INGREDIENTS,
        instructions = listOf("Mix", "Bake"),
      )
    val before = getRecipe(token, recipeId)

    val draftId = editRecipe(token, recipeId)
    assertThat(getDraft(token, draftId).getString("originId")).isEqualTo(recipeId)
    assertThat(publishDraft(token, draftId)).isEqualTo(recipeId)

    val after = getRecipe(token, recipeId)
    for (field in listOf("label", "diet", "course", "categories.id", "tags.id", "createdOn")) {
      assertThat(after.get<Any>(field)).describedAs(field).isEqualTo(before.get<Any>(field))
    }
    assertThat(after.sortedLabels("instructionGroups[0].instructions"))
      .containsExactly("Mix", "Bake")
    for (label in listOf("Flour", "Salt")) {
      val path = "ingredientGroups[0].ingredients"
      assertThat(after.row(path, label).withoutIds())
        .isEqualTo(before.row(path, label).withoutIds())
    }
  }

  @Test
  fun `publishing an edited recipe replaces its content`() {
    val recipeId =
      createRecipe(
        token,
        categories = listOf(CATEGORY_CAKES),
        tags = listOf("old", "kept"),
        instructions = listOf("Mix", "Bake"),
      )
    val draftId = editRecipe(token, recipeId)
    val group = getDraft(token, draftId).getMap<String, Any>("instructionGroups[0]")
    val bake = getDraft(token, draftId).row("instructionGroups[0].instructions", "Bake")

    updateDraft(
      token,
      draftId,
      "label" to "New label",
      "categories" to listOf(CATEGORY_COOKIES),
      "tags" to listOf("kept", "new"),
    )
    updateInstructions(
      draftId,
      mapOf("id" to group["id"]!!),
      mapOf("id" to bake["id"]!!, "delete" to true),
    )
    // The recipe itself does not change until the draft is published
    assertThat(getRecipe(token, recipeId).getString("label")).isEqualTo("Recipe")
    publishDraft(token, draftId)

    val recipe = getRecipe(token, recipeId)
    assertThat(recipe.getString("label")).isEqualTo("New label")
    assertThat(recipe.getList<String>("categories.id")).containsExactly(CATEGORY_COOKIES)
    assertThat(recipe.getList<String>("tags.label")).containsExactlyInAnyOrder("kept", "new")
    assertThat(recipe.sortedLabels("instructionGroups[0].instructions")).containsExactly("Mix")
  }

  @Test
  fun `editing a recipe twice continues the same draft`() {
    val recipeId = createRecipe(token)
    val draftId = editRecipe(token, recipeId)
    updateDraft(token, draftId, "label" to "Unfinished")

    assertThat(editRecipe(token, recipeId)).isEqualTo(draftId)
    assertThat(getDraft(token, draftId).getString("label")).isEqualTo("Unfinished")
  }

  @Test
  fun `everybody edits a recipe in their own draft`() {
    val recipeId = createRecipe(token, label = "Original", categories = listOf(CATEGORY_CAKES))
    val adminToken = adminToken()
    val adminDraftId = editRecipe(adminToken, recipeId)
    updateDraft(adminToken, adminDraftId, "label" to "Changed by the admin")

    val draftId = editRecipe(token, recipeId)

    assertThat(draftId).isNotEqualTo(adminDraftId)
    val draft = getDraft(token, draftId)
    assertThat(draft.getString("label")).isEqualTo("Original")
    assertThat(draft.getList<String>("categories.id")).containsExactly(CATEGORY_CAKES)
    updateDraft(token, draftId, "label" to "Changed by the owner")
    assertThat(publishDraft(token, draftId)).isEqualTo(recipeId)
    assertThat(getRecipe(token, recipeId).getString("label")).isEqualTo("Changed by the owner")
    assertThat(editRecipe(adminToken, recipeId)).isEqualTo(adminDraftId)
  }

  @Test
  fun `previous owners can't publish their draft of a transferred recipe`() {
    val recipeId = createRecipe(token, label = "Original")
    val draftId = editRecipe(token, recipeId)
    updateDraft(token, draftId, "label" to "Changed")
    val newOwner = accounts.create()
    givenJson(adminToken(), mapOf("newOwner" to newOwner.id))
      .put("/v3/recipes/$recipeId/transfer")
      .then()
      .statusCode(204)

    givenToken(token).post("/v3/recipe-drafts/$draftId").then().statusCode(403)

    assertThat(getRecipe(token, recipeId).getString("label")).isEqualTo("Original")
    val newOwnerToken = login(newOwner).access
    assertThat(getDraft(newOwnerToken, editRecipe(newOwnerToken, recipeId)).getString("label"))
      .isEqualTo("Original")
  }

  @Test
  fun `recipes belong to the owner of the draft`() {
    val owner = accounts.create()
    val draftId = createDraft(login(owner).access)
    fillDraft(login(owner).access, draftId)

    val recipeId = publishDraft(adminToken(), draftId)

    assertThat(getRecipe(token, recipeId).getString("ownedBy.id")).isEqualTo(owner.id)
  }

  private fun adminToken() = login(ADMIN_USERNAME, ADMIN_PASSWORD).access

  private fun updateInstructions(
    draftId: String,
    group: Map<String, Any>,
    vararg instructions: Map<String, Any>,
  ) =
    updateDraft(
      token,
      draftId,
      "instructionGroups" to listOf(group + ("instructions" to instructions.toList())),
    )

  private fun JsonPath.sorted(path: String): List<Map<String, Any?>> =
    getList<Map<String, Any?>>(path).sortedBy { it["index"] as Int }

  private fun JsonPath.sortedIds(path: String) = sorted(path).map { it["id"] }

  private fun JsonPath.sortedLabels(path: String) = sorted(path).map { it["label"] }

  private fun JsonPath.row(
    path: String,
    label: String,
  ) = sorted(path).single { it["label"] == label }

  /** Durations are either sent as text or as a number of seconds */
  private fun JsonPath.duration(path: String): Duration =
    when (val value = get<Any>(path)) {
      is Number -> Duration.ofSeconds(value.toLong())
      else -> Duration.parse(value.toString())
    }

  private fun Map<*, *>.withoutIds(): Map<*, *> = filterKeys {
    it != "id"
  }
    .mapValues { (_, value) -> (value as? Map<*, *>)?.withoutIds() ?: value }

  companion object {
    private val INGREDIENTS =
      listOf(
        TestIngredient("Flour", 500.0, UNIT_GRAM_EN, mapOf("energyKcal" to 340.0, "fat" to 1.5)),
        TestIngredient("Salt"),
      )
  }

  @Test
  fun `unknown categories and units are rejected`() {
    val id = createDraft(token)
    val ingredient = mapOf("id" to newId(), "label" to "Salt", "unit" to "unknown")

    for (form in
      listOf(
        mapOf("categories" to listOf(CATEGORY_CAKES, "unknown")),
        mapOf(
          "ingredientGroups" to listOf(mapOf("id" to newId(), "ingredients" to listOf(ingredient))),
        ),
      )) {
      givenJson(token, form)
        .put("/v3/recipe-drafts/$id")
        .then()
        .statusCode(400)
        .body("message", containsString("unknown"))
    }

    assertThat(getDraft(token, id).getList<Any>("categories")).isEmpty()
    assertThat(getDraft(token, id).getList<Any>("ingredientGroups")).isEmpty()
  }

  @Test
  fun `negative values are rejected`() {
    val id = createDraft(token)
    val ingredient = mapOf("id" to newId(), "label" to "Salt", "amount" to -1)

    for (form in
      listOf(
        mapOf("prepTime" to "-PT5M"),
        mapOf("cookTime" to "-PT5M"),
        mapOf("restTime" to "-PT5M"),
        mapOf("serving" to mapOf("amount" to -3)),
        mapOf(
          "ingredientGroups" to listOf(mapOf("id" to newId(), "ingredients" to listOf(ingredient))),
        ),
      )) {
      givenJson(token, form).put("/v3/recipe-drafts/$id").then().statusCode(400)
    }
    updateDraft(token, id, "prepTime" to "PT0S", "serving" to mapOf("amount" to 0))
  }

  @Test
  fun `changes of somebody else are not overwritten by accident`() {
    val recipeId = createRecipe(token, label = "Original")
    val draftId = editRecipe(token, recipeId)
    updateDraft(token, draftId, "label" to "Changed by the owner")
    val adminToken = adminToken()
    val adminDraftId = editRecipe(adminToken, recipeId)
    updateDraft(adminToken, adminDraftId, "description" to "Changed by the admin")
    publishDraft(adminToken, adminDraftId)

    givenToken(token).post("/v3/recipe-drafts/$draftId").then().statusCode(409)

    assertThat(getRecipe(token, recipeId).getString("label")).isEqualTo("Original")
    assertThat(getDraft(token, draftId).getString("label")).isEqualTo("Changed by the owner")

    givenToken(token).post("/v3/recipe-drafts/$draftId?force=true").then().statusCode(200)

    val recipe = getRecipe(token, recipeId)
    assertThat(recipe.getString("label")).isEqualTo("Changed by the owner")
    assertThat(recipe.getString("description")).isNull()
  }

  @Test
  fun `changing only the ingredients is a change, too`() {
    val recipeId = createRecipe(token)
    val draftId = editRecipe(token, recipeId)
    val adminToken = adminToken()
    val adminDraftId = editRecipe(adminToken, recipeId)
    val group = mapOf("id" to newId(), "ingredients" to listOf(ingredient("Pepper")))
    updateDraft(adminToken, adminDraftId, "ingredientGroups" to listOf(group))
    publishDraft(adminToken, adminDraftId)

    givenToken(token).post("/v3/recipe-drafts/$draftId").then().statusCode(409)
  }

  @Test
  fun `a transfer does not count as a change of the recipe`() {
    val recipeId = createRecipe(token)
    val adminToken = adminToken()
    val adminDraftId = editRecipe(adminToken, recipeId)
    givenJson(adminToken, mapOf("newOwner" to accounts.create().id))
      .put("/v3/recipes/$recipeId/transfer")
      .then()
      .statusCode(204)

    assertThat(publishDraft(adminToken, adminDraftId)).isEqualTo(recipeId)
  }

  @Test
  fun `drafts of older versions can be published`() {
    val recipeId = createRecipe(token)
    val draftId = editRecipe(token, recipeId)
    val adminToken = adminToken()
    publishDraft(adminToken, editRecipe(adminToken, recipeId))
    QuarkusTransaction.requiringNew().run {
      draftRepository.findById(draftId)!!.originRevision = null
    }

    assertThat(publishDraft(token, draftId)).isEqualTo(recipeId)
  }

  @Test
  fun `publishing twice at the same time creates one recipe`() {
    val label = uniqueLabel("Twice")
    val draftId = createDraft(token)
    fillDraft(token, draftId, label = label)

    val statuses =
      Executors.newFixedThreadPool(4).use { executor ->
        List(4) {
            executor.submit(
              Callable { givenToken(token).post("/v3/recipe-drafts/$draftId").statusCode },
            )
          }
          .map { it.get() }
      }

    assertThat(statuses).containsExactlyInAnyOrder(200, 404, 404, 404)
    assertThat(getJson(token, "/v3/recipes/search?query=$label").getList<Any>("data")).hasSize(1)
  }

  @Test
  fun `of two different drafts published at the same time only one wins`() {
    val recipeId = createRecipe(token)
    val adminToken = adminToken()
    val drafts =
      listOf(token to editRecipe(token, recipeId), adminToken to editRecipe(adminToken, recipeId))

    val statuses =
      Executors.newFixedThreadPool(2).use { executor ->
        drafts
          .map { (token, draftId) ->
            executor.submit(
              Callable { givenToken(token).post("/v3/recipe-drafts/$draftId").statusCode },
            )
          }
          .map { it.get() }
      }

    assertThat(statuses).containsExactlyInAnyOrder(200, 409)
  }

  private fun ingredient(label: String) = mapOf("id" to newId(), "label" to label)
}
