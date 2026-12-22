/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.core.auth.config

import io.quarkus.security.identity.AuthenticationRequestContext
import io.quarkus.security.identity.SecurityIdentity
import io.quarkus.security.identity.SecurityIdentityAugmentor
import io.quarkus.security.runtime.QuarkusSecurityIdentity
import io.smallrye.mutiny.Uni
import jakarta.enterprise.context.ApplicationScoped
import org.eclipse.microprofile.config.inject.ConfigProperty
import org.eclipse.microprofile.jwt.JsonWebToken

/**
 * Tells Quarkus when a token expires, so that it closes WebSockets which were opened with it. The
 * OIDC extension does this for its tokens, SmallRye JWT does not.
 */
@ApplicationScoped
class TokenExpirationAugmentor(
  @param:ConfigProperty(name = "mp.jwt.verify.clock.skew", defaultValue = "60")
  private val clockSkew: Long,
) : SecurityIdentityAugmentor {
  override fun augment(
    identity: SecurityIdentity,
    context: AuthenticationRequestContext,
  ): Uni<SecurityIdentity> {
    val token = identity.principal as? JsonWebToken

    // Zero if the token never expires
    if (token == null || token.expirationTime == 0L || EXPIRE_TIME in identity.attributes) {
      return Uni.createFrom().item(identity)
    }

    // An expired token is still accepted during the clock skew, and the time must not be in the
    // past
    return Uni.createFrom()
      .item(
        QuarkusSecurityIdentity.builder(identity)
          .addAttribute(EXPIRE_TIME, token.expirationTime + clockSkew + 1)
          .build(),
      )
  }

  private companion object {
    const val EXPIRE_TIME = "quarkus.identity.expire-time"
  }
}
