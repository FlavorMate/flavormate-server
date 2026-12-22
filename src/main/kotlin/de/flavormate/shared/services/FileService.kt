/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.shared.services

import de.flavormate.configuration.properties.FlavorMateProperties
import de.flavormate.exceptions.FNotFoundException
import de.flavormate.shared.enums.FilePath
import jakarta.enterprise.context.ApplicationScoped
import jakarta.ws.rs.core.StreamingOutput
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import org.apache.commons.io.FileUtils

/**
 * Reads and writes the files that belong to database entries, such as images.
 *
 * Every entry has its own folder: `<files>/<prefix>/<id[0..2]>/<id[2..4]>/<id>/`. The two levels in
 * between keep the number of folders per directory small. [de.flavormate.core.cron.FileCron]
 * deletes folders whose ID is not in the database.
 */
@ApplicationScoped
class FileService(
  private val flavorMateProperties: FlavorMateProperties,
) {
  private val path
    get() = flavorMateProperties.paths().files()

  fun rootPath(prefix: FilePath): Path = Paths.get(path).resolve(prefix.path)

  fun createPath(
    prefix: FilePath,
    uuid: String,
  ): Path = readPath(prefix, uuid).also { it.createDirectories() }

  fun readPath(
    prefix: FilePath,
    uuid: String,
  ): Path =
    rootPath(prefix).resolve(uuid.substring(0, 2)).resolve(uuid.substring(2, 4)).resolve(uuid)

  fun streamFile(
    prefix: FilePath,
    uuid: String,
    fileName: Path,
  ): StreamingOutput {
    val file = readPath(prefix, uuid).resolve(fileName)

    if (!file.exists()) throw FNotFoundException(message = "File not found")

    return de.flavormate.utils.FileUtils.streamFile(file)
  }

  fun deleteFolder(
    prefix: FilePath,
    uuid: String,
  ) {
    val folder = readPath(prefix, uuid)
    if (folder.exists()) {
      folder.toFile().deleteRecursively()
    }
  }

  fun copyFolder(
    oldPrefix: FilePath,
    oldUuid: String,
    newPrefix: FilePath,
    newUuid: String,
  ) {
    val oldPath = readPath(oldPrefix, oldUuid)
    val newPath = createPath(newPrefix, newUuid)

    // Without the dates of the original, FileCron would otherwise delete the copy as an old folder
    FileUtils.copyDirectory(oldPath.toFile(), newPath.toFile(), false)
  }
}
