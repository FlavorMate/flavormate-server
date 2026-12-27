/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson.serializers

import de.flavormate.extensions.importExport.plugins.ldJson.models.types.LDJsonNutritionInformation
import tools.jackson.databind.JsonNode

class LDJsonNutritionDeserializer : LDJsonDeserializer<LDJsonNutritionInformation>() {
  override fun handleArray(node: JsonNode): LDJsonNutritionInformation? =
    node.firstNotNullOfOrNull(::handleNode)

  override fun handleObject(node: JsonNode): LDJsonNutritionInformation? {
    if (!hasType(node, "NutritionInformation")) return null

    fun read(field: String) = readText(node.path(field))

    return LDJsonNutritionInformation(
      calories = read("calories"),
      carbohydrateContent = read("carbohydrateContent"),
      cholesterolContent = read("cholesterolContent"),
      fatContent = read("fatContent"),
      fiberContent = read("fiberContent"),
      proteinContent = read("proteinContent"),
      saturatedFatContent = read("saturatedFatContent"),
      servingSize = read("servingSize"),
      sodiumContent = read("sodiumContent"),
      sugarContent = read("sugarContent"),
      transFatContent = read("transFatContent"),
      unsaturatedFatContent = read("unsaturatedFatContent"),
    )
  }

  override fun handleString(node: JsonNode): LDJsonNutritionInformation? = null

  override fun handleNumber(node: JsonNode): LDJsonNutritionInformation? = null
}
