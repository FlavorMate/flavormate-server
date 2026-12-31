/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.exceptions

import de.flavormate.configuration.jackson.CustomObjectMapper
import de.flavormate.configuration.properties.FlavorMateProperties
import de.flavormate.shared.services.InvalidLinkPageService
import de.flavormate.utils.URLUtils
import io.quarkus.arc.Arc
import io.quarkus.security.AuthenticationFailedException
import io.quarkus.vertx.http.runtime.CurrentVertxRequest
import io.vertx.core.http.HttpHeaders
import io.vertx.ext.web.Router
import io.vertx.ext.web.RoutingContext
import jakarta.enterprise.context.ApplicationScoped
import jakarta.enterprise.event.Observes
import jakarta.ws.rs.core.MediaType
import jakarta.ws.rs.core.Response

/**
 * Tokens that have expired or have a wrong signature are already rejected before the request
 * reaches an endpoint, so no exception mapper or response filter is asked.
 */
@ApplicationScoped
class EmptyErrorHandler(
  private val currentRequest: CurrentVertxRequest,
  private val flavorMateProperties: FlavorMateProperties,
  private val invalidLinkPageService: InvalidLinkPageService,
) {
  fun register(
    @Observes router: Router,
  ) {
    router.route().failureHandler { context ->
      if (context.failure() !is AuthenticationFailedException || context.response().ended()) {
        return@failureHandler context.next()
      }

      val status = Response.Status.UNAUTHORIZED
      val response =
        context.response().setStatusCode(status.statusCode).putHeader("WWW-Authenticate", "Bearer")

      val page = findPage(context, status)
      if (page != null) {
        response
          .putHeader(HttpHeaders.CONTENT_TYPE, InvalidLinkPageService.MEDIA_TYPE.toString())
          .end(page)
        return@failureHandler
      }

      val body =
        ExceptionDto.create(
          request = context.request().absoluteURI(),
          status = status,
          message = "A valid token is required",
        )

      response
        .putHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON)
        .end(CustomObjectMapper.instance.writeValueAsString(body))
    }
  }

  /** The language of the page comes from the request, whose scope is not active yet */
  private fun findPage(
    context: RoutingContext,
    status: Response.Status,
  ): String? {
    val scope = Arc.requireContainer().requestContext()
    val state = if (scope.isActive) null else scope.activate()

    try {
      currentRequest.current = context

      return invalidLinkPageService.findPage(
        URLUtils.removeServerPath(
          context.request().path().orEmpty(),
          flavorMateProperties.server().path(),
        ),
        status.statusCode,
        context.request().getHeader(HttpHeaders.ACCEPT),
      )
    } finally {
      if (state != null) scope.terminate()
    }
  }
}
