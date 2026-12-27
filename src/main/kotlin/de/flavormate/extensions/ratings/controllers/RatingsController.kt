/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.ratings.controllers

import de.flavormate.extensions.ratings.dtos.RatingsDto
import de.flavormate.extensions.ratings.dtos.RecipeRatingFormDto
import de.flavormate.extensions.ratings.services.RatingsService
import de.flavormate.features.role.enums.RoleTypes
import jakarta.annotation.security.RolesAllowed
import jakarta.enterprise.context.RequestScoped
import jakarta.ws.rs.DELETE
import jakarta.ws.rs.GET
import jakarta.ws.rs.PUT
import jakarta.ws.rs.Path
import jakarta.ws.rs.core.MediaType
import org.eclipse.microprofile.openapi.annotations.media.Content
import org.eclipse.microprofile.openapi.annotations.media.Schema
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse
import org.jboss.resteasy.reactive.RestPath

@RequestScoped
@RolesAllowed(RoleTypes.USER_VALUE)
@Path("/v3/ratings")
class RatingsController(
  private val service: RatingsService,
) {
  @GET
  @Path("/{recipeId}")
  @APIResponse(
    responseCode = "200",
    description = "OK",
    content =
      [
        Content(
          mediaType = MediaType.APPLICATION_JSON,
          schema = Schema(implementation = RatingsDto::class),
        ),
      ],
  )
  @APIResponse(responseCode = "204", description = "Nobody has rated the recipe yet")
  fun getRecipesIdRating(
    @RestPath recipeId: String,
  ) = service.getRecipesIdRating(recipeId = recipeId)

  @PUT
  @Path("/{recipeId}")
  fun putRecipesIdRating(
    @RestPath recipeId: String,
    form: RecipeRatingFormDto,
  ) = service.putRecipesIdRating(recipeId = recipeId, form = form)

  @DELETE
  @Path("/{recipeId}")
  fun deleteRecipesIdRating(
    @RestPath recipeId: String,
  ) = service.deleteRecipesIdRating(recipeId = recipeId)
}
