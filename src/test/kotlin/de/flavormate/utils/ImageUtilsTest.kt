/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.utils

import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.nio.file.Path
import java.util.HexFormat
import javax.imageio.ImageIO
import kotlin.io.path.writeBytes
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

/** Needs `magick`. Java cannot read WebP, so the results are written as PNG */
class ImageUtilsTest {
  @TempDir lateinit var folder: Path

  private val output
    get() = folder.resolve("output.png")

  @Test
  fun `scaled images are turned the right way up`() {
    ImageUtils.scaleMagick(createRotatedPhoto(), output, "2000x2000")

    val image = ImageIO.read(output.toFile())
    assertThat(image.width to image.height).isEqualTo(48 to 64)
    assertThat(image.isRed(24, 8)).isTrue()
    assertThat(image.isRed(24, 56)).isFalse()
  }

  @Test
  fun `images with a background are turned the right way up`() {
    ImageUtils.resizeMagick(createRotatedPhoto(), output, "64x64")

    val image = ImageIO.read(output.toFile())
    assertThat(image.width to image.height).isEqualTo(64 to 64)
    assertThat(image.isRed(32, 8)).isTrue()
    assertThat(image.isRed(32, 56)).isFalse()
    // The background to the left of the photo
    assertThat(image.isRed(2, 4)).isTrue()
    assertThat(image.isRed(2, 60)).isFalse()
  }

  /**
   * A phone held upright stores the photo lying on its side, and how to turn it in the Exif data.
   * Turned correctly, the upper half of this one is red and the lower half is blue.
   */
  private fun createRotatedPhoto(): Path {
    val image = BufferedImage(64, 48, BufferedImage.TYPE_INT_RGB)
    image.createGraphics().apply {
      paint = Color.RED
      fillRect(0, 0, 32, 48)
      paint = Color.BLUE
      fillRect(32, 0, 32, 48)
      dispose()
    }
    val jpeg = ByteArrayOutputStream().also { ImageIO.write(image, "jpeg", it) }.toByteArray()

    // The Exif data follows the first two bytes, which mark the start of the file
    return folder.resolve("photo.jpg").apply {
      writeBytes(jpeg.copyOfRange(0, 2) + ROTATED_BY_90_DEGREES + jpeg.copyOfRange(2, jpeg.size))
    }
  }

  private fun BufferedImage.isRed(
    x: Int,
    y: Int,
  ) = Color(getRGB(x, y)).let { it.red > it.blue }

  companion object {
    /** An Exif segment that contains only the orientation (0x0112) with the value 6 */
    private val ROTATED_BY_90_DEGREES =
      HexFormat.of()
        .parseHex("ffe100224578696600004d4d002a00000008000101120003000000010006000000000000")
  }
}
