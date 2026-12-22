/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.utils

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class JwtUtilsTest {
  @Test
  fun `hashJWT returns the hex encoded sha256 hash`() {
    assertThat(JwtUtils.hashJWT("abc"))
      .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")
  }
}
