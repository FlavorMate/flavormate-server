/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson.services.importer

import tools.jackson.databind.JsonNode
import tools.jackson.databind.node.ArrayNode
import tools.jackson.databind.node.ObjectNode

/**
 * Websites can describe an object, such as the image of a recipe, anywhere on the page and only
 * refer to it with `{"@id": "..."}`.
 *
 * @param rootNodes All ld+json of the page, because the object can be in another script.
 */
class LDJsonReferences(
  rootNodes: List<JsonNode>,
) {
  private val objects = mutableMapOf<String, JsonNode>()

  init {
    rootNodes.forEach(::collect)
  }

  /**
   * Returns a copy of [recipe] whose fields contain the objects instead of references to them.
   * References within these objects stay, because objects can refer to each other in a circle.
   */
  fun resolve(recipe: JsonNode): JsonNode {
    if (recipe !is ObjectNode) return recipe

    val result = recipe.objectNode()

    for ((name, value) in recipe.properties()) {
      result.set(name, if (value is ArrayNode) resolveAll(value) else find(value))
    }

    return result
  }

  private fun resolveAll(values: ArrayNode): ArrayNode =
    values.arrayNode().apply { values.forEach { add(find(it)) } }

  private fun find(node: JsonNode): JsonNode = referenceOf(node)?.let(objects::get) ?: node

  private fun collect(node: JsonNode) {
    if (node.isObject && referenceOf(node) == null) {
      node.get("@id")?.takeIf { it.isString }?.let { objects.putIfAbsent(it.stringValue(), node) }
    }

    node.forEach(::collect)
  }

  /** The id if [node] contains nothing else */
  private fun referenceOf(node: JsonNode): String? =
    node.takeIf { it.isObject && it.size() == 1 }?.get("@id")?.takeIf { it.isString }?.stringValue()
}
