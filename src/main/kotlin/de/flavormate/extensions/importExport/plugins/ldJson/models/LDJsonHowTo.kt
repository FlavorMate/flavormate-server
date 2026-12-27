/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson.models

import com.fasterxml.jackson.annotation.JsonProperty
import de.flavormate.extensions.importExport.plugins.ldJson.models.types.step.LDJsonStep
import de.flavormate.extensions.importExport.plugins.ldJson.serializers.LDJsonDurationDeserializer
import de.flavormate.extensions.importExport.plugins.ldJson.serializers.LDJsonStepDeserializer
import de.flavormate.extensions.importExport.plugins.ldJson.serializers.LDJsonTextDeserializer
import java.time.Duration
import tools.jackson.databind.annotation.JsonDeserialize

open class LDJsonHowTo : LDJsonCreativeWork() {
  @JsonProperty("@type") override val type = "HowTo"

  @JsonDeserialize(using = LDJsonDurationDeserializer::class)
  var performTime: Duration = Duration.ZERO

  @JsonDeserialize(using = LDJsonDurationDeserializer::class) var prepTime: Duration = Duration.ZERO

  @JsonDeserialize(using = LDJsonStepDeserializer::class) var step: List<LDJsonStep> = listOf()

  @JsonDeserialize(using = LDJsonDurationDeserializer::class)
  var totalTime: Duration = Duration.ZERO

  @JsonDeserialize(using = LDJsonTextDeserializer::class) var yield: String? = null
}
