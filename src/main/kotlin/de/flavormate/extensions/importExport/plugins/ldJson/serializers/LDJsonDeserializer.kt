/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson.serializers

import de.flavormate.configuration.jackson.CustomObjectMapper
import org.apache.commons.lang3.StringUtils
import tools.jackson.core.JsonParser
import tools.jackson.databind.DeserializationContext
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import tools.jackson.databind.ValueDeserializer
import tools.jackson.databind.node.JsonNodeType

abstract class LDJsonDeserializer<T> : ValueDeserializer<T?>() {
  protected var objectMapper: ObjectMapper = CustomObjectMapper.ieInstance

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

  protected fun cleanString(str: String?): String? =
    str?.replace("\\s+".toRegex(), " ").let(StringUtils::trimToNull)

  protected fun cleanStringList(list: List<String>): List<String>? =
    list.mapNotNull(::cleanString).takeIf { it.isNotEmpty() }

  protected fun createStringList(str: String?): List<String>? =
    str?.split("\\n+".toRegex())?.mapNotNull(::cleanString)?.takeIf { it.isNotEmpty() }
}
