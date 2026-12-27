/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.utils

import de.flavormate.exceptions.FInternalErrorException
import de.flavormate.extensions.importExport.models.ieRecipe.IERecipe
import de.flavormate.utils.FileUtils
import de.flavormate.utils.ZipUtils
import io.quarkus.logging.Log
import java.nio.file.Path
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText

object ExportUtils {
  const val ERROR_FILE = "errors.txt"

  /**
   * Creates a ZIP file with one file or folder for each recipe.
   *
   * A recipe that cannot be exported does not stop the others. It is named in [ERROR_FILE], so that
   * nobody relies on an incomplete backup.
   *
   * @param extension added to the name of the recipe, empty for folders
   * @param export writes a recipe to the given path, which does not exist yet
   */
  fun createZip(
    inputs: List<IERecipe>,
    workDirectory: Path,
    extension: String = "",
    export: (input: IERecipe, target: Path) -> Unit,
  ): Path {
    val content = workDirectory.resolve("zipContent").createDirectories()

    val failed = inputs.filterNot { input ->
      val target = content.resolve(FileUtils.createExportName(input.label, input.id) + extension)

      runCatching { export(input, target) }
        .onFailure {
          Log.error("Failed to export recipe ${input.id}", it)
          target.toFile().deleteRecursively()
        }
        .isSuccess
    }

    if (failed.isNotEmpty()) {
      if (failed.size == inputs.size) {
        throw FInternalErrorException(message = "The recipes could not be exported!")
      }

      val names = failed.joinToString("\n") { "- ${it.label} (${it.id})" }
      content.resolve(ERROR_FILE).writeText("These recipes could not be exported:\n\n$names\n")
    }

    val time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"))
    val zipFile = workDirectory.resolve("Export $time.zip")

    ZipUtils.zipFile(sourceDir = content, zipFile = zipFile)

    return zipFile
  }
}
