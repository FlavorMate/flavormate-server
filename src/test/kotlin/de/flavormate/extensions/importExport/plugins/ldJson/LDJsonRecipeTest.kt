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
        """ "quick, easy ,, vegan" """,
        """ ["quick", "easy", "vegan"] """,
        """ ["quick, easy", {"@type": "DefinedTerm", "termCode": "vegan"}] """,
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
    assertThat(parse(""""suitableForDiet": "https://schema.org/VeganDiet"""").suitableForDiet)
      .isEqualTo(LDJsonRestrictedDiet.VeganDiet)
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
