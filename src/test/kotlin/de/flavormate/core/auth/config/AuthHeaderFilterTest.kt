/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.core.auth.config

import de.flavormate.configuration.properties.FlavorMateProperties
import io.vertx.core.Handler
import io.vertx.core.MultiMap
import io.vertx.core.http.HttpServerRequest
import io.vertx.ext.web.Route
import io.vertx.ext.web.Router
import io.vertx.ext.web.RoutingContext
import jakarta.ws.rs.core.HttpHeaders
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.Answers
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`

class AuthHeaderFilterTest {
  @ParameterizedTest
  @ValueSource(
    strings =
      [
        "/v3/bring/TOKEN/recipe-id",
        "/v3/recovery/password/reset/TOKEN",
        "/v3/registration/verify/TOKEN",
        "/v3/share/TOKEN/recipe-id/web",
      ],
  )
  fun `uses the token of public links as bearer token`(path: String) {
    assertThat(authorizationOf(path)).isEqualTo("Bearer TOKEN")
    assertThat(authorizationOf("/api$path", serverPath = "/api")).isEqualTo("Bearer TOKEN")
  }

  @Test
  fun `keeps an existing header`() {
    assertThat(authorizationOf("/v3/share/TOKEN/recipe-id/web", header = "Bearer own"))
      .isEqualTo("Bearer own")
  }

  @ParameterizedTest
  @ValueSource(strings = ["/v3/recipes/TOKEN", "/v3/recovery/password/reset", "/v3/share", "/"])
  fun `does not add a header to other requests`(path: String) {
    assertThat(authorizationOf(path)).isNull()
  }

  /** Sends a request through the filter and returns its authorization header afterwards */
  private fun authorizationOf(
    path: String,
    serverPath: String = "/",
    header: String? = null,
  ): String? {
    val properties = mock(FlavorMateProperties::class.java, Answers.RETURNS_DEEP_STUBS)
    `when`(properties.server().path()).thenReturn(serverPath)

    lateinit var handler: Handler<RoutingContext>
    val route = mock(Route::class.java)
    `when`(route.order(anyInt())).thenReturn(route)
    `when`(route.handler(any())).thenAnswer {
      handler = it.getArgument(0)
      route
    }
    val router = mock(Router::class.java)
    `when`(router.route()).thenReturn(route)

    val headers = MultiMap.caseInsensitiveMultiMap()
    header?.let { headers.add(HttpHeaders.AUTHORIZATION, it) }
    val request = mock(HttpServerRequest::class.java)
    `when`(request.path()).thenReturn(path)
    `when`(request.headers()).thenReturn(headers)
    `when`(request.getHeader(HttpHeaders.AUTHORIZATION)).thenReturn(header)
    val context = mock(RoutingContext::class.java)
    `when`(context.request()).thenReturn(request)

    AuthHeaderFilter(properties).setupFilter(router)
    handler.handle(context)

    verify(context).next()
    return headers.get(HttpHeaders.AUTHORIZATION)
  }
}
