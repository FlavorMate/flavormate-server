/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.openFoodFacts.deserializer

import tools.jackson.core.JsonParser
import tools.jackson.databind.DeserializationContext
import tools.jackson.databind.ValueDeserializer

class OFFDoubleDeserializer : ValueDeserializer<Double>() {
  override fun deserialize(
    jsonParser: JsonParser,
    context: DeserializationContext?,
  ): Double? {
    val value = jsonParser.doubleValue
    return if (jsonParser.doubleValue == 0.0) null else value
  }
}
