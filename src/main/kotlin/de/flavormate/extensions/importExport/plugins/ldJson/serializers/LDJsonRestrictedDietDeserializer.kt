/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson.serializers

import de.flavormate.extensions.importExport.plugins.ldJson.models.types.LDJsonRestrictedDiet
import tools.jackson.databind.JsonNode

class LDJsonRestrictedDietDeserializer : LDJsonDeserializer<LDJsonRestrictedDiet>() {
  private val prefix = "https://schema.org/"

  override fun handleArray(node: JsonNode): LDJsonRestrictedDiet? =
    node.asSequence().mapNotNull(::handleNode).firstOrNull()

  override fun handleObject(node: JsonNode): LDJsonRestrictedDiet? = null

  override fun handleString(node: JsonNode): LDJsonRestrictedDiet? {
    if (!node.stringValue().startsWith(prefix)) return null
    val rawValue = node.stringValue().substring(prefix.length)
    return LDJsonRestrictedDiet.fromString(rawValue)
  }

  override fun handleNumber(node: JsonNode): LDJsonRestrictedDiet? = null
}
