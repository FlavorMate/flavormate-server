/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.shared.services

import de.flavormate.shared.resourceBundles.AppMessages
import io.quarkus.qute.Location
import io.quarkus.qute.Template
import io.quarkus.qute.TemplateInstance
import jakarta.enterprise.context.RequestScoped
import jakarta.ws.rs.core.MediaType
import jakarta.ws.rs.core.Response

/** The page for links that were used, deleted or have expired */
@RequestScoped
class InvalidLinkPageService(
  private val templateService: TemplateService,
) {
  companion object {
    val MEDIA_TYPE: MediaType = MediaType.TEXT_HTML_TYPE.withCharset(Charsets.UTF_8.name())

    private const val RECOVERY_PATH = "/v3/recovery/password/reset/"
    private const val REGISTRATION_PATH = "/v3/registration/verify/"
    private const val SHORT_PATH = "/s/"

    private val INVALID_TOKEN =
      setOf(Response.Status.UNAUTHORIZED.statusCode, Response.Status.FORBIDDEN.statusCode)
  }

  @Location("links/invalid.html") private lateinit var template: Template

  /** @param hint Tells the user how to get a new link */
  fun render(hint: (AppMessages) -> String): TemplateInstance =
    templateService.handleTemplate(
      template,
      mutableMapOf("hint" to templateService.getMessage(hint)),
    )

  /**
   * Returns the page if an error was caused by opening a link of a mail or a short link, otherwise
   * `null`.
   *
   * @param path Without the configured server path
   * @param accept The `Accept` header. Only browsers ask for HTML explicitly, all other clients
   *   still get JSON.
   */
  fun findPage(
    path: String,
    status: Int,
    accept: String?,
  ): String? {
    if (accept?.contains(MediaType.TEXT_HTML, ignoreCase = true) != true) return null

    return findHint("/" + path.removePrefix("/"), status)?.let { render(it).render() }
  }

  private fun findHint(
    path: String,
    status: Int,
  ): ((AppMessages) -> String)? =
    when {
      // Expired links are deleted every night
      path.startsWith(SHORT_PATH) && status == Response.Status.NOT_FOUND.statusCode -> {
        AppMessages::linkInvalid_hint
      }

      status !in INVALID_TOKEN -> {
        null
      }

      path.startsWith(RECOVERY_PATH) -> {
        AppMessages::linkInvalid_recoveryHint
      }

      path.startsWith(REGISTRATION_PATH) -> {
        AppMessages::linkInvalid_registrationHint
      }

      else -> {
        null
      }
    }
}
