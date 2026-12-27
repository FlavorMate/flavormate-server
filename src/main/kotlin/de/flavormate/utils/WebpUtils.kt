/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.utils

import de.flavormate.exceptions.ErrorCode
import de.flavormate.exceptions.FBadRequestException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Path
import kotlin.io.path.inputStream

data class ImageSize(
  val width: Int,
  val height: Int,
)

/** Java cannot read WebP, and starting ImageMagick for every stored image would take too long. */
object WebpUtils {
  private const val HEADER_LENGTH = 30

  /** @see <a href="https://developers.google.com/speed/webp/docs/riff_container">The format</a> */
  fun readSize(file: Path): ImageSize {
    val bytes = file.inputStream().use { it.readNBytes(HEADER_LENGTH) }

    if (bytes.size < HEADER_LENGTH || bytes.text(0) != "RIFF" || bytes.text(8) != "WEBP") {
      throw FBadRequestException(
        message = "The file is not a WebP image!",
        code = ErrorCode.IMAGE_UNSUPPORTED,
      )
    }

    val header = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)

    return when (bytes.text(12)) {
      // Lossy
      "VP8 " -> {
        ImageSize(
          width = header.getShort(26).toInt() and 0x3FFF,
          height = header.getShort(28).toInt() and 0x3FFF,
        )
      }

      // Lossless
      "VP8L" -> {
        val bits = header.getInt(21)
        ImageSize(width = (bits and 0x3FFF) + 1, height = ((bits ushr 14) and 0x3FFF) + 1)
      }

      // With transparency, metadata or an animation
      "VP8X" -> {
        ImageSize(
          width = (header.getInt(24) and 0xFFFFFF) + 1,
          height = (header.getInt(26) ushr 8) + 1,
        )
      }

      else -> {
        throw FBadRequestException(
          message = "The file is not a WebP image!",
          code = ErrorCode.IMAGE_UNSUPPORTED,
        )
      }
    }
  }

  private fun ByteArray.text(start: Int) = String(this, start, 4, Charsets.US_ASCII)
}
