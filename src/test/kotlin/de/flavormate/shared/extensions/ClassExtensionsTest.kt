/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.shared.extensions

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class ClassExtensionsTest {
  @Test
  fun `mapToSet removes duplicates and returns null for empty collections`() {
    assertThat(listOf("a", "A").mapToSet { it.lowercase() }).containsExactly("a")
    assertThat(emptyList<String>().mapToSet { it }).isNull()
    assertThat(emptySet<String>().mapToSet { it }).isNull()
  }

  @Test
  fun `trimToNull returns null for blank strings`() {
    assertThat(" a ".trimToNull()).isEqualTo("a")
    assertThat("  ".trimToNull()).isNull()
    assertThat((null as String?).trimToNull()).isNull()
  }

  @ParameterizedTest
  @CsvSource("Vegan Cake, vegan-cake", "' Süße  Küche! ', süße-küche", "low-carb, low-carb")
  fun `toKebabCase normalizes labels`(
    input: String,
    expected: String,
  ) {
    assertThat(input.toKebabCase()).isEqualTo(expected)
  }

  @Test
  fun `stripHTMLTags keeps the text`() {
    assertThat("<p>Hello <b>World</b></p>".stripHTMLTags()).isEqualTo("Hello World")
  }
}
