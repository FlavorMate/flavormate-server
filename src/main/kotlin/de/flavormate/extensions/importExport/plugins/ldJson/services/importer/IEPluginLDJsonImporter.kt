/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson.services.importer

import de.flavormate.exceptions.FBadRequestException
import de.flavormate.extensions.importExport.models.IEPluginContext
import de.flavormate.extensions.importExport.models.ieRecipeDraft.IERecipeDraft
import de.flavormate.extensions.importExport.models.ieRecipeDraft.IERecipeDraftInstructionGroup
import de.flavormate.extensions.importExport.plugins.ldJson.mappers.LDJsonIngredientMapper
import de.flavormate.extensions.importExport.plugins.ldJson.mappers.LDJsonInstructionMapper
import de.flavormate.extensions.importExport.plugins.ldJson.mappers.LDJsonServingMapper
import de.flavormate.extensions.importExport.plugins.ldJson.models.LDJsonRecipe
import de.flavormate.extensions.importExport.plugins.ldJson.models.types.LDJsonRestrictedDiet
import de.flavormate.shared.enums.Diet
import de.flavormate.shared.enums.Language
import de.flavormate.shared.extensions.toKebabCase
import de.flavormate.shared.services.DownloadService
import de.flavormate.shared.services.LanguageDetectorService
import de.flavormate.utils.URLUtils
import io.quarkus.logging.Log
import java.io.File
import org.apache.commons.lang3.StringUtils

class IEPluginLDJsonImporter(
  private val context: IEPluginContext,
  private val languageDetectorService: LanguageDetectorService,
  private val downloadService: DownloadService,
) {
  fun import(input: LDJsonRecipe): IERecipeDraft {
    val instructionGroups = LDJsonInstructionMapper.mapInstructionGroups(input.recipeInstructions)

    val lang =
      input.inLanguage?.let { Language.from(it) } ?: getLanguage(instructionGroups) ?: Language.EN

    return IERecipeDraft(
      cookTime = input.cookTime,
      course = null,
      description = input.description ?: input.alternativeHeadline,
      diet = mapDiet(input.suitableForDiet),
      label = input.name ?: input.alternateName,
      prepTime = input.prepTime,
      restTime = null,
      serving = LDJsonServingMapper.mapServing(input.recipeYield ?: input.yield, lang),
      instructionGroups = instructionGroups,
      ingredientGroups = LDJsonIngredientMapper.mapIngredientGroups(input.recipeIngredient),
      categories = input.recipeCategory.filter(StringUtils::isNotBlank),
      tags = input.keywords.filter(StringUtils::isNotBlank).map { it.toKebabCase() },
      files = input.images.mapNotNull(::downloadImage),
      cover = null,
      url = input.url,
      language = lang,
    )
  }

  /** The recipe is also useful without an image whose address is invalid or which is too large */
  private fun downloadImage(url: String): File? =
    try {
      val uri = URLUtils.cleanURL(url.replace(" ", "%20"))

      downloadService.downloadFile(uri, context.maxImageSize)?.toFile()
    } catch (e: FBadRequestException) {
      Log.info("Skipping image $url", e)
      null
    }

  private fun getLanguage(input: List<IERecipeDraftInstructionGroup>): Language? {
    val text = input.flatMap { it.instructions }.mapNotNull { it.label }.joinToString("\n")

    return languageDetectorService.getLanguage(text)
  }

  private fun mapDiet(input: LDJsonRestrictedDiet?): Diet? =
    when (input) {
      LDJsonRestrictedDiet.VegetarianDiet -> Diet.Vegetarian
      LDJsonRestrictedDiet.VeganDiet -> Diet.Vegan
      else -> null
    }
}
