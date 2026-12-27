/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.utils

import de.flavormate.exceptions.FBadRequestException
import java.util.UUID
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatCode
import org.assertj.core.api.Assertions.assertThatThrownBy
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

  @ParameterizedTest
  @ValueSource(strings = ["Passw0r!", "ÄÖÜ aA1ß", "Aa1-Aa1-Aa1-"])
  fun `accepts secure passwords`(password: String) {
    assertThatCode { ValidatorUtils.requireSecurePassword(password) }.doesNotThrowAnyException()
  }

  @ParameterizedTest
  @ValueSource(
    strings =
      ["", "Aa1!", "Passw0r", "passw0rd!", "PASSW0RD!", "Password!", "Passw0rd", "Passw0rd_"],
  )
  fun `rejects insecure passwords`(password: String) {
    assertThatThrownBy { ValidatorUtils.requireSecurePassword(password) }
      .isInstanceOf(FBadRequestException::class.java)
  }

  @ParameterizedTest
  @ValueSource(
    strings =
      ["a@b.org", " anna@example.org ", "a.b+c_d%e-f@mail.example.org", "O'Neil@x.de", "me@nas"],
  )
  fun `accepts email addresses and trims them`(email: String) {
    assertThat(ValidatorUtils.requireEmail(email)).isEqualTo(email.trim())
  }

  @ParameterizedTest
  @ValueSource(
    strings =
      [
        "",
        " ",
        "example.org",
        "a@",
        "@b.org",
        "a b@example.org",
        "a@b@example.org",
        "a@-b.org",
        "a@b..org",
        "a@b.org\nBcc: c@d.org",
        "Anna <a@b.org>",
        "a@b.org,c@d.org",
      ],
  )
  fun `rejects everything that is not a single email address`(email: String) {
    assertThatThrownBy { ValidatorUtils.requireEmail(email) }
      .isInstanceOf(FBadRequestException::class.java)
  }
}
