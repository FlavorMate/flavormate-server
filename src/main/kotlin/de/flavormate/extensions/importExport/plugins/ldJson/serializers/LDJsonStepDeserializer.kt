/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson.serializers

import de.flavormate.extensions.importExport.plugins.ldJson.models.types.LDJsonSchema
import de.flavormate.extensions.importExport.plugins.ldJson.models.types.step.LDJsonHowToSection
import de.flavormate.extensions.importExport.plugins.ldJson.models.types.step.LDJsonHowToStep
import de.flavormate.extensions.importExport.plugins.ldJson.models.types.step.LDJsonStep
import tools.jackson.databind.JsonNode
import tools.jackson.module.kotlin.convertValue

class LDJsonStepDeserializer : LDJsonDeserializer<List<LDJsonStep>>() {
  override fun handleArray(node: JsonNode): List<LDJsonStep>? =
    node.asSequence().mapNotNull(::handleNode).flatMap { it }.toList().takeIf { it.isNotEmpty() }

  override fun handleObject(node: JsonNode): List<LDJsonStep>? {
    val type = objectMapper.convertValue<LDJsonSchema>(node).type

    val step =
      when (type) {
        "Text",
        "HowToStep" -> objectMapper.convertValue<LDJsonHowToStep>(node)

        "HowToSection" -> objectMapper.convertValue<LDJsonHowToSection>(node)

        else -> null
      }

    return step?.let(::listOf)
  }

  override fun handleString(node: JsonNode): List<LDJsonStep>? =
    createStringList(node.stringValue())?.map { LDJsonHowToStep(it, null) }

  override fun handleNumber(node: JsonNode): List<LDJsonStep>? =
    createStringList(node.stringValue())?.map { LDJsonHowToStep(it, null) }
}
