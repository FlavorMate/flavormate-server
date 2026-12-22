/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.utils

import de.flavormate.exceptions.FBadRequestException
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource

class URLUtilsTest {
  @Test
  fun `cleanURL removes tracking parameters and keeps all others`() {
    val url = "https://example.org/page?id=1&utm_source=mail&utm_campaign=x&lang=de"

    assertThat(URLUtils.cleanURL(url).toString()).isEqualTo("https://example.org/page?id=1&lang=de")
  }

  @ParameterizedTest
  @ValueSource(
    strings = ["", "example.org", "ftp://example.org", "javascript:alert(1)", "https://"],
  )
  fun `cleanURL rejects everything but http urls with a host`(url: String) {
    assertThatThrownBy { URLUtils.cleanURL(url) }.isInstanceOf(FBadRequestException::class.java)
  }

  @ParameterizedTest
  @CsvSource(
    "/v3/share/token,     /,     /v3/share/token",
    "/v3/share/token,     '',    /v3/share/token",
    "/api/v3/share/token, /api,  /v3/share/token",
    "/api/v3/share/token, /api/, /v3/share/token",
    "/api/v3/share/token, api,   /v3/share/token",
    "/a/b/v3/share,       /a/b,  /v3/share",
    // Only complete path segments count as prefix
    "/apis/v3/share,      /api,  /apis/v3/share",
    // The prefix is only removed once
    "/api/api/v3,         /api,  /api/v3",
  )
  fun `removeServerPath only removes the configured prefix`(
    path: String,
    serverPath: String,
    expected: String,
  ) {
    assertThat(URLUtils.removeServerPath(path, serverPath)).isEqualTo(expected)
  }
}
