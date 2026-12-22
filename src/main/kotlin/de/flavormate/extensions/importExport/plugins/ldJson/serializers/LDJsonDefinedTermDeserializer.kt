/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson.serializers

import de.flavormate.extensions.importExport.plugins.ldJson.models.types.LDJsonDefinedTerm
import de.flavormate.extensions.importExport.plugins.ldJson.models.types.LDJsonSchema
import tools.jackson.databind.JsonNode
import tools.jackson.module.kotlin.convertValue

class LDJsonDefinedTermDeserializer : LDJsonDeserializer<List<String>>() {
  override fun handleArray(node: JsonNode): List<String>? =
    node.asSequence().mapNotNull(::handleNode).flatMap { it }.toList().takeIf { it.isNotEmpty() }

  override fun handleObject(node: JsonNode): List<String>? {
    val type = objectMapper.convertValue<LDJsonSchema>(node).type

    val definedTerm =
      when (type) {
        "DefinedTerm" -> objectMapper.convertValue<LDJsonDefinedTerm>(node)
        else -> null
      }

    return createStringList(definedTerm?.termCode)
  }

  override fun handleString(node: JsonNode): List<String>? =
    cleanStringList(node.stringValue().split(","))

  override fun handleNumber(node: JsonNode): List<String>? = null
}
