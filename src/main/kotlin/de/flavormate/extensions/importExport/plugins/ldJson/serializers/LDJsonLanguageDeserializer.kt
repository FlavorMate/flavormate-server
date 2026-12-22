/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson.serializers

import tools.jackson.databind.JsonNode

class LDJsonLanguageDeserializer : LDJsonDeserializer<String>() {
  override fun handleArray(node: JsonNode): String? = node.firstNotNullOfOrNull(::handleNode)

  override fun handleObject(node: JsonNode): String? {
    if (!hasType(node, "Language")) return null

    return cleanString(readText(node.path("name")))
  }

  override fun handleString(node: JsonNode): String? = cleanString(node.stringValue())

  override fun handleNumber(node: JsonNode): String? = null
}
