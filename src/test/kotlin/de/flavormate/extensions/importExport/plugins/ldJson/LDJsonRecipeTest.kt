/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson

import de.flavormate.configuration.jackson.CustomObjectMapper
import de.flavormate.extensions.importExport.plugins.ldJson.mappers.LDJsonIngredientMapper
import de.flavormate.extensions.importExport.plugins.ldJson.mappers.LDJsonInstructionMapper
import de.flavormate.extensions.importExport.plugins.ldJson.models.LDJsonRecipe
import de.flavormate.extensions.importExport.plugins.ldJson.models.types.LDJsonRestrictedDiet
import java.time.Duration
import java.time.Instant
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource

/** Websites use the schema in many different ways, see https://schema.org/Recipe */
class LDJsonRecipeTest {
  @Test
  fun `reads simple values`() {
    val recipe =
      parse(
        """
        "name": "Cake",
        "description": "Sweet",
        "prepTime": "PT15M",
        "cookTime": "PT1H",
        "datePublished": "2024-05-01",
        "dateModified": "2024-05-02T10:00:00Z",
        "unknown": { "is": "ignored" }
        """,
      )

    assertThat(recipe.name).isEqualTo("Cake")
    assertThat(recipe.description).isEqualTo("Sweet")
    assertThat(recipe.prepTime).isEqualTo(Duration.ofMinutes(15))
    assertThat(recipe.cookTime).isEqualTo(Duration.ofHours(1))
    assertThat(recipe.datePublished).isEqualTo(Instant.parse("2024-05-01T00:00:00Z"))
    assertThat(recipe.dateModified).isEqualTo(Instant.parse("2024-05-02T10:00:00Z"))
  }

  @Test
  fun `missing and null values use the defaults`() {
    for (recipe in
      listOf(parse(""""name": "Cake""""), parse(""""keywords": null, "image": null"""))) {
      assertThat(recipe.keywords).isEmpty()
      assertThat(recipe.images).isEmpty()
      assertThat(recipe.recipeInstructions).isEmpty()
      assertThat(recipe.cookTime).isEqualTo(Duration.ZERO)
    }
  }

  @ParameterizedTest
  @ValueSource(
    strings =
      [
        """"@context": ["https://schema.org", {"@language": "en"}]""",
        """"@context": {"@vocab": "https://schema.org/"}""",
        """"description": {"unknown": "value"}""",
        """"url": {"@id": "https://example.org"}""",
        """"cookTime": {"@type": "Duration"}""",
        """"author": {"@type": ["Person", "Thing"], "name": {"unknown": "value"}}""",
        """"author": {"@type": {"unknown": "value"}}""",
        """"nutrition": {"@type": ["NutritionInformation"], "calories": {"@type": "Energy"}}""",
        """"keywords": {"@type": "DefinedTerm"}""",
        """"recipeInstructions": {"@type": ["HowToSection"]}""",
        """"recipeInstructions": [{"@type": "HowToStep"}, 5, null, true]""",
        """"recipeInstructions": 5""",
        """"recipeYield": {"@type": "QuantitativeValue", "value": {"unknown": "value"}}""",
        """"image": {"@type": ["ImageObject"], "url": {"unknown": "value"}}""",
        """"inLanguage": {"@type": ["Language"]}""",
      ],
  )
  fun `values that cannot be read do not stop the import`(field: String) {
    assertThat(parse(""""name": "Cake", $field""").name).isEqualTo("Cake")
  }

  @ParameterizedTest
  @ValueSource(strings = [""" "Cake" """, """ ["Cake", "Pie"] """, """ {"@value": "Cake"} """])
  fun `reads texts`(text: String) {
    val recipe = parse(""""name": $text, "description": $text, "url": $text""")

    assertThat(listOf(recipe.name, recipe.description, recipe.url)).containsOnly("Cake")
  }

  @ParameterizedTest
  @CsvSource(
    "P0Y0M0DT0H30M0S, 30",
    "P0DT1H30M, 90",
    "P1D, 1440",
    "P1W, 10080",
    "PT1.5H, 90",
    "' pt45m ', 45",
    "PT90M, 90",
    // Unreadable
    "P1M, 0",
    "PT-5M, 0",
    "30 minutes, 0",
    "'', 0",
    "PT99999999999999999999H, 0",
  )
  fun `reads durations`(
    duration: String,
    minutes: Long,
  ) {
    val recipe = parse(""""prepTime": "$duration", "cookTime": ["$duration"]""")

    assertThat(recipe.prepTime).isEqualTo(Duration.ofMinutes(minutes))
    assertThat(recipe.cookTime).isEqualTo(Duration.ofMinutes(minutes))
  }

  @ParameterizedTest
  @ValueSource(
    strings =
      [
        """ "quick, easy ,, vegan" """,
        """ ["quick", "easy", "vegan"] """,
        """ ["quick, easy", {"@type": "DefinedTerm", "termCode": "vegan"}] """,
        """ ["quick, easy", {"@type": ["DefinedTerm"], "name": "vegan"}] """,
      ],
  )
  fun `reads keywords`(keywords: String) {
    assertThat(parse(""""keywords": $keywords""").keywords)
      .containsExactly("quick", "easy", "vegan")
  }

  @ParameterizedTest
  @ValueSource(
    strings =
      [
        """ "https://example.org/a.jpg" """,
        """ ["https://example.org/a.jpg"] """,
        """ {"@type": "ImageObject", "url": "https://example.org/a.jpg"} """,
        """ [{"@type": "ImageObject", "url": "https://example.org/a.jpg"}] """,
        """ {"@type": ["ImageObject"], "url": ["https://example.org/a.jpg"]} """,
        """ {"@type": "ImageObject", "contentUrl": "https://example.org/a.jpg"} """,
      ],
  )
  fun `reads images`(image: String) {
    assertThat(parse(""""image": $image""").images).containsExactly("https://example.org/a.jpg")
  }

  @ParameterizedTest
  @ValueSource(
    strings =
      [
        """ "Jane Doe" """,
        """ {"@type": "Person", "name": "Jane Doe"} """,
        """ [{"@type": "Organization", "name": "Jane  Doe"}] """,
        """ {"@type": ["Person", "Organization"], "name": "Jane Doe"} """,
      ],
  )
  fun `reads authors`(author: String) {
    assertThat(parse(""""author": $author""").author?.name).isEqualTo("Jane Doe")
  }

  @ParameterizedTest
  @CsvSource(
    "4, 4",
    "'\"4 servings\"', 4 servings",
    "'[\"4 servings\", \"4\"]', 4 servings",
    "'{\"@type\": \"QuantitativeValue\", \"value\": \"4\"}', 4",
  )
  fun `reads the yield`(
    json: String,
    expected: String,
  ) {
    assertThat(parse(""""recipeYield": $json""").recipeYield).isEqualTo(expected)
  }

  @Test
  fun `reads the diet`() {
    for (diet in
      listOf(
        """ "https://schema.org/VeganDiet" """,
        """ "http://schema.org/VeganDiet" """,
        """ "VeganDiet" """,
        // Only vegan and vegetarian recipes can be told apart later on
        """ ["https://schema.org/GlutenFreeDiet", "https://schema.org/VeganDiet"] """,
        """ ["https://schema.org/VegetarianDiet", "https://schema.org/VeganDiet"] """,
      )) {
      assertThat(parse(""""suitableForDiet": $diet""").suitableForDiet)
        .describedAs(diet)
        .isEqualTo(LDJsonRestrictedDiet.VeganDiet)
    }
    assertThat(parse(""""suitableForDiet": "unknown"""").suitableForDiet).isNull()
  }

  @Test
  fun `blank ingredients are skipped`() {
    val ingredients = parse(""""recipeIngredient": ["1 egg", " ", "salt"]""").recipeIngredient

    val group = LDJsonIngredientMapper.mapIngredientGroups(ingredients).single()

    assertThat(group.ingredients.map { it.label }).containsExactly("1 egg", "salt")
  }

  // Instructions

  @ParameterizedTest
  @ValueSource(
    strings =
      [
        """ "Mix\n\nBake" """,
        """ ["Mix", "Bake"] """,
        """ [{"@type": "HowToStep", "text": "Mix"}, {"@type": "HowToStep", "text": "Bake"}] """,
        """ [{"@type": ["HowToStep"], "name": "Mix"}, {"@type": "HowToStep", "text": "Bake"}] """,
        """ {"@type": "HowToStep", "itemListElement": [
          {"@type": "HowToDirection", "text": "Mix"}, {"@type": "HowToTip", "text": "Bake"}
        ]} """,
        """ {"@type": "ItemList", "itemListElement": ["Mix", {"@type": "HowToStep", "text": "Bake"}]} """,
        // A section for every step is just a list of steps
        """ [
          {"@type": "HowToSection", "itemListElement": [{"@type": "HowToStep", "text": "Mix"}]},
          {"@type": "HowToSection", "itemListElement": [{"@type": "HowToStep", "text": "Bake"}]}
        ] """,
      ],
  )
  fun `steps without sections become a single group`(instructions: String) {
    val group = instructionGroups(instructions).single()

    assertThat(group.label).isNull()
    assertThat(group.instructions.map { it.label }).containsExactly("Mix", "Bake")
  }

  @Test
  fun `sections become groups`() {
    val groups =
      instructionGroups(
        """
        [
          {"@type": "HowToSection", "name": "Dough", "itemListElement": ["Mix", "Rest"]},
          {"@type": "HowToSection", "name": "Topping", "itemListElement": [
            {"@type": "HowToStep", "text": "Chop"}, {"@type": "HowToStep", "text": "Spread"}
          ]}
        ]
        """,
      )

    assertThat(groups.map { it.label }).containsExactly("Dough", "Topping")
    assertThat(groups.map { it.index }).containsExactly(0, 1)
    assertThat(groups.map { group -> group.instructions.map { it.label } })
      .containsExactly(listOf("Mix", "Rest"), listOf("Chop", "Spread"))
  }

  @Test
  fun `sections with a single step keep their name`() {
    val groups =
      instructionGroups(
        """
        [
          "Preheat the oven", "Grease the tin",
          {"@type": "HowToSection", "name": "Dough", "itemListElement": ["Mix", "Rest"]},
          {"@type": "HowToSection", "name": "Baking", "itemListElement": "Bake"},
          {"@type": "HowToSection", "name": "Empty"},
          {"@type": "HowToSection"}
        ]
        """,
      )

    assertThat(groups.map { it.label }).containsExactly(null, "Dough", "Baking", "Empty")
    assertThat(groups.map { it.index }).containsExactly(0, 1, 2, 3)
    assertThat(groups.map { group -> group.instructions.map { it.label } })
      .containsExactly(
        listOf("Preheat the oven", "Grease the tin"),
        listOf("Mix", "Rest"),
        listOf("Bake"),
        listOf(),
      )
  }

  private fun instructionGroups(json: String) =
    LDJsonInstructionMapper.mapInstructionGroups(
      parse(""""recipeInstructions": $json""").recipeInstructions,
    )

  private fun parse(fields: String): LDJsonRecipe =
    CustomObjectMapper.ieInstance.readValue(
      """{"@context": "https://schema.org", "@type": "Recipe", $fields}""",
      LDJsonRecipe::class.java,
    )
}
