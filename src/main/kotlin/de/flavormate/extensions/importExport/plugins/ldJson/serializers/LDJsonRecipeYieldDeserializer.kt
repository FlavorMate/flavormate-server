/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson.serializers

import jakarta.json.JsonException
import tools.jackson.databind.JsonNode

class LDJsonRecipeYieldDeserializer : LDJsonDeserializer<String>() {
  override fun handleArray(node: JsonNode): String? =
    node.asSequence().mapNotNull(::handleNode).firstOrNull()

  override fun handleObject(node: JsonNode): String? {
    if (!hasType(node, "QuantitativeValue")) return null

    return cleanString(readText(node.path("value")))
  }

  @Throws(JsonException::class)
  override fun handleString(node: JsonNode): String? {
    val raw = node.stringValue()
    return cleanString(raw)
  }

  @Throws(JsonException::class)
  override fun handleNumber(node: JsonNode): String = node.numberValue().toString()
}
