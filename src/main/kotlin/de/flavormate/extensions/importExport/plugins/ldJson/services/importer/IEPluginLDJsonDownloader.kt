/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson.services.importer

import com.fleeksoft.ksoup.Ksoup
import com.fleeksoft.ksoup.nodes.Document
import com.fleeksoft.ksoup.parseInputStream
import com.fleeksoft.ksoup.select.Elements
import de.flavormate.exceptions.ErrorCode
import de.flavormate.exceptions.FNotFoundException
import de.flavormate.extensions.importExport.models.IEPluginContext
import de.flavormate.extensions.importExport.plugins.ldJson.models.LDJsonRecipe
import de.flavormate.shared.extensions.stripHTMLTags
import de.flavormate.shared.services.DownloadService
import de.flavormate.utils.URLUtils
import io.quarkus.logging.Log
import kotlin.io.path.deleteIfExists
import kotlin.io.path.inputStream
import org.apache.hc.core5.net.URIBuilder
import tools.jackson.core.JacksonException
import tools.jackson.databind.JsonNode
import tools.jackson.module.kotlin.treeToValue

class IEPluginLDJsonDownloader(
  private val context: IEPluginContext,
  private val downloadService: DownloadService,
) {
  private val objectMapper
    get() = context.objectMapper

  fun download(url: String): LDJsonRecipe {
    val uriBuilder = URLUtils.cleanURL(url)

    val html = fetchHTML(uriBuilder)

    return processHTML(html, uriBuilder)
  }

  private fun fetchHTML(uriBuilder: URIBuilder): Document {
    val file =
      downloadService.downloadPage(uriBuilder, context.maxImageSize)
        ?: throw FNotFoundException(
          message = "The page could not be loaded!",
          code = ErrorCode.DOWNLOAD_FAILED,
        )

    try {
      return file.inputStream().use {
        Ksoup.parseInputStream(it, baseUri = uriBuilder.toString(), charsetName = null)
      }
    } finally {
      file.deleteIfExists()
    }
  }

  private fun processHTML(
    html: Document,
    uriBuilder: URIBuilder,
  ): LDJsonRecipe {
    // Extract all <script> tags containing ld+json data
    val jsonLdElements: Elements = html.select("script[type=application/ld+json]")

    // Loop through each script tag and check for Recipe objects
    for (jsonLdElement in jsonLdElements) {
      var json: String = jsonLdElement.html()

      json = json.stripHTMLTags()

      // Parse the JSON into a generic JsonNode first
      val rootNode =
        try {
          objectMapper.readTree(json)
        } catch (e: JacksonException) {
          // Another script might still contain the recipe
          Log.debug("Skipping invalid ld+json of $uriBuilder", e)
          continue
        }

      val recipeNode: JsonNode? = findRecipeNode(rootNode)

      if (recipeNode != null) {
        return objectMapper.treeToValue<LDJsonRecipe>(recipeNode).apply {
          this.url = uriBuilder.toString()
        }
      }
    }
    throw FNotFoundException(
      message = "The page contains no recipe!",
      code = ErrorCode.NO_RECIPES_FOUND,
    )
  }

  private fun findRecipeNode(node: JsonNode): JsonNode? {
    // Base case: Check if the current node is a Recipe node
    if (isRecipeNode(node)) {
      return node
    }

    // Recursive case: Check nested objects and arrays
    if (node.isObject) {
      // Check all fields of the object
      for (child in node) {
        val found = findRecipeNode(child)
        if (found != null) {
          return found
        }
      }
    } else if (node.isArray) {
      // Check each element in the array
      for (child in node) {
        val found = findRecipeNode(child)
        if (found != null) {
          return found
        }
      }
    }

    // Return null if no Recipe node is found
    return null
  }

  // Helper method to check if a JsonNode is a Recipe, "@type" is either a text or a list of texts
  private fun isRecipeNode(node: JsonNode): Boolean {
    val type = node.path("@type")
    val types = if (type.isArray) type.toList() else listOf(type)

    return types.any { it.isString && it.stringValue().equals("recipe", ignoreCase = true) }
  }
}
