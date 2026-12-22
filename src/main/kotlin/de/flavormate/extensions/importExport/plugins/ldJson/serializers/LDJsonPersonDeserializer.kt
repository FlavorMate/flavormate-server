/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson.serializers

import de.flavormate.extensions.importExport.plugins.ldJson.models.types.LDJsonPerson
import de.flavormate.extensions.importExport.plugins.ldJson.models.types.LDJsonSchema
import tools.jackson.databind.JsonNode
import tools.jackson.module.kotlin.convertValue

class LDJsonPersonDeserializer : LDJsonDeserializer<LDJsonPerson>() {
  override fun handleArray(node: JsonNode): LDJsonPerson? = node.firstNotNullOfOrNull(::handleNode)

  override fun handleObject(node: JsonNode): LDJsonPerson? {
    val type = objectMapper.convertValue<LDJsonSchema>(node).type

    val person =
      when (type) {
        "Person",
        "Organization" -> objectMapper.convertValue<LDJsonPerson>(node)

        else -> null
      }

    return cleanString(person?.name)?.let {
      return LDJsonPerson(it)
    }
  }

  override fun handleString(node: JsonNode): LDJsonPerson? =
    cleanString(node.stringValue())?.let {
      return LDJsonPerson(it)
    }

  override fun handleNumber(node: JsonNode): LDJsonPerson? = null
}
