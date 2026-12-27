/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.shared.services

import de.flavormate.utils.NetworkUtils
import java.net.InetAddress
import java.net.UnknownHostException
import org.apache.hc.client5.http.DnsResolver

/**
 * Resolves only addresses of the internet, so that users cannot access the network of the server.
 *
 * The HTTP client asks it before every connection, also for redirects and hosts that are already an
 * address, and connects to exactly the returned addresses. Checking a url in advance would not be
 * enough, because its host could have another address a moment later.
 *
 * @param allowedHosts Hosts that may have an internal address.
 */
class PublicDnsResolver(
  allowedHosts: List<String>,
) : DnsResolver {
  private val allowedHosts = allowedHosts.map(::normalize)

  override fun resolve(host: String): Array<InetAddress> {
    val addresses = InetAddress.getAllByName(host)

    if (normalize(host) in allowedHosts) return addresses

    val publicAddresses = addresses.filter(NetworkUtils::isPublic)

    if (publicAddresses.isEmpty()) {
      throw UnknownHostException(
        "$host belongs to an internal network. Add it to FLAVORMATE_IMPORT_ALLOWED_HOSTS to allow it",
      )
    }

    return publicAddresses.toTypedArray()
  }

  override fun resolveCanonicalHostname(host: String): String = host

  private fun normalize(host: String) =
    host.trim().removeSurrounding("[", "]").trimEnd('.').lowercase()
}
