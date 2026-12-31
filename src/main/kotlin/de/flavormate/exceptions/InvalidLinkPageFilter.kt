/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.exceptions

import de.flavormate.shared.services.InvalidLinkPageService
import jakarta.ws.rs.container.ContainerRequestContext
import jakarta.ws.rs.container.ContainerResponseContext
import jakarta.ws.rs.container.ContainerResponseFilter
import jakarta.ws.rs.core.HttpHeaders
import jakarta.ws.rs.ext.Provider

/**
 * Shows browsers a page instead of an [ExceptionDto] if a link no longer works. The status stays
 * the same.
 *
 * Does not run for expired tokens, see [EmptyErrorHandler].
 */
@Provider
class InvalidLinkPageFilter(
  private val invalidLinkPageService: InvalidLinkPageService,
) : ContainerResponseFilter {
  override fun filter(
    request: ContainerRequestContext,
    response: ContainerResponseContext,
  ) {
    if (response.entity !is ExceptionDto) return

    val page =
      invalidLinkPageService.findPage(
        request.uriInfo.path,
        response.status,
        request.getHeaderString(HttpHeaders.ACCEPT),
      ) ?: return

    response.setEntity(page, emptyArray(), InvalidLinkPageService.MEDIA_TYPE)
  }
}
