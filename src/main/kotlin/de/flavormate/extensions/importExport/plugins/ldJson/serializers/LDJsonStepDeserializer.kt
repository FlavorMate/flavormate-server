/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson.serializers

import de.flavormate.extensions.importExport.plugins.ldJson.models.types.step.LDJsonHowToSection
import de.flavormate.extensions.importExport.plugins.ldJson.models.types.step.LDJsonHowToStep
import de.flavormate.extensions.importExport.plugins.ldJson.models.types.step.LDJsonStep
import tools.jackson.databind.JsonNode

class LDJsonStepDeserializer : LDJsonDeserializer<List<LDJsonStep>>() {
  override fun handleArray(node: JsonNode): List<LDJsonStep>? =
    node.asSequence().mapNotNull(::handleNode).flatMap { it }.toList().takeIf { it.isNotEmpty() }

  /**
   * Other types than sections are steps or lists of steps. A step without a text of its own
   * consists of directions and tips, or has only a name.
   */
  override fun handleObject(node: JsonNode): List<LDJsonStep>? {
    val text = readText(node.path("text"))
    val name = readText(node.path("name"))
    val children = handleNode(node.path("itemListElement"))

    if (hasType(node, "HowToSection")) {
      val steps = children ?: listOfNotNull(text?.let(::createStep))
      return listOf(LDJsonHowToSection(name = name, position = null, itemListElement = steps))
    }

    return when {
      text != null -> listOf(createStep(text))
      children != null -> children
      name != null -> listOf(createStep(name))
      else -> null
    }
  }

  override fun handleString(node: JsonNode): List<LDJsonStep>? =
    createStringList(node.stringValue())?.map(::createStep)

  override fun handleNumber(node: JsonNode): List<LDJsonStep>? = null

  private fun createStep(text: String) = LDJsonHowToStep(text = text, position = null)
}
