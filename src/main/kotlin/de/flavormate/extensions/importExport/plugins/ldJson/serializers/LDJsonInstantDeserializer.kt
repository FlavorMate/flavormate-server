/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson.serializers

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import tools.jackson.databind.JsonNode

class LDJsonInstantDeserializer : LDJsonDeserializer<Instant>() {
  override fun handleArray(node: JsonNode): Instant? = null

  override fun handleObject(node: JsonNode): Instant? = null

  override fun handleString(node: JsonNode): Instant? =
    parseAsInstant(node.stringValue()) ?: parseAsLocalDate(node.stringValue())

  override fun handleNumber(node: JsonNode): Instant? = null

  private fun parseAsInstant(input: String): Instant? = runCatching {
    Instant.parse(input)
  }
    .getOrNull()

  private fun parseAsLocalDate(
    input: String,
    zone: ZoneOffset = ZoneOffset.UTC,
  ): Instant? = runCatching { LocalDate.parse(input).atStartOfDay(zone).toInstant() }.getOrNull()
}
