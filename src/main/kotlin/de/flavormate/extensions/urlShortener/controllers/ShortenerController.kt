/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.urlShortener.controllers

import de.flavormate.extensions.urlShortener.services.ShortenerService
import jakarta.enterprise.context.RequestScoped
import jakarta.ws.rs.GET
import jakarta.ws.rs.Path
import jakarta.ws.rs.PathParam
import jakarta.ws.rs.core.Response
import java.net.URI
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse

@RequestScoped
@Path("/s")
class ShortenerController(
  val shortenerService: ShortenerService,
) {
  @GET
  @Path("/{shortPath}")
  @APIResponse(responseCode = "307", description = "Redirect")
  fun redirectToOriginalUrl(
    @PathParam("shortPath") shortPath: String,
  ): Response {
    val newLocation = shortenerService.findByShortPath(shortPath)

    // Not permanent, because browsers would remember the target of a deleted link
    return Response.temporaryRedirect(URI.create(newLocation)).build()
  }
}
