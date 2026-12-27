/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.shared.services

import de.flavormate.shared.enums.Language
import java.util.stream.IntStream
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class LanguageDetectorServiceTest {
  private val service = LanguageDetectorService()

  private val german =
    "Den Ofen vorheizen und anschließend die Zwiebeln in kleine Würfel schneiden."

  private val english =
    "Preheat the oven and then cut the onions into small cubes with a sharp knife."

  @Test
  fun `detects the supported languages`() {
    assertThat(service.getLanguage(german)).isEqualTo(Language.DE)
    assertThat(service.getLanguage(english)).isEqualTo(Language.EN)
  }

  @Test
  fun `parallel requests do not affect each other`() {
    val results =
      IntStream.range(0, 2000)
        .parallel()
        .mapToObj { if (it % 2 == 0) service.getLanguage(german) else service.getLanguage(english) }
        .toList()

    assertThat(results.filterIndexed { index, _ -> index % 2 == 0 }).containsOnly(Language.DE)
    assertThat(results.filterIndexed { index, _ -> index % 2 == 1 }).containsOnly(Language.EN)
  }

  @Test
  fun `returns null if there is nothing to detect`() {
    assertThat(service.getLanguage("")).isNull()
  }
}
