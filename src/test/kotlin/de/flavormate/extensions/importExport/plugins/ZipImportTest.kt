/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins

import de.flavormate.configuration.jackson.CustomObjectMapper
import de.flavormate.exceptions.FBadRequestException
import de.flavormate.extensions.importExport.models.IEPluginContext
import de.flavormate.extensions.importExport.models.inputSource.FileInputSource
import de.flavormate.extensions.importExport.plugins.flavormate.services.IEPluginFlavormate
import de.flavormate.extensions.importExport.plugins.nextcloudCookbook.services.IEPluginNextcloudCookbook
import de.flavormate.shared.services.DownloadService
import de.flavormate.shared.services.LanguageDetectorService
import io.quarkus.runtime.configuration.MemorySize
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.createDirectories
import kotlin.io.path.fileSize
import kotlin.io.path.outputStream
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.Mockito.mock

/** A small ZIP file can contain far more data than the server has space for */
class ZipImportTest {
  @TempDir lateinit var tempDir: Path

  private val workDirectory
    get() = tempDir.resolve("work").createDirectories()

  private val downloadService = mock(DownloadService::class.java)

  private val plugins =
    listOf(
        IEPluginFlavormate(downloadService),
        IEPluginNextcloudCookbook(LanguageDetectorService(), downloadService),
      )
      .associateBy { it.metadata.id }

  @ParameterizedTest
  @ValueSource(strings = ["flavormate", "nextcloud_cookbook"])
  fun `files may be larger than the upload limit when unpacked`(plugin: String) {
    val drafts = import(plugin, createZip(UPLOAD_LIMIT * 3 / 2))

    assertThat(drafts).hasSize(1)
  }

  @ParameterizedTest
  @ValueSource(strings = ["flavormate", "nextcloud_cookbook"])
  fun `files that are too large when unpacked are rejected`(plugin: String) {
    val zip = createZip(UPLOAD_LIMIT * 20)
    assertThat(zip.fileSize()).isLessThan(UPLOAD_LIMIT.toLong())

    assertThatThrownBy { import(plugin, zip) }.isInstanceOf(FBadRequestException::class.java)
    assertThat(unpackedSize()).isLessThanOrEqualTo(UPLOAD_LIMIT * 2L)
  }

  @ParameterizedTest
  @ValueSource(strings = ["flavormate", "nextcloud_cookbook"])
  fun `the limit applies to all files of an import together`(plugin: String) {
    val zips = Array(5) { createZip(UPLOAD_LIMIT) }

    assertThatThrownBy { import(plugin, *zips) }.isInstanceOf(FBadRequestException::class.java)
    assertThat(unpackedSize()).isLessThanOrEqualTo(UPLOAD_LIMIT * 2L)
  }

  private fun import(
    plugin: String,
    vararg zips: Path,
  ) =
    plugins
      .getValue(plugin)
      .import(
        zips.map { FileInputSource(it.toFile()) },
        workDirectory,
        IEPluginContext(
          null,
          CustomObjectMapper.ieInstance,
          MemorySize.of(UPLOAD_LIMIT.toLong()),
        ),
      )

  /** Contains a recipe that both plugins can read and an image of the given size */
  private fun createZip(imageSize: Int): Path {
    val zip = Files.createTempFile(tempDir, "recipes", ".zip")
    ZipOutputStream(zip.outputStream()).use {
      it.putNextEntry(ZipEntry("Soup/recipe.json"))
      it.write(RECIPE.toByteArray())
      it.putNextEntry(ZipEntry("Soup/full.jpg"))
      it.write(ByteArray(imageSize))
    }
    return zip
  }

  private fun unpackedSize(): Long =
    Files.walk(workDirectory).use { files ->
      files.filter(Files::isRegularFile).mapToLong(Files::size).sum()
    }

  companion object {
    private const val UPLOAD_LIMIT = 1_000_000

    private val RECIPE =
      """
      {
        "@context": "https://schema.org", "@type": "Recipe", "name": "Soup",
        "language": "en", "label": "Soup", "course": "MainDish", "diet": "Vegan",
        "cookTime": "PT0S", "prepTime": "PT0S", "restTime": "PT0S",
        "serving": { "amount": 1, "label": "portion" },
        "ingredientGroups": [], "instructionGroups": [], "categories": [], "tags": []
      }
      """
        .trimIndent()
  }
}
