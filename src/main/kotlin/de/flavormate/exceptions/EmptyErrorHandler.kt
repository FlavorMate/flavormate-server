/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.exceptions

import de.flavormate.configuration.jackson.CustomObjectMapper
import io.quarkus.security.AuthenticationFailedException
import io.vertx.core.http.HttpHeaders
import io.vertx.ext.web.Router
import jakarta.enterprise.context.ApplicationScoped
import jakarta.enterprise.event.Observes
import jakarta.ws.rs.core.MediaType
import jakarta.ws.rs.core.Response

/**
 * Tokens with a wrong signature are already rejected before the request reaches an endpoint, so no
 * exception mapper is asked.
 */
@ApplicationScoped
class EmptyErrorHandler {
  fun register(
    @Observes router: Router,
  ) {
    router.route().failureHandler { context ->
      if (context.failure() !is AuthenticationFailedException || context.response().ended()) {
        return@failureHandler context.next()
      }

      val status = Response.Status.UNAUTHORIZED
      val body =
        ExceptionDto.create(
          request = context.request().absoluteURI(),
          status = status,
          message = "A valid token is required",
        )

      context
        .response()
        .setStatusCode(status.statusCode)
        .putHeader("WWW-Authenticate", "Bearer")
        .putHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON)
        .end(CustomObjectMapper.instance.writeValueAsString(body))
    }
  }
}
