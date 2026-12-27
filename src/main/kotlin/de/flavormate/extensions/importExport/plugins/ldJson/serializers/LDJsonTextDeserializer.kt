/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson.serializers

import tools.jackson.databind.JsonNode

class LDJsonTextDeserializer : LDJsonDeserializer<String>() {
  override fun handleArray(node: JsonNode): String? = readText(node)

  override fun handleObject(node: JsonNode): String? = readText(node)

  override fun handleString(node: JsonNode): String? = readText(node)

  override fun handleNumber(node: JsonNode): String? = readText(node)
}
