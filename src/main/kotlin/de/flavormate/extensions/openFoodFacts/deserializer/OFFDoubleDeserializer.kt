/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.openFoodFacts.deserializer

import tools.jackson.core.JsonParser
import tools.jackson.core.JsonToken
import tools.jackson.databind.DeserializationContext
import tools.jackson.databind.ValueDeserializer

/** Open Food Facts sends some numbers as text. Everything that is not a number becomes null. */
class OFFDoubleDeserializer : ValueDeserializer<Double>() {
  override fun deserialize(
    jsonParser: JsonParser,
    context: DeserializationContext?,
  ): Double? =
    when (jsonParser.currentToken()) {
      JsonToken.VALUE_NUMBER_INT,
      JsonToken.VALUE_NUMBER_FLOAT -> {
        jsonParser.doubleValue
      }

      JsonToken.VALUE_STRING -> {
        jsonParser.string.trim().toDoubleOrNull()?.takeIf { it.isFinite() }
      }

      else -> {
        jsonParser.skipChildren()
        null
      }
    }
}
