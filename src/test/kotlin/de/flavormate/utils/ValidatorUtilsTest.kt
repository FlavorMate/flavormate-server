/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.utils

import java.util.UUID
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.NullSource
import org.junit.jupiter.params.provider.ValueSource

class ValidatorUtilsTest {
  @Test
  fun `accepts uuids`() {
    assertThat(ValidatorUtils.validateUUID4(UUID.randomUUID().toString())).isTrue()
  }

  @ParameterizedTest
  @ValueSource(strings = ["", "1", "../../etc/passwd", "zzzzzzzz-zzzz-zzzz-zzzz-zzzzzzzzzzzz"])
  fun `rejects everything that is not a uuid`(value: String) {
    assertThat(ValidatorUtils.validateUUID4(value)).isFalse()
  }

  @Test
  fun `accepts the user agent of the app`() {
    assertThat(ValidatorUtils.validateUserAgent("FlavorMate/3.0.0 (iPhone 14; iOS 15.4.1)"))
      .isTrue()
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = ["", " ", "Mozilla/5.0 (X11; Linux)", "FlavorMate/3 (iPhone; iOS)"])
  fun `rejects other user agents`(value: String?) {
    assertThat(ValidatorUtils.validateUserAgent(value)).isFalse()
  }

  @Test
  fun `rejects user agents that are too long`() {
    val device = "x".repeat(255)

    assertThat(ValidatorUtils.validateUserAgent("FlavorMate/3.0.0 ($device; iOS)")).isFalse()
  }
}
