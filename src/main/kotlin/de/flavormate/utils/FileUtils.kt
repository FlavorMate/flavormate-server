/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.utils

import jakarta.ws.rs.core.StreamingOutput
import java.io.IOException
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists

object FileUtils {
  private const val MAX_LABEL_LENGTH = 60

  /**
   * Creates a file name without extension from the label of a recipe.
   *
   * Labels can contain any text. Characters with a special meaning in paths are replaced, so that
   * the file can't end up in another folder, and long labels are cut, as file systems allow only
   * 255 bytes.
   */
  fun createExportName(
    label: String,
    id: String,
  ): String {
    val name =
      label.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").take(MAX_LABEL_LENGTH).trimEnd {
        it.isHighSurrogate()
      }

    return "$name - ($id)"
  }

  fun streamFile(file: Path): StreamingOutput {
    if (!file.exists()) throw IOException("File not found")

    return StreamingOutput { output: OutputStream? ->
      Files.newInputStream(file).use { `in` ->
        val buffer = ByteArray(8192) // 8KB buffer
        var bytesRead: Int
        while ((`in`.read(buffer).also { bytesRead = it }) != -1) {
          output!!.write(buffer, 0, bytesRead)
        }
        output!!.flush()
      }
    }
  }
}
