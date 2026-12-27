/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson.serializers

import java.time.Duration
import tools.jackson.databind.JsonNode

/**
 * Reads ISO 8601 durations. In contrast to [Duration.parse], it accepts weeks, decimals such as
 * `PT1.5H`, and years and months if they are zero, because their length varies.
 */
class LDJsonDurationDeserializer : LDJsonDeserializer<Duration>() {
  override fun handleArray(node: JsonNode): Duration? = node.firstNotNullOfOrNull(::handleNode)

  override fun handleObject(node: JsonNode): Duration? = null

  override fun handleString(node: JsonNode): Duration? {
    val match = PATTERN.matchEntire(node.stringValue().trim().uppercase()) ?: return null

    val seconds =
      match.groupValues.drop(1).zip(SECONDS_PER_UNIT).sumOf { (value, secondsPerUnit) ->
        (value.replace(",", ".").toDoubleOrNull() ?: 0.0) * secondsPerUnit
      }

    return Duration.ofSeconds(seconds.toLong())
  }

  override fun handleNumber(node: JsonNode): Duration? =
    node.asLong(0).takeIf { it in 0..MAX_SECONDS }?.let(Duration::ofSeconds)

  companion object {
    // The limited length prevents values that the database cannot store
    private const val NUMBER = "(\\d{1,6}(?:[.,]\\d{1,6})?)"

    private val PATTERN =
      "P(?:0+Y)?(?:0+M)?(?:${NUMBER}W)?(?:${NUMBER}D)?(?:T(?:${NUMBER}H)?(?:${NUMBER}M)?(?:${NUMBER}S)?)?"
        .toRegex()

    /** Weeks, days, hours, minutes, seconds */
    private val SECONDS_PER_UNIT = listOf(604_800, 86_400, 3_600, 60, 1)

    private const val MAX_SECONDS = 1_000_000_000L
  }
}
