/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson.serializers

import de.flavormate.extensions.importExport.plugins.ldJson.models.types.LDJsonRestrictedDiet
import tools.jackson.databind.JsonNode

class LDJsonRestrictedDietDeserializer : LDJsonDeserializer<LDJsonRestrictedDiet>() {
  override fun handleArray(node: JsonNode): LDJsonRestrictedDiet? =
    // Recipes only know vegan and vegetarian, so these matter more than the others
    node.mapNotNull(::handleNode).let { diets ->
      diets.find { it == LDJsonRestrictedDiet.VeganDiet }
        ?: diets.find { it == LDJsonRestrictedDiet.VegetarianDiet }
        ?: diets.firstOrNull()
    }

  override fun handleObject(node: JsonNode): LDJsonRestrictedDiet? = null

  /** The address of the diet with `http` or `https`, or only its name */
  override fun handleString(node: JsonNode): LDJsonRestrictedDiet? =
    LDJsonRestrictedDiet.fromString(node.stringValue().trim().substringAfterLast("/"))

  override fun handleNumber(node: JsonNode): LDJsonRestrictedDiet? = null
}
