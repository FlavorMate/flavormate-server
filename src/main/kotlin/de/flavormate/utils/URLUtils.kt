/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.utils

import de.flavormate.exceptions.ErrorCode
import de.flavormate.exceptions.FBadRequestException
import java.net.URI
import org.apache.hc.core5.net.URIBuilder

object URLUtils {
  fun cleanURL(url: String): URIBuilder {
    try {
      val builder = URIBuilder(encodeUrl(url))
      validateUrl(builder)

      val nonTrackingParams = builder.queryParams.filter { !it.name.startsWith("utm_") }
      builder.setParameters(nonTrackingParams)

      return builder.optimize()
    } catch (_: Exception) {
      throw FBadRequestException(message = "Invalid url", code = ErrorCode.URL_INVALID)
    }
  }

  /**
   * [URIBuilder] damages characters outside of ASCII and reads a `+` in the query as a plus instead
   * of a space, so both have to be percent-encoded first.
   */
  private fun encodeUrl(url: String): String {
    val encoded = URI(url).toASCIIString()
    val query = URI(encoded).rawQuery ?: return encoded

    return encoded.replaceFirst("?$query", "?${query.replace("+", "%20")}")
  }

  /** Same as [cleanURL], but returns null for invalid urls. */
  fun cleanURLOrNull(url: String?): String? = url?.let {
    runCatching { cleanURL(it).toString() }.getOrNull()
  }

  /** Removes the configured server path (e.g. `/api`) from the start of a request path. */
  fun removeServerPath(
    path: String,
    serverPath: String,
  ): String {
    val prefix = serverPath.trim('/')

    if (prefix.isEmpty()) return path

    return if (path.startsWith("/$prefix/")) path.removePrefix("/$prefix") else path
  }

  fun validateUrl(builder: URIBuilder) {
    if (
      builder.scheme == null ||
        !builder.scheme.matches(Regex("^https?$")) ||
        builder.host.isNullOrBlank()
    ) {
      throw FBadRequestException(message = "Invalid url", code = ErrorCode.URL_INVALID)
    }
  }
}
