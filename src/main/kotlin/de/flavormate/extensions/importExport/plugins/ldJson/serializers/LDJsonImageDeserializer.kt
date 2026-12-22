/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson.serializers

import tools.jackson.databind.JsonNode

class LDJsonImageDeserializer : LDJsonDeserializer<List<String>>() {
  override fun handleArray(node: JsonNode): List<String>? =
    node.asSequence().mapNotNull(::handleNode).flatMap { it }.toList().takeIf { it.isNotEmpty() }

  override fun handleObject(node: JsonNode): List<String>? {
    if (!hasType(node, "ImageObject")) return null

    val url = readText(node.path("url")) ?: readText(node.path("contentUrl"))

    return cleanString(url)?.let(::listOf)
  }

  override fun handleString(node: JsonNode): List<String>? =
    cleanString(node.stringValue())?.let(::listOf)

  override fun handleNumber(node: JsonNode): List<String>? = null
}
