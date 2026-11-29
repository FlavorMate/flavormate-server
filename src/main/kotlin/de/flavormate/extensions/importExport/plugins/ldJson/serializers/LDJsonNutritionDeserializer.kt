/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson.serializers

import de.flavormate.extensions.importExport.plugins.ldJson.models.types.LDJsonNutritionInformation
import de.flavormate.extensions.importExport.plugins.ldJson.models.types.LDJsonSchema
import tools.jackson.databind.JsonNode
import tools.jackson.module.kotlin.convertValue

class LDJsonNutritionDeserializer : LDJsonDeserializer<LDJsonNutritionInformation>() {
  override fun handleArray(node: JsonNode): LDJsonNutritionInformation? =
    node.firstNotNullOfOrNull(::handleNode)

  override fun handleObject(node: JsonNode): LDJsonNutritionInformation? {
    val type = objectMapper.convertValue<LDJsonSchema>(node).type

    val nutrition =
      when (type) {
        "NutritionInformation" -> objectMapper.convertValue<LDJsonNutritionInformation>(node)
        else -> null
      }

    return nutrition
  }

  override fun handleString(node: JsonNode): LDJsonNutritionInformation? = null

  override fun handleNumber(node: JsonNode): LDJsonNutritionInformation? = null
}
