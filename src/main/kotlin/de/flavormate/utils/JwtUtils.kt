/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.utils

import de.flavormate.features.role.enums.RoleTypes
import de.flavormate.shared.extensions.mapToSet
import io.smallrye.jwt.build.Jwt
import java.security.MessageDigest
import java.time.Duration

object JwtUtils {
  /** The id of the session an access token was issued for */
  const val SESSION_CLAIM = "sid"

  fun generateToken(
    issuer: String,
    accountId: String,
    roles: Set<RoleTypes>,
    duration: Duration?,
    sessionId: String? = null,
  ): String {
    val tokenBuilder = Jwt.issuer(issuer).subject(accountId).groups(roles.mapToSet { it.name })

    duration?.also { tokenBuilder.expiresIn(it) }

    sessionId?.also { tokenBuilder.claim(SESSION_CLAIM, it) }

    return tokenBuilder.sign()
  }

  fun hashJWT(token: String): String =
    MessageDigest.getInstance("SHA-256").digest(token.toByteArray()).joinToString("") {
      "%02x".format(it)
    }
}
