/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.utils

import de.flavormate.exceptions.FBadRequestException
import java.nio.file.Path
import kotlin.io.path.writeText
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource

/** Needs `magick` */
class WebpUtilsTest {
  @TempDir lateinit var folder: Path

  @ParameterizedTest
  @CsvSource(
    // The three kinds of files
    "1234, 567,  red,       false",
    "1234, 567,  red,       true",
    "1234, 567,  #ff000080, false",
    "1,    1,    red,       false",
    "1,    1,    red,       true",
    "4096, 4096, red,       false",
    "4096, 4096, red,       true",
    "4096, 3,    #ff000080, false",
  )
  fun `the size is read from the header`(
    width: Int,
    height: Int,
    color: String,
    lossless: Boolean,
  ) {
    val file = folder.resolve("image.webp")
    val size = "${width}x$height"
    val exitCode =
      ProcessBuilder(
          "magick -size $size xc:$color -define webp:lossless=$lossless $file".split(" "),
        )
        .start()
        .waitFor()
    assertThat(exitCode).isZero()

    assertThat(WebpUtils.readSize(file)).isEqualTo(ImageSize(width, height))
  }

  @ParameterizedTest
  @ValueSource(strings = ["", "not an image", "RIFF, but something completely different"])
  fun `other files are rejected`(content: String) {
    val file = folder.resolve("image.webp").apply { writeText(content) }

    assertThatThrownBy { WebpUtils.readSize(file) }.isInstanceOf(FBadRequestException::class.java)
  }
}
