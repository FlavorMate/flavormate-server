/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson.serializers

import de.flavormate.extensions.importExport.plugins.ldJson.models.types.LDJsonImageObject
import de.flavormate.extensions.importExport.plugins.ldJson.models.types.LDJsonSchema
import tools.jackson.databind.JsonNode
import tools.jackson.module.kotlin.convertValue

class LDJsonImageDeserializer : LDJsonDeserializer<List<String>>() {
  override fun handleArray(node: JsonNode): List<String>? =
    node.asSequence().mapNotNull(::handleNode).flatMap { it }.toList().takeIf { it.isNotEmpty() }

  override fun handleObject(node: JsonNode): List<String>? {
    val type = objectMapper.convertValue<LDJsonSchema>(node).type

    val image =
      when (type) {
        "ImageObject" -> objectMapper.convertValue<LDJsonImageObject>(node)
        else -> null
      }

    return cleanString(image?.url)?.let(::listOf)
  }

  override fun handleString(node: JsonNode): List<String>? =
    cleanString(node.stringValue())?.let(::listOf)

  override fun handleNumber(node: JsonNode): List<String>? = null
}
