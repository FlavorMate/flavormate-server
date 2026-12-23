/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.flavormate.services

import de.flavormate.exceptions.ErrorCode
import de.flavormate.exceptions.FBadRequestException
import de.flavormate.exceptions.FInternalErrorException
import de.flavormate.extensions.importExport.interfaces.IEPlugin
import de.flavormate.extensions.importExport.models.IEPluginContext
import de.flavormate.extensions.importExport.models.IEPluginMetadata
import de.flavormate.extensions.importExport.models.ieRecipe.IERecipe
import de.flavormate.extensions.importExport.models.ieRecipeDraft.IERecipeDraft
import de.flavormate.extensions.importExport.models.inputSource.FileInputSource
import de.flavormate.extensions.importExport.models.inputSource.IEImportType
import de.flavormate.extensions.importExport.models.inputSource.IEInputSource
import de.flavormate.extensions.importExport.models.inputSource.UrlInputSource
import de.flavormate.extensions.importExport.plugins.flavormate.models.IEFlavorMateRecipe
import de.flavormate.extensions.importExport.plugins.flavormate.services.exporter.IEFlavorMateExporter
import de.flavormate.extensions.importExport.plugins.flavormate.services.importer.IEPluginFlavorMateDownloader
import de.flavormate.extensions.importExport.plugins.flavormate.services.importer.IEPluginFlavorMateImporter
import de.flavormate.extensions.importExport.utils.ExportUtils
import de.flavormate.shared.enums.Language
import de.flavormate.shared.services.DownloadService
import de.flavormate.utils.ZipUtils
import jakarta.enterprise.context.ApplicationScoped
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.*
import kotlin.streams.asSequence

@ApplicationScoped
class IEPluginFlavormate(
  private val downloadService: DownloadService,
) : IEPlugin {
  override val metadata =
    IEPluginMetadata(
      id = "flavormate",
      name = mapOf(Language.EN to "FlavorMate Plugin", Language.DE to "FlavorMate Plugin"),
      version = "1.0.0",
      author = "FlavorMate",
      import = listOf(IEImportType.FileImport, IEImportType.UrlImport),
      importMimeTypes = listOf("application/zip"),
      importExtensions = listOf("zip"),
      importShortDescription =
        mapOf(
          Language.EN to "Import FlavorMate Backups",
          Language.DE to "FlavorMate Sicherungen importieren",
        ),
      importLongDescription =
        mapOf(
          Language.EN to "Import FlavorMate backups from files or URLs.",
          Language.DE to "FlavorMate Sicherungen aus Dateien oder URLs importieren.",
        ),
      export = true,
      exportShortDescription =
        mapOf(
          Language.EN to "Create FlavorMate backups",
          Language.DE to "FlavorMate Sicherungen erstellen",
        ),
      exportLongDescription =
        mapOf(
          Language.EN to "Export recipes by creating FlavorMate backups",
          Language.DE to "Rezepte als FlavorMate Sicherung exportieren.",
        ),
    )

  override fun import(
    inputs: List<IEInputSource>,
    workDirectory: Path,
    context: IEPluginContext,
  ): List<IERecipeDraft> {
    val downloader = IEPluginFlavorMateDownloader(context, downloadService)

    return inputs.flatMap { input ->
      if (metadata.import.none { it.isImportSupported(input) }) {
        throw FBadRequestException(
          message = "Unsupported import type ${input::class.simpleName} for ${metadata.name}",
        )
      }
      val zipFile =
        when (input) {
          is FileInputSource -> {
            input.file.toPath()
          }

          is UrlInputSource -> {
            downloader.download(input.name)
              ?: throw FInternalErrorException(
                "Download failed for ${input.name}",
                code = ErrorCode.DOWNLOAD_FAILED,
              )
          }
        }

      handleZipFile(zipFile, workDirectory, context)
    }
  }

  private fun handleZipFile(
    zipFile: Path,
    workDirectory: Path,
    context: IEPluginContext,
  ): List<IERecipeDraft> {
    val importer = IEPluginFlavorMateImporter()

    // Every file needs its own folder, otherwise the recipes of the previous files are found again
    val zipContent = Files.createTempDirectory(workDirectory, "extracted")

    ZipUtils.unzipDir(zipFile, zipContent, context.unzipLimit)

    val rootDirectory =
      Files.find(
          zipContent,
          3,
          { path, attrs ->
            attrs.isRegularFile && path.name.equals("recipe.json", ignoreCase = true)
          },
        )
        .use { stream ->
          stream.asSequence().firstOrNull()?.parent?.parent
        }
        ?: throw FBadRequestException(
          "No recipes found in zip file",
          code = ErrorCode.NO_RECIPES_FOUND,
        )

    if (!rootDirectory.normalize().startsWith(zipContent.normalize())) {
      throw FBadRequestException("Invalid zip file structure: path traversal detected")
    }

    val recipeFolders = rootDirectory.listDirectoryEntries()

    return recipeFolders.mapNotNull { recipeFolder ->
      val imageFolder = recipeFolder.resolve("files")
      val imageFiles =
        imageFolder
          .takeIf { it.exists() && it.isDirectory() }
          ?.listDirectoryEntries()
          ?.filter { it.exists() }
          ?.map { it.toFile() }
          // By number, so that 2.jpg comes before 10.jpg
          ?.sortedWith(
            compareBy({ it.nameWithoutExtension.toIntOrNull() ?: Int.MAX_VALUE }, { it.name }),
          )

      val recipeFile = recipeFolder.resolve("recipe.json")

      if (!recipeFile.exists()) return@mapNotNull null

      val recipe =
        context.objectMapper.readValue(recipeFile.toFile(), IEFlavorMateRecipe::class.java)

      importer.import(recipe, imageFiles)
    }
  }

  /**
   * Creates a .zip file containing the exported recipes.
   *
   * export.zip
   * - Recipe 1/
   * - - recipe.json
   * - - files/
   * - - - 001.webp
   * - - - 002.webp
   */
  override fun export(
    inputs: List<IERecipe>,
    workDirectory: Path,
    context: IEPluginContext,
  ): Path {
    val exporter = IEFlavorMateExporter()

    return ExportUtils.createZip(inputs, workDirectory) { input, recipeFolder ->
      recipeFolder.createDirectories()

      // The names keep the order of the images
      val imageNames =
        input.files
          .mapIndexed { index, image ->
            image to "${(index + 1).toString().padStart(3, '0')}.${image.extension}"
          }
          .toMap()

      val recipe = exporter.export(input).copy(cover = imageNames[input.cover])
      context.objectMapper.writeValue(recipeFolder.resolve("recipe.json").toFile(), recipe)

      for ((image, name) in imageNames) {
        val imageFile = recipeFolder.resolve("files").resolve(name)

        image.copyTo(imageFile.createParentDirectories().toFile())
      }
    }
  }
}
