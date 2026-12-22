/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson.models.types

import com.fasterxml.jackson.annotation.JsonProperty

open class LDJsonSchema(
  @JsonProperty("@type") open val type: String?,
) {
  // Only written, because websites also use lists and objects
  @JsonProperty("@context", access = JsonProperty.Access.READ_ONLY)
  val context: String = "https://schema.org"
}
