/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson.serializers

import de.flavormate.extensions.importExport.plugins.ldJson.models.types.LDJsonPerson
import tools.jackson.databind.JsonNode

class LDJsonPersonDeserializer : LDJsonDeserializer<LDJsonPerson>() {
  override fun handleArray(node: JsonNode): LDJsonPerson? = node.firstNotNullOfOrNull(::handleNode)

  override fun handleObject(node: JsonNode): LDJsonPerson? {
    if (!hasType(node, "Person") && !hasType(node, "Organization")) return null

    return cleanString(readText(node.path("name")))?.let(::LDJsonPerson)
  }

  override fun handleString(node: JsonNode): LDJsonPerson? =
    cleanString(node.stringValue())?.let {
      return LDJsonPerson(it)
    }

  override fun handleNumber(node: JsonNode): LDJsonPerson? = null
}
