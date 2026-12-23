/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport

import com.sun.net.httpserver.HttpServer
import de.flavormate.extensions.openFoodFacts.dao.models.OFFProductEntity
import de.flavormate.extensions.openFoodFacts.enums.OFFProductState
import de.flavormate.extensions.openFoodFacts.repositories.OFFProductRepository
import de.flavormate.features.account.repositories.AccountRepository
import de.flavormate.features.role.enums.RoleTypes
import de.flavormate.features.unit.repositories.UnitLocalizedRepository
import de.flavormate.testing.SeededIds.CATEGORY_CAKES
import de.flavormate.testing.SeededIds.UNIT_GRAM_EN
import de.flavormate.testing.SeededIds.UNIT_KILOGRAM_EN
import de.flavormate.testing.TestAccounts
import de.flavormate.testing.TestIngredient
import de.flavormate.testing.createDraft
import de.flavormate.testing.createRecipe
import de.flavormate.testing.createRecipeWithImage
import de.flavormate.testing.fillDraft
import de.flavormate.testing.getDraft
import de.flavormate.testing.getJson
import de.flavormate.testing.givenToken
import de.flavormate.testing.login
import de.flavormate.testing.publishDraft
import de.flavormate.testing.updateDraft
import de.flavormate.testing.uploadDraftImage
import io.quarkus.narayana.jta.QuarkusTransaction
import io.quarkus.test.junit.QuarkusTest
import io.restassured.path.json.JsonPath
import io.restassured.response.Response
import jakarta.inject.Inject
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URI
import java.nio.charset.Charset
import java.util.concurrent.ThreadLocalRandom
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.random.Random
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource

@QuarkusTest
class ImportExportTest {
  @Inject lateinit var accounts: TestAccounts

  @Inject lateinit var accountRepository: AccountRepository

  @Inject lateinit var productRepository: OFFProductRepository

  @Inject lateinit var unitRepository: UnitLocalizedRepository

  private lateinit var token: String

  @BeforeEach
  fun createAccount() {
    token = login(accounts.create()).access
  }

  @Test
  fun `lists the plugins in the requested language`() {
    for (type in listOf("import", "export")) {
      val plugins = getJson(token, "/v3/import-export/$type/?language=de")

      assertThat(plugins.getList<String>("id"))
        .containsExactlyInAnyOrder("flavormate", "ldJson", "nextcloud_cookbook")
      assertThat(plugins.getList<String>("name")).contains("Nextcloud Kochbuch")
    }
  }

  @Test
  fun `requires the import and export roles`() {
    val account = accounts.create()
    QuarkusTransaction.requiringNew().run {
      accountRepository.findById(account.id)!!.roles.removeIf {
        it.role in setOf(RoleTypes.Import, RoleTypes.Export)
      }
    }
    val userToken = login(account).access

    givenToken(userToken).get("/v3/import-export/import/?language=en").then().statusCode(403)
    givenToken(userToken).get("/v3/import-export/export/?language=en").then().statusCode(403)
    export(userToken, "ldJson", "some-id").then().statusCode(403)
  }

  // Export and import

  @Test
  fun `flavormate exports can be imported without losses`() {
    val draftId = createDraft(token)
    fillDraft(
      token,
      draftId,
      label = "Cake",
      diet = "Vegetarian",
      course = "Dessert",
      categories = listOf(CATEGORY_CAKES),
      tags = listOf("birthday"),
      ingredients = listOf(TestIngredient("Flour", 500.0, UNIT_GRAM_EN), TestIngredient("Salt")),
      instructions = ENGLISH_INSTRUCTIONS,
    )
    updateDraft(token, draftId, "description" to "Sweet", "restTime" to "PT30M")
    val recipeId = publishDraft(token, draftId)

    val draft = importFile("flavormate", exportFile("flavormate", recipeId)).single()

    for ((field, value) in
      mapOf(
        "label" to "Cake",
        "description" to "Sweet",
        "diet" to "Vegetarian",
        "course" to "Dessert",
        "serving.label" to "portions",
        "ingredientGroups[0].ingredients.find { it.label == 'Flour' }.unit.id" to UNIT_GRAM_EN,
      )) {
      assertThat(draft.getString(field)).describedAs(field).isEqualTo(value)
    }
    assertThat(
        draft.getDouble("ingredientGroups[0].ingredients.find { it.label == 'Flour' }.amount"),
      )
      .isEqualTo(500.0)
    assertThat(draft.getList<String>("tags")).containsExactly("birthday")
    assertThat(draft.getList<String>("categories.id")).containsExactly(CATEGORY_CAKES)
    assertThat(draft.sortedLabels("instructionGroups[0].instructions"))
      .isEqualTo(ENGLISH_INSTRUCTIONS)
    // The import creates a new draft, which does not belong to the exported recipe
    assertThat(draft.getString("originId")).isNull()
  }

  @Test
  fun `flavormate exports keep ingredients as they are`() {
    val ingredients =
      listOf(
        TestIngredient("7 Up"),
        TestIngredient("large pot of water", 1.0),
        TestIngredient("½ lemon"),
        TestIngredient("flour", 0.333333, UNIT_KILOGRAM_EN),
      )
    val recipeId =
      createRecipe(token, ingredients = ingredients, instructions = GERMAN_INSTRUCTIONS)

    val draft = importFile("flavormate", exportFile("flavormate", recipeId)).single()

    val imported =
      draft.getList<Map<String, Any?>>("ingredientGroups[0].ingredients").map {
        TestIngredient(
          it["label"] as String,
          // RestAssured reads numbers as Float
          it["amount"]?.toString()?.toDouble(),
          (it["unit"] as Map<*, *>?)?.get("id") as String?,
        )
      }
    assertThat(imported).isEqualTo(ingredients)
  }

  /** Files without a version are from version 6 or older */
  @ParameterizedTest
  @CsvSource("'', 500 gram flour, 500.0, gram, flour", "'\"version\": 2,', 7 Up, , , 7 Up")
  fun `the format version decides how ingredients are read`(
    version: String,
    ingredient: String,
    amount: Double?,
    unit: String?,
    label: String,
  ) {
    val draft =
      importFile("flavormate", flavorMateFile(version, """"label": "$ingredient"""")).single()

    val result = draft.getMap<String, Any?>("ingredientGroups[0].ingredients[0]")
    assertThat((result["amount"] as Number?)?.toDouble()).isEqualTo(amount)
    assertThat((result["unit"] as Map<*, *>?)?.get("labelSg")).isEqualTo(unit)
    assertThat(result["label"]).isEqualTo(label)
  }

  @Test
  fun `unknown units are kept in the name`() {
    val file =
      flavorMateFile(""""version": 2,""", """"amount": 2, "unit": "buckets", "label": "water"""")

    val draft = importFile("flavormate", file).single()

    val result = draft.getMap<String, Any?>("ingredientGroups[0].ingredients[0]")
    assertThat((result["amount"] as Number).toDouble()).isEqualTo(2.0)
    assertThat(result["unit"]).isNull()
    assertThat(result["label"]).isEqualTo("buckets water")
  }

  @Test
  fun `files of newer servers and negative amounts are rejected`() {
    for (file in
      listOf(
        flavorMateFile(""""version": 3,""", """"label": "water""""),
        flavorMateFile(""""version": 2,""", """"amount": -1, "label": "water""""),
      )) {
      givenToken(token)
        .multiPart("file", file)
        .post("/v3/import-export/import/flavormate")
        .then()
        .statusCode(400)
    }
  }

  @Test
  fun `every unit is found by its name`() {
    val units = unitRepository.listAll()

    assertThat(units).isNotEmpty()
    for (unit in units) {
      // There are two units called "small bottle", which look the same in English
      val sameName = units.filter { it.labelSg == unit.labelSg && it.language == unit.language }

      assertThat(unitRepository.findByLabel(unit.labelSg, unit.language)?.id)
        .describedAs("${unit.language} ${unit.labelSg}")
        .isIn(sameName.map { it.id })
    }
  }

  /** @param version The field including the comma, or nothing */
  private fun flavorMateFile(
    version: String,
    ingredient: String,
  ): File =
    createTempFile(".zip").apply {
      ZipOutputStream(outputStream()).use { zip ->
        zip.putNextEntry(ZipEntry("Soup/recipe.json"))
        zip.write(
          """
          {
            $version "language": "en", "label": "Soup", "course": "MainDish", "diet": "Vegan",
            "prepTime": "PT0S", "cookTime": "PT0S", "restTime": "PT0S",
            "serving": { "amount": 1, "label": "portion" },
            "ingredientGroups": [{ "index": 0, "ingredients": [{ "index": 0, $ingredient }] }],
            "instructionGroups": [], "categories": [], "tags": []
          }
          """
            .toByteArray(),
        )
      }
    }

  @ParameterizedTest
  @ValueSource(strings = ["flavormate", "ldJson", "nextcloud_cookbook"])
  fun `browsers and the app get the name of an export`(plugin: String) {
    val response = export(token, plugin, createRecipe(token)).then().statusCode(200).extract()

    val name = response.header("filename")
    assertThat(name).matches("Export \\d{4}-\\d{2}-\\d{2}_\\d{2}-\\d{2}-\\d{2}\\.zip")
    assertThat(response.header("Content-Disposition")).isEqualTo("attachment; filename=\"$name\"")
  }

  @ParameterizedTest
  @ValueSource(strings = ["flavormate", "nextcloud_cookbook"])
  fun `images are exported and imported`(plugin: String) {
    val draft = importFile(plugin, exportFile(plugin, createRecipeWithImage(token))).single()

    val file = draft.getString("files[0].path")
    givenToken(token).get("$file?resolution=Original").then().statusCode(200)
  }

  @Test
  fun `flavormate exports keep the cover and the order of images`() {
    val draftId = createDraft(token)
    fillDraft(token, draftId)
    // Different sizes, to recognize the images
    val sizes = (1..11).associateBy { uploadDraftImage(token, draftId, width = 60 + it) }
    val order = sizes.keys.shuffled(Random(1))
    updateDraft(token, draftId, "files" to order, "cover" to order[4])

    val file = exportFile("flavormate", publishDraft(token, draftId))
    val draft = importFile("flavormate", file).single()

    val widths = draft.getList<String>("files.path").map(::widthOf)
    assertThat(widths).isEqualTo(order.map { 60 + sizes.getValue(it) })
    assertThat(draft.getString("cover.id")).isEqualTo(draft.getString("files[4].id"))
  }

  @Test
  fun `nextcloud exports contain the cover`() {
    val draftId = createDraft(token)
    fillDraft(token, draftId)
    val images = List(3) { uploadDraftImage(token, draftId, width = 60 + it) }
    updateDraft(token, draftId, "cover" to images[1])

    val file = exportFile("nextcloud_cookbook", publishDraft(token, draftId))
    val draft = importFile("nextcloud_cookbook", file).single()

    assertThat(widthOf(draft.getString("files[0].path"))).isEqualTo(61)
  }

  private fun widthOf(path: String): Int {
    val image = File.createTempFile("image", ".webp").apply { deleteOnExit() }
    image.writeBytes(
      givenToken(token)
        .get("$path?resolution=Original")
        .then()
        .statusCode(200)
        .extract()
        .asByteArray(),
    )
    val process = ProcessBuilder("magick", "identify", "-format", "%w", image.path).start()
    return process.inputStream.bufferedReader().readText().toInt()
  }

  @ParameterizedTest
  @ValueSource(strings = ["flavormate", "nextcloud_cookbook"])
  fun `recipes with a broken image are imported without it`(plugin: String) {
    val export = exportFile(plugin, createRecipeWithImage(token, label = "Soup"))

    val draft = importFile(plugin, breakImages(export)).single()

    assertThat(draft.getString("label")).isEqualTo("Soup")
    assertThat(draft.getList<Any>("files")).isEmpty()
  }

  @ParameterizedTest
  @ValueSource(strings = ["flavormate", "nextcloud_cookbook"])
  fun `the order of ingredients is kept`(plugin: String) {
    val labels = List(12) { "Ingredient $it" }
    val recipeId = createRecipe(token, ingredients = labels.map { TestIngredient(it) })

    val draft = importFile(plugin, exportFile(plugin, recipeId)).single()

    assertThat(draft.sortedLabels("ingredientGroups[0].ingredients")).isEqualTo(labels)
  }

  @ParameterizedTest
  @ValueSource(strings = ["flavormate", "ldJson", "nextcloud_cookbook"])
  fun `recipes with a slash in their label are exported`(plugin: String) {
    val recipeId = createRecipe(token, label = "Sweet/sour soup")

    assertThat(unzip(exportFile(plugin, recipeId)).values).anyMatch { "Sweet/sour soup" in it }
  }

  @ParameterizedTest
  @ValueSource(strings = ["flavormate", "nextcloud_cookbook"])
  fun `labels don't influence the location of exported files`(plugin: String) {
    val labels = listOf("Sweet/sour soup", "../../outside", "a:b?", "x".repeat(300), "Bread")
    val recipeIds = labels.map { createRecipe(token, label = it) }

    val file = exportFile(plugin, *recipeIds.toTypedArray())

    assertThat(unzip(file).keys).allMatch {
      ".." !in it.split("/") && it.count { c -> c == '/' } == 1
    }
    assertThat(importFile(plugin, file).map { it.getString("label") })
      .containsExactlyInAnyOrderElementsOf(labels)
  }

  @Test
  fun `every imported file is only imported once`() {
    val files =
      listOf("First", "Second").map { exportFile("flavormate", createRecipe(token, label = it)) }

    val drafts = importFile("flavormate", *files.toTypedArray())

    assertThat(drafts.map { it.getString("label") }).containsExactlyInAnyOrder("First", "Second")
  }

  @Test
  fun `ld+json exports contain one file for each recipe`() {
    val recipes =
      listOf(createRecipe(token, label = "First"), createRecipe(token, label = "Second"))

    val files = unzip(exportFile("ldJson", *recipes.toTypedArray()))

    assertThat(files.values.map { JsonPath(it).getString("name") })
      .containsExactlyInAnyOrder("First", "Second")
    assertThat(files.values.map { JsonPath(it).getString("'@type'") }).containsOnly("Recipe")
    assertThat(files.values.map { JsonPath(it).getString("recipeYield") })
      .containsOnly("2 portions")
  }

  @Test
  fun `nutrition is added up for the whole recipe`() {
    val flour = createProduct(energyKcal = 340.0, fat = 1.0, salt = 0.0)
    val sugar = createProduct(energyKcal = 400.0)
    val egg = createProduct(energyKcal = 150.0)
    val recipeId =
      createRecipe(
        token,
        ingredients =
          listOf(
            TestIngredient("Flour", 500.0, UNIT_GRAM_EN, mapOf("openFoodFactsId" to flour)),
            TestIngredient("Sugar", 2.0, UNIT_KILOGRAM_EN, mapOf("openFoodFactsId" to sugar)),
            // The weight of an egg is not known
            TestIngredient("Egg", 3.0, nutrition = mapOf("openFoodFactsId" to egg)),
            // Values entered by hand belong to the whole amount
            TestIngredient("Butter", 100.0, UNIT_GRAM_EN, mapOf("energyKcal" to 750)),
            TestIngredient("Salt"),
          ),
      )

    for (plugin in listOf("ldJson", "nextcloud_cookbook")) {
      val json = unzip(exportFile(plugin, recipeId)).values.single()

      val nutrition = JsonPath(json).getMap<String, Any?>("nutrition") - "@context" - "@type"
      assertThat(nutrition).isEqualTo(mapOf("calories" to "10450", "fatContent" to "5"))
    }
  }

  @Test
  fun `flavormate exports contain the values of products`() {
    val product = createProduct(energyKcal = 340.0, salt = 0.0)
    val recipeId =
      createRecipe(
        token,
        ingredients =
          listOf(TestIngredient("Flour", 500.0, UNIT_GRAM_EN, mapOf("openFoodFactsId" to product))),
      )

    val json = unzip(exportFile("flavormate", recipeId)).values.single()

    // Per 100 gram, like in the API
    val nutrition =
      JsonPath(json).getMap<String, Any?>("ingredientGroups[0].ingredients[0].nutrition")
    assertThat(nutrition["openFoodFactsId"]).isEqualTo(product)
    assertThat((nutrition["energyKcal"] as Number).toDouble()).isEqualTo(340.0)
    assertThat((nutrition["salt"] as Number).toDouble()).isZero()
    assertThat(nutrition["fat"]).isNull()
  }

  @Test
  fun `exports need existing recipes`() {
    export(token, "ldJson", "unknown").then().statusCode(404)
    givenToken(token).post("/v3/import-export/import/ldJson").then().statusCode(400)
  }

  @Test
  fun `unknown plugins do not exist`() {
    export(token, "unknown", createRecipe(token)).then().statusCode(404)
    givenToken(token)
      .multiPart("url", "https://example.com")
      .post("/v3/import-export/import/unknown")
      .then()
      .statusCode(404)
  }

  // Import

  @ParameterizedTest
  @CsvSource(
    "en, 200 g flour, 200.0, gram, flour",
    "en, 2 cups sugar, 2.0, cup, sugar",
    "en, 1.5 kg potatoes, 1.5, kilogram, potatoes",
    "en, ½ teaspoon salt, 0.5, teaspoon, salt",
    "en, 1 ½ teaspoon salt, 1.5, teaspoon, salt",
    "en, 2 eggs, 2.0, , eggs",
    "en, 2 fresh eggs, 2.0, , fresh eggs",
    "en_US, 2 cups sugar, 2.0, cup, sugar",
    "de-DE, 2 EL Zucker, 2.0, Esslöffel, Zucker",
    "en, salt, , , salt",
    "de, 2 EL Öl, 2.0, Esslöffel, Öl",
    "'de', '1,5 kg Kartoffeln', 1.5, Kilogramm, Kartoffeln",
    "de, 1 Päckchen Vanillezucker, 1.0, Päckchen, Vanillezucker",
    "'en', '1,000 g flour', 1000.0, gram, flour",
  )
  fun `ingredients are split into amount, unit and label`(
    language: String,
    ingredient: String,
    amount: Double?,
    unit: String?,
    label: String,
  ) {
    val draft = importLDJson(""""inLanguage": "$language", "recipeIngredient": ["$ingredient"]""")

    val result = draft.getMap<String, Any?>("ingredientGroups[0].ingredients[0]")
    assertThat((result["amount"] as Number?)?.toDouble()).isEqualTo(amount)
    assertThat((result["unit"] as Map<*, *>?)?.get("labelSg")).isEqualTo(unit)
    assertThat(result["label"]).isEqualTo(label)
  }

  @Test
  fun `ld+json files are imported`() {
    val draft =
      importLDJson(
        """
        "name": "Vegan cake",
        "inLanguage": "en",
        "prepTime": "PT10M",
        "recipeYield": "4 servings",
        "recipeCategory": ["cakes", "unknown"],
        "keywords": "Quick & Easy",
        "suitableForDiet": "https://schema.org/VeganDiet",
        "recipeInstructions": ["Mix", "Bake"]
        """,
      )

    assertThat(draft.getString("label")).isEqualTo("Vegan cake")
    assertThat(draft.getString("diet")).isEqualTo("Vegan")
    assertThat(draft.getDouble("serving.amount")).isEqualTo(4.0)
    assertThat(draft.getString("serving.label")).isEqualTo("servings")
    assertThat(draft.getList<String>("categories.id")).containsExactly(CATEGORY_CAKES)
    assertThat(draft.getList<String>("tags")).containsExactly("quick-easy")
    assertThat(draft.sortedLabels("instructionGroups[0].instructions"))
      .containsExactly("Mix", "Bake")
  }

  @ParameterizedTest
  @CsvSource(
    "en, 4, 4.0, ''",
    "en, 4 servings, 4.0, servings",
    "en, Serves 4, 4.0, ''",
    "en, Makes 12 cookies, 12.0, cookies",
    "en, 4-6 servings, 4.0, servings",
    "en, 4 to 6 servings, 4.0, servings",
    "en, 1 ½ loaves, 1.5, loaves",
    "'en', '1,000 ml', 1000.0, ml",
    "'de', '1,5 Liter', 1.5, Liter",
    "de, Für 4 Personen, 4.0, Personen",
    "de, 4 bis 6 Portionen, 4.0, Portionen",
    "en, several, , ",
    "en, 0 servings, , ",
    "en, 17179869184 ½ grains, 17179869184, grains",
  )
  fun `yields are split into amount and label`(
    language: String,
    recipeYield: String,
    amount: Double?,
    label: String?,
  ) {
    val draft = importLDJson(""""inLanguage": "$language", "recipeYield": "$recipeYield"""")

    val serving = draft.getMap<String, Any?>("serving")
    assertThat((serving["amount"] as Number?)?.toDouble()).isEqualTo(amount)
    assertThat(serving["label"]).isEqualTo(label)
  }

  @Test
  fun `images with an unusual address do not stop the import`() {
    val draft =
      importLDJson(
        """
        "name": "Soup",
        "image": ["https://localhost:1/my image.jpg", "https://a b/c.jpg", "/soup.jpg", ":"]
        """,
      )

    assertThat(draft.getString("label")).isEqualTo("Soup")
    assertThat(draft.getList<Any>("files")).isEmpty()
  }

  @Test
  fun `ld+json files can have several types`() {
    // The last value of a field wins
    val draft = importLDJson(""""@type": ["Recipe", "NewsArticle"], "name": "Soup"""")

    assertThat(draft.getString("label")).isEqualTo("Soup")
  }

  @Test
  fun `invalid urls are not imported`() {
    assertThat(importLDJson(""""url": "javascript:alert(1)"""").getString("url")).isNull()
    assertThat(importLDJson(""""url": "https://example.org/soup"""").getString("url"))
      .isEqualTo("https://example.org/soup")
  }

  @ParameterizedTest
  @ValueSource(
    strings =
      [
        """{"@graph": [{"@type": "Person", "name": "Jane"}, {"@type": "Recipe", "name": "Soup"}]}""",
        """{"@type": ["Recipe"], "name": "Soup"}""",
        """{"@type": ["NewsArticle", "recipe"], "name": "Soup"}""",
        """[{"@type": ["Person", "Organization"], "name": "Jane"}, {"@type": "Recipe", "name": "Soup"}]""",
        """{"@type": null, "mainEntity": {"@type": "Recipe", "name": "Soup"}}""",
      ],
  )
  fun `recipes are imported from websites`(json: String) {
    withWebsite("""{"@type": "WebSite", "name": "Blog"}""", json) { url ->
      val ids =
        importUrl("$url?utm_source=test")
          .then()
          .statusCode(200)
          .extract()
          .jsonPath()
          .getList<String>("")

      val draft = getDraft(token, ids.single())
      assertThat(draft.getString("label")).isEqualTo("Soup")
      assertThat(draft.getString("url")).isEqualTo(url)
    }
  }

  @Test
  fun `scripts with invalid json are skipped`() {
    withWebsite("""{"name": "Blog",, }""", "", """{"@type": "Recipe", "name": "Soup"}""") { url ->
      importUrl(url).then().statusCode(200)
    }
  }

  @Test
  fun `websites without a recipe are not found`() {
    withWebsite("""{"@type": ["WebSite"]}""", "invalid") { url ->
      importUrl(url).then().statusCode(404)
    }
  }

  /** Only `localhost` is allowed in tests, see IsolatedEnvironmentResource */
  @Test
  fun `addresses of the internal network answer like websites without a recipe`() {
    withWebsite("""{"@type": "Recipe", "name": "Soup"}""") { url ->
      importUrl(url).then().statusCode(200)

      val port = URI(url).port
      for (host in listOf("127.0.0.1", "[::1]", "2130706433", "0.0.0.0")) {
        importUrl("http://$host:$port/soup").then().statusCode(404)
      }
      // Nothing listens here
      importUrl("http://127.0.0.1:1/soup").then().statusCode(404)
      importUrl("http://localhost:1/soup").then().statusCode(404)
    }
  }

  @ParameterizedTest
  @ValueSource(strings = ["ISO-8859-1", "UTF-8"])
  fun `websites are read in their own encoding`(charset: String) {
    withWebsite(
      """{"@type": "Recipe", "name": "Käsespätzle"}""",
      charset = Charset.forName(charset),
    ) { url ->
      val id = importUrl(url).then().statusCode(200).extract().jsonPath().getString("[0]")

      assertThat(getDraft(token, id).getString("label")).isEqualTo("Käsespätzle")
    }
  }

  private fun createProduct(
    energyKcal: Double?,
    fat: Double? = null,
    salt: Double? = null,
  ): String {
    val id = ThreadLocalRandom.current().nextLong(1_000_000_000_000).toString()

    QuarkusTransaction.requiringNew().run {
      productRepository.persist(
        OFFProductEntity.new(id).apply {
          this.energyKcal = energyKcal
          this.fat = fat
          this.salt = salt
          this.state = OFFProductState.Available
        },
      )
    }

    return id
  }

  private fun importUrl(url: String): Response =
    givenToken(token).multiPart("url", url).post("/v3/import-export/import/ldJson")

  /** Serves a page with one ld+json script for each of the [scripts] */
  private fun withWebsite(
    vararg scripts: String,
    charset: Charset = Charsets.UTF_8,
    run: (url: String) -> Unit,
  ) {
    val head = scripts.joinToString("\n") { """<script type="application/ld+json">$it</script>""" }
    val html =
      "<html><head><meta charset=\"$charset\">$head</head><body>Soup</body></html>"
        .toByteArray(charset)
    val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
    server.createContext("/") { exchange ->
      exchange.responseHeaders.add("Content-Type", "text/html")
      exchange.sendResponseHeaders(200, html.size.toLong())
      exchange.responseBody.use { it.write(html) }
    }
    server.start()

    try {
      run("http://localhost:${server.address.port}/soup")
    } finally {
      server.stop(0)
    }
  }

  private fun export(
    token: String,
    plugin: String,
    vararg recipeIds: String,
  ): Response =
    givenToken(token)
      .apply { recipeIds.forEach { multiPart("recipe", it) } }
      .post("/v3/import-export/export/$plugin")

  private fun exportFile(
    plugin: String,
    vararg recipeIds: String,
  ): File {
    val content = export(token, plugin, *recipeIds).then().statusCode(200).extract().asByteArray()
    return createTempFile(".zip").apply { writeBytes(content) }
  }

  /** Returns the created drafts */
  private fun importFile(
    plugin: String,
    vararg files: File,
  ): List<JsonPath> =
    givenToken(token)
      .apply { files.forEach { multiPart("file", it) } }
      .post("/v3/import-export/import/$plugin")
      .then()
      .statusCode(200)
      .extract()
      .jsonPath()
      .getList<String>("")
      .map { getDraft(token, it) }

  private fun importLDJson(fields: String): JsonPath =
    importFile(
        "ldJson",
        createTempFile(".json").apply {
          writeText("""{"@context": "https://schema.org", "@type": "Recipe", $fields}""")
        },
      )
      .single()

  private fun createTempFile(suffix: String): File =
    File.createTempFile("import-export-test", suffix).apply { deleteOnExit() }

  /** Copies an export and replaces everything but the json files with text */
  private fun breakImages(export: File): File {
    val copy = createTempFile(".zip")
    var images = 0
    ZipFile(export).use { source ->
      ZipOutputStream(copy.outputStream()).use { target ->
        for (entry in source.entries()) {
          target.putNextEntry(ZipEntry(entry.name))
          if (entry.name.endsWith(".json")) {
            source.getInputStream(entry).use { it.copyTo(target) }
          } else if (!entry.isDirectory) {
            target.write("not an image".toByteArray())
            images++
          }
          target.closeEntry()
        }
      }
    }
    assertThat(images).isPositive()
    return copy
  }

  private fun unzip(file: File): Map<String, String> =
    ZipInputStream(file.inputStream()).use { zip ->
      generateSequence { zip.nextEntry }
        .filter { !it.isDirectory }
        .associate { it.name to zip.readBytes().decodeToString() }
    }

  private fun JsonPath.sortedLabels(path: String): List<Any?> =
    getList<Map<String, Any?>>(path).sortedBy { it["index"] as Int }.map { it["label"] }

  companion object {
    private val ENGLISH_INSTRUCTIONS =
      listOf(
        "Mix the flour with the other ingredients in a large bowl",
        "Bake the cake in the oven until it is golden brown",
      )

    private val GERMAN_INSTRUCTIONS =
      listOf("Das Mehl mit den anderen Zutaten in einer großen Schüssel gründlich verrühren")
  }
}
