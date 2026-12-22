/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.core.language

import de.flavormate.exceptions.FBadRequestException
import de.flavormate.shared.enums.Language
import jakarta.ws.rs.container.ContainerRequestContext
import jakarta.ws.rs.container.ContainerRequestFilter
import jakarta.ws.rs.ext.Provider

/**
 * Rejects unsupported values of the `language` parameter, as there are no translations for them.
 */
@Provider
class LanguageRequestFilter : ContainerRequestFilter {
  override fun filter(ctx: ContainerRequestContext) {
    val language = ctx.uriInfo.queryParameters.getFirst("language") ?: return

    if (Language.entries.none { it.value == language }) {
      val supported = Language.entries.joinToString(", ") { it.value }
      throw FBadRequestException(message = "Unsupported language, use one of: $supported")
    }
  }
}
