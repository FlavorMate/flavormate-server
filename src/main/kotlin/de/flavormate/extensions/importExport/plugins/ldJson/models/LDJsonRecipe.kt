/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson.models

import com.fasterxml.jackson.annotation.JsonProperty
import de.flavormate.extensions.importExport.plugins.ldJson.models.types.LDJsonNutritionInformation
import de.flavormate.extensions.importExport.plugins.ldJson.models.types.LDJsonRestrictedDiet
import de.flavormate.extensions.importExport.plugins.ldJson.models.types.step.LDJsonStep
import de.flavormate.extensions.importExport.plugins.ldJson.serializers.*
import de.flavormate.extensions.importExport.plugins.ldJson.serializers.LDJsonDurationDeserializer
import de.flavormate.extensions.importExport.plugins.ldJson.serializers.LDJsonTextDeserializer
import java.time.Duration
import tools.jackson.databind.annotation.JsonDeserialize

class LDJsonRecipe : LDJsonHowTo() {
  // Only written, because websites also use lists such as ["Recipe", "NewsArticle"]
  @JsonProperty("@type", access = JsonProperty.Access.READ_ONLY) override val type = "Recipe"

  @JsonDeserialize(using = LDJsonDurationDeserializer::class) var cookTime: Duration = Duration.ZERO

  @JsonDeserialize(using = LDJsonTextDeserializer::class) var cookingMethod: String? = null

  @JsonDeserialize(using = LDJsonNutritionDeserializer::class)
  var nutrition: LDJsonNutritionInformation? = null

  @JsonDeserialize(using = LDJsonDefinedTermDeserializer::class)
  var recipeCategory: List<String> = listOf()

  @JsonDeserialize(using = LDJsonDefinedTermDeserializer::class)
  var recipeCuisine: List<String> = listOf()

  @JsonDeserialize(using = LDJsonStringDeserializer::class)
  var recipeIngredient: List<String> = listOf()

  @JsonDeserialize(using = LDJsonStepDeserializer::class)
  var recipeInstructions: List<LDJsonStep> = listOf()

  @JsonDeserialize(using = LDJsonRecipeYieldDeserializer::class) var recipeYield: String? = null

  @JsonDeserialize(using = LDJsonRestrictedDietDeserializer::class)
  var suitableForDiet: LDJsonRestrictedDiet? = null
}
