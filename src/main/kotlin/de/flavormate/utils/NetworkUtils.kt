/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.utils

import java.net.Inet4Address
import java.net.InetAddress

object NetworkUtils {
  /**
   * Checks whether an address belongs to the internet, and not to this server, its network or a
   * range reserved for special purposes.
   *
   * See the [IPv4](https://www.iana.org/assignments/iana-ipv4-special-registry) and
   * [IPv6](https://www.iana.org/assignments/iana-ipv6-special-registry) registries.
   */
  fun isPublic(address: InetAddress): Boolean {
    val bytes = address.address

    if (address is Inet4Address) return isPublicIPv4(bytes)

    return when {
      // Addresses that contain an IPv4 address: NAT64 and 6to4
      IPV6_NAT64.contains(bytes) -> isPublicIPv4(bytes.copyOfRange(12, 16))

      IPV6_6TO4.contains(bytes) -> isPublicIPv4(bytes.copyOfRange(2, 6))

      else -> IPV6_GLOBAL.contains(bytes) && IPV6_RESERVED.none { it.contains(bytes) }
    }
  }

  private fun isPublicIPv4(bytes: ByteArray) = IPV4_RESERVED.none { it.contains(bytes) }

  private class Range(
    range: String,
  ) {
    private val prefix = InetAddress.getByName(range.substringBefore("/")).address

    private val length = range.substringAfter("/").toInt()

    fun contains(address: ByteArray): Boolean =
      address.size == prefix.size && (0 until length).all { bit(address, it) == bit(prefix, it) }

    private fun bit(
      bytes: ByteArray,
      index: Int,
    ) = (bytes[index / 8].toInt() shr (7 - index % 8)) and 1
  }

  private val IPV4_RESERVED =
    listOf(
        "0.0.0.0/8",
        "10.0.0.0/8",
        "100.64.0.0/10",
        "127.0.0.0/8",
        "169.254.0.0/16",
        "172.16.0.0/12",
        "192.0.0.0/24",
        "192.0.2.0/24",
        "192.168.0.0/16",
        "198.18.0.0/15",
        "198.51.100.0/24",
        "203.0.113.0/24",
        "224.0.0.0/4",
        "240.0.0.0/4",
      )
      .map(::Range)

  /** All others are private, link-local, multicast or not assigned */
  private val IPV6_GLOBAL = Range("2000::/3")

  private val IPV6_RESERVED = listOf("2001::/23", "2001:db8::/32", "3fff::/20").map(::Range)

  private val IPV6_NAT64 = Range("64:ff9b::/96")

  private val IPV6_6TO4 = Range("2002::/16")
}
