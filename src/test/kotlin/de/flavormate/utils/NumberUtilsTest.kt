/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.utils

import java.util.Locale
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.within
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class NumberUtilsTest {
  @ParameterizedTest
  @CsvSource(
    "2.0, 2",
    "0.0, 0",
    "1.5, 1.50",
    "0.333, 0.33",
    "-1.5, ",
    "3000000000.0, 3000000000",
    "1.0E20, 100000000000000000000",
  )
  fun `beautify formats numbers independent of the system locale`(
    value: Double,
    expected: String?,
  ) {
    assertThat(value.beautify).isEqualTo(expected)
  }

  @Test
  fun `beautify can use the format of a language`() {
    assertThat(0.5.beautify(Locale.GERMAN)).isEqualTo("0,50")
    assertThat(2.0.beautify(Locale.GERMAN)).isEqualTo("2")
  }

  @ParameterizedTest
  @CsvSource("½, 0.5", "1½, 1.5", "1 ½, 1.5", "10¼, 10.25", "¾ cup, 0.75 cup", "2 cups, 2 cups")
  fun `replaces unicode fractions`(
    input: String,
    expected: String,
  ) {
    assertThat(NumberUtils.convertExtendedFractionString(input)).isEqualTo(expected)
  }

  @Test
  fun `replaces thirds`() {
    assertThat(NumberUtils.convertExtendedFractionString("2⅓").toDouble())
      .isCloseTo(2.3333, within(0.001))
  }

  @Test
  fun `tryParseDouble falls back to the default value`() {
    assertThat(NumberUtils.tryParseDouble("1.5", 0.0)).isEqualTo(1.5)
    assertThat(NumberUtils.tryParseDouble("abc", 7.0)).isEqualTo(7.0)
  }
}
