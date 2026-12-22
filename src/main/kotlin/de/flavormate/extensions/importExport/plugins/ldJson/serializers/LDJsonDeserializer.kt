/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson.serializers

import org.apache.commons.lang3.StringUtils
import tools.jackson.core.JsonParser
import tools.jackson.databind.DeserializationContext
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ValueDeserializer
import tools.jackson.databind.node.JsonNodeType

/**
 * Reads the values of a field, which websites write in many different ways.
 *
 * A single unusual value must not stop the whole import. Implementations return null for everything
 * they don't understand and read objects field by field, because converting a whole object fails if
 * one of its fields has an unexpected type.
 */
abstract class LDJsonDeserializer<T> : ValueDeserializer<T?>() {
  override fun deserialize(
    jsonParser: JsonParser,
    context: DeserializationContext?,
  ): T? {
    val node = jsonParser.readValueAsTree<JsonNode>()
    return handleNode(node)
  }

  protected fun handleNode(node: JsonNode): T? =
    when (node.nodeType) {
      JsonNodeType.ARRAY -> handleArray(node)
      JsonNodeType.OBJECT -> handleObject(node)
      JsonNodeType.STRING -> handleString(node)
      JsonNodeType.NUMBER -> handleNumber(node)
      else -> null
    }

  abstract fun handleArray(node: JsonNode): T?

  abstract fun handleObject(node: JsonNode): T?

  abstract fun handleString(node: JsonNode): T?

  abstract fun handleNumber(node: JsonNode): T?

  /** Checks the type of an object, which can also be a list of types */
  protected fun hasType(
    node: JsonNode,
    type: String,
  ): Boolean {
    val types = node.path("@type")

    return (if (types.isArray) types.toList() else listOf(types)).any {
      it.isString && it.stringValue().substringAfterLast("/").equals(type, ignoreCase = true)
    }
  }

  /** Reads a text or number, or the first one of a list. Returns null for everything else. */
  protected fun readText(node: JsonNode): String? =
    when (node.nodeType) {
      JsonNodeType.STRING -> StringUtils.trimToNull(node.stringValue())

      JsonNodeType.NUMBER -> node.numberValue().toString()

      JsonNodeType.ARRAY -> node.firstNotNullOfOrNull(::readText)

      // A text together with its language
      JsonNodeType.OBJECT -> node.get("@value")?.let(::readText)

      else -> null
    }

  protected fun cleanString(str: String?): String? =
    str?.replace("\\s+".toRegex(), " ").let(StringUtils::trimToNull)

  protected fun cleanStringList(list: List<String>): List<String>? =
    list.mapNotNull(::cleanString).takeIf { it.isNotEmpty() }

  protected fun createStringList(str: String?): List<String>? =
    str?.split("\\n+".toRegex())?.mapNotNull(::cleanString)?.takeIf { it.isNotEmpty() }
}
