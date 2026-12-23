/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.bring.controllers

import de.flavormate.extensions.bring.services.BringService
import de.flavormate.extensions.share.services.ShareService
import de.flavormate.features.role.enums.RoleTypes
import de.flavormate.shared.enums.ImageResolution
import de.flavormate.utils.MimeTypes
import jakarta.annotation.security.RolesAllowed
import jakarta.enterprise.context.RequestScoped
import jakarta.ws.rs.*
import jakarta.ws.rs.core.MediaType
import org.jboss.resteasy.reactive.RestPath
import org.jboss.resteasy.reactive.RestQuery

@Path("/v3/bring")
@RequestScoped
class BringController(
  val bringService: BringService,
  private val shareService: ShareService,
) {
  @POST
  @RolesAllowed(RoleTypes.USER_VALUE)
  @Path("/{recipeId}")
  fun getBringUrl(
    @PathParam("recipeId") recipeId: String,
  ) = bringService.getBringUrl(recipeId)

  @GET
  @Path("/{token}/{id}")
  @RolesAllowed(RoleTypes.BRING_VALUE)
  @Produces(MediaType.TEXT_HTML)
  fun shareBring(
    @RestPath token: String,
    @RestPath id: String,
  ) = bringService.shareBring(id = id)

  @GET
  @Path("/{token}/{id}/file/{fileId}")
  @RolesAllowed(RoleTypes.BRING_VALUE)
  @Produces(MimeTypes.WEBP_MIME)
  fun bringFileId(
    @RestPath token: String,
    @RestPath id: String,
    @RestPath fileId: String,
    @RestQuery resolution: ImageResolution?,
  ) = shareService.shareFileId(id = id, fileId = fileId, resolution = resolution)
}
