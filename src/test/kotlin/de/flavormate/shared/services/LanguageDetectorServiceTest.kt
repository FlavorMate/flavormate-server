/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.shared.services

import de.flavormate.shared.enums.Language
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class LanguageDetectorServiceTest {
  private val service = LanguageDetectorService()

  @Test
  fun `detects the supported languages`() {
    val german = "Den Ofen vorheizen und anschließend die Zwiebeln in kleine Würfel schneiden."
    val english = "Preheat the oven and then cut the onions into small cubes with a sharp knife."

    assertThat(service.getLanguage(german)).isEqualTo(Language.DE)
    assertThat(service.getLanguage(english)).isEqualTo(Language.EN)
  }

  @Test
  fun `returns null if there is nothing to detect`() {
    assertThat(service.getLanguage("")).isNull()
  }
}
