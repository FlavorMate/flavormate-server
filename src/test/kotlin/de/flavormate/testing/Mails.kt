/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.testing

import de.flavormate.testing.IsolatedEnvironmentResource.Companion.SERVER_URL
import io.quarkus.mailer.MockMailbox

/** Returns the path of the only link to the server in the only mail sent to [email] */
fun MockMailbox.linkSentTo(email: String): String {
  val html = getMailsSentTo(email).single().html

  return Regex("href=\"${Regex.escape(SERVER_URL)}(/s/[^\"]+)\"")
    .findAll(html)
    .map { it.groupValues[1] }
    .distinct()
    .single()
}
