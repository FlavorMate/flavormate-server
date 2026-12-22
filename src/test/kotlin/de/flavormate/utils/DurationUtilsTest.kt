/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.utils

import de.flavormate.shared.resourceBundles.AppMessages
import java.time.Duration
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

class DurationUtilsTest {
  private val messages =
    mock(AppMessages::class.java).also {
      `when`(it.recipe_durationDays()).thenReturn("d")
      `when`(it.recipe_durationHours()).thenReturn("h")
      `when`(it.recipe_durationMinutes()).thenReturn("min")
      `when`(it.recipe_durationSeconds()).thenReturn("s")
    }

  @Test
  fun `formats every part`() {
    val duration = Duration.ofDays(1).plusHours(2).plusMinutes(30).plusSeconds(5)

    assertThat(DurationUtils.beautify(duration, messages)).isEqualTo("01 d 02 h 30 min 05 s")
  }

  @Test
  fun `leaves out empty parts`() {
    assertThat(DurationUtils.beautify(Duration.ofMinutes(90), messages)).isEqualTo("01 h 30 min")
    assertThat(DurationUtils.beautify(Duration.ZERO, messages)).isEmpty()
  }

  @Test
  fun `adds nullable durations`() {
    val nothing: Duration? = null

    assertThat(nothing + Duration.ofMinutes(1)).isEqualTo(Duration.ofMinutes(1))
    assertThat(nothing + nothing).isEqualTo(Duration.ZERO)
  }
}
