/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.share.services

import de.flavormate.configuration.properties.FlavorMateProperties
import de.flavormate.core.auth.services.AuthTokenService
import de.flavormate.exceptions.FForbiddenException
import de.flavormate.exceptions.FNotFoundException
import de.flavormate.extensions.importExport.plugins.ldJson.services.exporter.IEPluginLDJsonExporter
import de.flavormate.extensions.importExport.services.IERecipeConvertService
import de.flavormate.extensions.share.controllers.ShareController
import de.flavormate.extensions.share.dtos.SharedAccountDto
import de.flavormate.extensions.share.mappers.SharedRecipeMapper
import de.flavormate.extensions.share.models.SharedImage
import de.flavormate.extensions.urlShortener.services.ShortenerService
import de.flavormate.features.recipe.dtos.mappers.RecipeDtoFullMapper
import de.flavormate.features.recipe.dtos.models.RecipeDtoFull
import de.flavormate.features.recipe.repositories.RecipeRepository
import de.flavormate.shared.enums.FilePath
import de.flavormate.shared.enums.ImageResolution
import de.flavormate.shared.services.AuthorizationDetails
import de.flavormate.shared.services.FileService
import de.flavormate.shared.services.TemplateService
import de.flavormate.utils.HtmlUtils
import io.quarkus.qute.Location
import io.quarkus.qute.Template
import io.quarkus.qute.TemplateInstance
import jakarta.enterprise.context.RequestScoped
import jakarta.transaction.Transactional
import jakarta.ws.rs.core.StreamingOutput
import jakarta.ws.rs.core.UriBuilder
import org.apache.hc.core5.net.URIBuilder

@RequestScoped
class ShareService(
  private val authorizationDetails: AuthorizationDetails,
  private val recipeRepository: RecipeRepository,
  private val templateService: TemplateService,
  private val shortenerService: ShortenerService,
  private val authTokenService: AuthTokenService,
  private val flavorMateProperties: FlavorMateProperties,
  private val fileService: FileService,
  private val ieRecipeConvertService: IERecipeConvertService,
) {
  private val server
    get() = flavorMateProperties.server().url()

  @Location("share/recipe.html") private lateinit var recipeTemplate: Template

  @Transactional
  fun createShareLink(id: String): String {
    val recipeEntity =
      recipeRepository.findById(id) ?: throw FNotFoundException(message = "Recipe not found!")

    val token =
      authTokenService.createAndSaveShareToken(authorizationDetails.accountRequired, recipeEntity)

    val path =
      UriBuilder.fromResource(ShareController::class.java)
        .path(ShareController::class.java, ShareController::shareWeb.name)
        .build(token, recipeEntity.id)
        .toString()

    return shortenerService.generateUrl(path, token)
  }

  fun shareFileId(
    id: String,
    fileId: String,
    resolution: ImageResolution?,
  ): StreamingOutput {
    if (!authTokenService.validateAccess(authorizationDetails.token, id)) {
      throw FForbiddenException(message = "Token is invalid")
    }

    val recipe =
      recipeRepository.findById(id) ?: throw FNotFoundException(message = "Recipe not found")

    val file =
      recipe.files.find { it.id == fileId } ?: throw FNotFoundException(message = "File not found")

    return fileService.streamImage(
      prefix = FilePath.Recipe,
      uuid = file.id,
      resolution = resolution.takeUnless { file.isTemporary } ?: ImageResolution.Original,
    )
  }

  fun shareWeb(id: String): TemplateInstance {
    if (!authTokenService.validateAccess(authorizationDetails.token, id)) {
      throw FForbiddenException(message = "Token is invalid")
    }

    val sharedRecipeMapper = SharedRecipeMapper(templateService)

    val recipeEntity =
      recipeRepository.findById(id) ?: throw FNotFoundException(message = "Recipe not found")

    val images =
      recipeEntity.filesStartingWithCover.map {
        SharedImage(
          url = getImageUrl(id, it.id, ImageResolution.Original),
          previewUrl = getImageUrl(id, it.id, ImageResolution.S1024),
        )
      }

    val ldJson =
      ieRecipeConvertService.convert(recipeEntity).let { IEPluginLDJsonExporter().export(it) }

    ldJson.images = images.map { it.url }

    val appUrl =
      UriBuilder.fromPath("flavormate://")
        .path("open")
        .queryParam("server", flavorMateProperties.server().url())
        .queryParam("type", "recipe")
        .queryParam("id", recipeEntity.id)
        .queryParam("token", authorizationDetails.token)
        .build()
        .toString()

    val data =
      mutableMapOf<String, Any?>(
        "appUrl" to appUrl,
        "recipe" to sharedRecipeMapper.map(recipeEntity, images),
        "ldJson" to HtmlUtils.toScriptJson(ldJson),
        "token" to authorizationDetails.token,
      )

    return templateService.handleTemplate(recipeTemplate, data)
  }

  private fun getImageUrl(
    id: String,
    fileId: String,
    resolution: ImageResolution,
  ): String {
    val path =
      UriBuilder.fromResource(ShareController::class.java)
        .path(ShareController::class.java, ShareController::shareFileId.name)
        .build(authorizationDetails.token, id, fileId)
        .toString()

    return URIBuilder(server)
      .appendPath(path)
      .addParameter("resolution", resolution.name)
      .toString()
  }

  fun openInApp(
    id: String,
    language: String,
  ): RecipeDtoFull {
    if (!authTokenService.validateAccess(authorizationDetails.token, id)) {
      throw FForbiddenException(message = "Token is invalid")
    }

    val recipeEntity =
      recipeRepository.findById(id) ?: throw FNotFoundException(message = "Recipe not found")

    // Everybody with the link can read this, so it must not contain the username
    return RecipeDtoFullMapper.mapNotNullL10n(input = recipeEntity, language = language)
      .copy(ownedBy = SharedAccountDto(recipeEntity.ownedBy.displayName))
  }
}
