/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson.serializers

import de.flavormate.extensions.importExport.plugins.ldJson.models.types.LDJsonQuantitativeValue
import de.flavormate.extensions.importExport.plugins.ldJson.models.types.LDJsonSchema
import jakarta.json.JsonException
import tools.jackson.databind.JsonNode
import tools.jackson.module.kotlin.convertValue

class LDJsonRecipeYieldDeserializer : LDJsonDeserializer<String>() {
  override fun handleArray(node: JsonNode): String? =
    node.asSequence().mapNotNull(::handleNode).firstOrNull()

  override fun handleObject(node: JsonNode): String? {
    val type = objectMapper.convertValue<LDJsonSchema>(node).type

    val quantitativeValue =
      when (type) {
        "QuantitativeValue" -> objectMapper.convertValue<LDJsonQuantitativeValue>(node)
        else -> null
      }

    return cleanString(quantitativeValue?.value)
  }

  @Throws(JsonException::class)
  override fun handleString(node: JsonNode): String? {
    val raw = node.stringValue()
    return cleanString(raw)
  }

  @Throws(JsonException::class)
  override fun handleNumber(node: JsonNode): String = node.numberValue().toString()
}
