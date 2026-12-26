/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson

import de.flavormate.configuration.jackson.CustomObjectMapper
import de.flavormate.extensions.importExport.models.IEPluginContext
import de.flavormate.extensions.importExport.plugins.ldJson.services.importer.IEPluginLDJsonDownloader
import de.flavormate.shared.services.DownloadService
import io.quarkus.runtime.configuration.MemorySize
import kotlin.io.path.createTempFile
import kotlin.io.path.writeText
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock

class LDJsonReferencesTest {
  private val image =
    """{"@type": "ImageObject", "@id": "#image", "url": "https://example.org/soup.jpg"}"""

  private val expected = listOf("https://example.org/soup.jpg")

  private fun imagesOf(vararg scripts: String): List<String> {
    val html = scripts.joinToString("") { """<script type="application/ld+json">$it</script>""" }
    val downloadService =
      mock(DownloadService::class.java) { createTempFile().apply { writeText(html) } }
    val context = IEPluginContext(null, CustomObjectMapper.ieInstance, MemorySize.of(1))

    return IEPluginLDJsonDownloader(context, downloadService)
      .download("https://example.org/soup")
      .images
  }

  @Test
  fun `images can be anywhere on the page`() {
    val recipe = """{"@type": "Recipe", "image": {"@id": "#image"}}"""
    val page = """{"@type": "WebPage", "primaryImageOfPage": {"@id": "#image"}}"""

    assertThat(imagesOf("""{"@graph": [$page, $recipe, $image]}""")).isEqualTo(expected)
    assertThat(imagesOf(recipe, image)).isEqualTo(expected)
    assertThat(imagesOf(image, recipe)).isEqualTo(expected)
  }

  @Test
  fun `lists can contain references and addresses`() {
    val recipe =
      """{"@type": "Recipe", "image": [{"@id": "#image"}, "https://example.org/bowl.jpg"]}"""

    assertThat(imagesOf(recipe, image)).isEqualTo(expected + "https://example.org/bowl.jpg")
  }

  @Test
  fun `references that lead nowhere or in a circle do not stop the import`() {
    assertThat(imagesOf("""{"@type": "Recipe", "image": {"@id": "#unknown"}}""")).isEmpty()
    assertThat(imagesOf("""{"@type": "Recipe", "@id": "#soup", "image": {"@id": "#soup"}}"""))
      .isEmpty()
  }
}
