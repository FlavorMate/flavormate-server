/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson.models

import com.fasterxml.jackson.annotation.JsonProperty
import de.flavormate.extensions.importExport.plugins.ldJson.models.types.LDJsonPerson
import de.flavormate.extensions.importExport.plugins.ldJson.serializers.LDJsonDefinedTermDeserializer
import de.flavormate.extensions.importExport.plugins.ldJson.serializers.LDJsonInstantDeserializer
import de.flavormate.extensions.importExport.plugins.ldJson.serializers.LDJsonLanguageDeserializer
import de.flavormate.extensions.importExport.plugins.ldJson.serializers.LDJsonPersonDeserializer
import de.flavormate.extensions.importExport.plugins.ldJson.serializers.LDJsonTextDeserializer
import java.time.Instant
import tools.jackson.databind.annotation.JsonDeserialize

open class LDJsonCreativeWork : LDJsonThing() {
  @JsonProperty("@type") override val type = "CreativeWork"

  @JsonDeserialize(using = LDJsonTextDeserializer::class) var alternativeHeadline: String? = null

  @JsonDeserialize(using = LDJsonPersonDeserializer::class) var author: LDJsonPerson? = null

  @JsonDeserialize(using = LDJsonInstantDeserializer::class) var dateCreated: Instant? = null

  @JsonDeserialize(using = LDJsonInstantDeserializer::class) var dateModified: Instant? = null

  @JsonDeserialize(using = LDJsonInstantDeserializer::class) var datePublished: Instant? = null

  @JsonDeserialize(using = LDJsonLanguageDeserializer::class) var inLanguage: String? = null

  @JsonDeserialize(using = LDJsonDefinedTermDeserializer::class)
  var keywords: List<String> = listOf()

  @JsonDeserialize(using = LDJsonTextDeserializer::class) var text: String? = null
}
