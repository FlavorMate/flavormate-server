/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.shared.enums

import de.flavormate.utils.ImageSize
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class ImageResolutionTest {
  @ParameterizedTest
  @CsvSource(
    "4096, 3072, P3072, W3840, S3072",
    "900,  675,  P1024, W1280, S1024",
    // Exactly as large as one of the resolutions
    "640,  360,  P1024, W640,  S1024",
    // The height decides
    "300,  1000, P1024, W1920, S1024",
    "1,    1,    P16,   W160,  S32",
  )
  fun `images are not enlarged more than needed`(
    width: Int,
    height: Int,
    plane: ImageResolution,
    wide: ImageResolution,
    scaled: ImageResolution,
  ) {
    val size = ImageSize(width, height)
    val expected =
      mapOf(
        ImageResolution.planeResolutions to plane,
        ImageResolution.wideResolutions to wide,
        ImageResolution.scaledResolutions to scaled,
      )

    for ((all, largest) in expected) {
      assertThat(ImageResolution.neededFor(size, all))
        .isEqualTo(all.subList(0, all.indexOf(largest) + 1))
    }
  }
}
