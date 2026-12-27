/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson

import de.flavormate.configuration.jackson.CustomObjectMapper
import de.flavormate.exceptions.FBadRequestException
import de.flavormate.extensions.importExport.models.IEPluginContext
import de.flavormate.extensions.importExport.plugins.ldJson.models.LDJsonRecipe
import de.flavormate.extensions.importExport.plugins.ldJson.services.importer.IEPluginLDJsonImporter
import de.flavormate.shared.services.DownloadService
import de.flavormate.shared.services.LanguageDetectorService
import io.quarkus.runtime.configuration.MemorySize
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock

class IEPluginLDJsonImporterTest {
  @Test
  fun `images that are too large do not stop the import`() {
    val mapper = CustomObjectMapper.ieInstance
    val downloadService =
      mock(DownloadService::class.java) { throw FBadRequestException("The file is too large!") }
    val importer =
      IEPluginLDJsonImporter(
        IEPluginContext(null, mapper, MemorySize.of(1)),
        mock(LanguageDetectorService::class.java),
        downloadService,
      )

    val draft =
      importer.import(
        mapper.readValue(
          """{"name": "Soup", "image": "https://example.org/soup.jpg"}""",
          LDJsonRecipe::class.java,
        ),
      )

    assertThat(draft.label).isEqualTo("Soup")
    assertThat(draft.files).isEmpty()
  }
}
