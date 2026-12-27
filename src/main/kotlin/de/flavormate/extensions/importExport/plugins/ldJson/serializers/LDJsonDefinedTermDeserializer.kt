/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson.serializers

import tools.jackson.databind.JsonNode

class LDJsonDefinedTermDeserializer : LDJsonDeserializer<List<String>>() {
  override fun handleArray(node: JsonNode): List<String>? =
    node.asSequence().mapNotNull(::handleNode).flatMap { it }.toList().takeIf { it.isNotEmpty() }

  override fun handleObject(node: JsonNode): List<String>? {
    if (!hasType(node, "DefinedTerm")) return null

    return createStringList(readText(node.path("termCode")) ?: readText(node.path("name")))
  }

  override fun handleString(node: JsonNode): List<String>? =
    cleanStringList(node.stringValue().split(","))

  override fun handleNumber(node: JsonNode): List<String>? = null
}
