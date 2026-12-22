/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.share.controllers

import de.flavormate.extensions.share.services.ShareService
import de.flavormate.features.role.enums.RoleTypes
import de.flavormate.shared.enums.ImageResolution
import de.flavormate.utils.MimeTypes
import jakarta.annotation.security.RolesAllowed
import jakarta.enterprise.context.RequestScoped
import jakarta.validation.constraints.NotBlank
import jakarta.ws.rs.*
import jakarta.ws.rs.core.MediaType
import org.jboss.resteasy.reactive.RestPath
import org.jboss.resteasy.reactive.RestQuery

/**
 * Bring -> share/{token}/bring
 *
 * In App -> share/{token}/in-app
 *
 * Web -> share/{token}/web
 *
 * File -> share/{token}/file
 */
@RequestScoped
@Path("/v3/share")
class ShareController(
  val service: ShareService,
) {
  @Path("/{id}")
  @RolesAllowed(RoleTypes.USER_VALUE)
  @POST
  fun createShareLink(
    @PathParam("id") id: String,
  ) = service.createShareLink(id)

  @Path("/{token}/{id}/web")
  @Produces(MediaType.TEXT_HTML)
  @RolesAllowed(RoleTypes.SHARE_VALUE)
  @GET
  fun shareWeb(
    @RestPath token: String,
    @RestPath id: String,
  ) = service.shareWeb(id)

  @GET
  @Path("/{token}/{id}/file/{fileId}")
  @RolesAllowed(RoleTypes.SHARE_VALUE)
  @Produces(MimeTypes.WEBP_MIME)
  fun shareFileId(
    @RestPath token: String,
    @RestPath id: String,
    @RestPath fileId: String,
    @RestQuery resolution: ImageResolution?,
  ) = service.shareFileId(id = id, fileId = fileId, resolution = resolution)

  @Path("/{token}/{id}/in-app")
  @RolesAllowed(RoleTypes.SHARE_VALUE)
  @GET
  fun openInApp(
    @RestPath token: String,
    @RestPath id: String,
    @RestQuery @NotBlank language: String,
  ) = service.openInApp(id = id, language = language)
}
