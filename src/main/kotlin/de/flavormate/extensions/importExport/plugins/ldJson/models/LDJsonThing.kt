/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson.models

import com.fasterxml.jackson.annotation.JsonProperty
import de.flavormate.extensions.importExport.plugins.ldJson.models.types.LDJsonSchema
import de.flavormate.extensions.importExport.plugins.ldJson.serializers.LDJsonImageDeserializer
import de.flavormate.extensions.importExport.plugins.ldJson.serializers.LDJsonTextDeserializer
import tools.jackson.databind.annotation.JsonDeserialize

open class LDJsonThing : LDJsonSchema(null) {
  @JsonProperty("@type") override val type: String = "Thing"

  @JsonDeserialize(using = LDJsonTextDeserializer::class) var alternateName: String? = null

  @JsonDeserialize(using = LDJsonTextDeserializer::class) var description: String? = null

  @JsonDeserialize(using = LDJsonImageDeserializer::class)
  @JsonProperty("image")
  var images: List<String> = listOf()

  @JsonDeserialize(using = LDJsonTextDeserializer::class) var name: String? = null

  @JsonDeserialize(using = LDJsonTextDeserializer::class) var url: String? = null
}
