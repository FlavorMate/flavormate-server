/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.utils

import java.net.InetAddress
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class NetworkUtilsTest {
  @ParameterizedTest
  @ValueSource(
    strings =
      [
        "0.0.0.0",
        "10.1.2.3",
        "100.64.0.1",
        "100.127.255.255",
        "127.0.0.1",
        "127.255.0.1",
        "169.254.169.254",
        "172.16.0.1",
        "172.31.255.255",
        "192.168.178.1",
        "224.0.0.1",
        "255.255.255.255",
        "::",
        "::1",
        "fc00::1",
        "fd12:3456::1",
        "fe80::1",
        "ff02::1",
        "2001:db8::1",
        // IPv4 addresses within IPv6
        "::ffff:127.0.0.1",
        "::ffff:192.168.0.1",
        "::127.0.0.1",
        "64:ff9b::10.0.0.1",
        "2002:7f00:1::",
      ],
  )
  fun `internal and reserved addresses are not public`(address: String) {
    assertThat(NetworkUtils.isPublic(InetAddress.getByName(address))).isFalse()
  }

  @ParameterizedTest
  @ValueSource(
    strings =
      [
        "1.1.1.1",
        "9.255.255.255",
        "11.0.0.0",
        "100.63.255.255",
        "100.128.0.0",
        "172.15.255.255",
        "172.32.0.0",
        "192.167.255.255",
        "192.169.0.0",
        "223.255.255.255",
        "2606:4700:4700::1111",
        "2a00:1450:4001::1",
        "::ffff:1.1.1.1",
        "64:ff9b::1.1.1.1",
      ],
  )
  fun `addresses of the internet are public`(address: String) {
    assertThat(NetworkUtils.isPublic(InetAddress.getByName(address))).isTrue()
  }
}
