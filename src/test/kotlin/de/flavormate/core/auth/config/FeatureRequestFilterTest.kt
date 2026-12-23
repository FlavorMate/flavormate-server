/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.core.auth.config

import de.flavormate.configuration.properties.FlavorMateProperties
import de.flavormate.configuration.properties.features.FeatureProperties
import de.flavormate.core.features.enums.FeatureType
import jakarta.ws.rs.container.ContainerRequestContext
import jakarta.ws.rs.core.Response
import java.net.URI
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.mockito.Answers
import org.mockito.ArgumentCaptor
import org.mockito.Mockito.atLeast
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`

class FeatureRequestFilterTest {
  @ParameterizedTest
  @CsvSource(
    "Bring,        /v3/bring/id",
    "Ratings,      /v3/ratings/id",
    "Recovery,     /v3/recovery/password/reset",
    "Registration, /v3/registration/",
    "Share,        /v3/share/id",
    "Story,        /v3/stories",
    "Story,        /v3/story-drafts",
    "Import,       /v3/import-export/import",
    "Export,       /v3/import-export/export",
  )
  fun `blocks a feature only if it is disabled`(
    feature: FeatureType,
    path: String,
  ) {
    val allOthers = FeatureType.entries.toSet() - feature

    for (serverPath in listOf("/", "/api")) {
      val requestPath = serverPath.removeSuffix("/") + path

      assertThat(statusOf(requestPath, serverPath, enabled = allOthers)).isEqualTo(404)
      assertThat(statusOf(requestPath, serverPath, enabled = setOf(feature))).isNull()
    }
  }

  @Test
  fun `never blocks other paths`() {
    assertThat(statusOf("/v3/recipes", "/", enabled = emptySet())).isNull()
    assertThat(statusOf("/v3/auth/login", "/", enabled = emptySet())).isNull()
  }

  /** Returns the status the request was aborted with, or null if it was let through */
  private fun statusOf(
    path: String,
    serverPath: String,
    enabled: Set<FeatureType>,
  ): Int? {
    val properties = mock(FlavorMateProperties::class.java, Answers.RETURNS_DEEP_STUBS)
    `when`(properties.server().path()).thenReturn(serverPath)
    `when`(properties.features())
      .thenReturn(
        FeatureType.entries.associateWith { type ->
          object : FeatureProperties {
            override fun enabled() = type in enabled
          }
        },
      )

    val context = mock(ContainerRequestContext::class.java, Answers.RETURNS_DEEP_STUBS)
    `when`(context.uriInfo.requestUri).thenReturn(URI.create("http://localhost$path"))

    FeatureRequestFilter(properties).filter(context)

    val response = ArgumentCaptor.forClass(Response::class.java)
    verify(context, atLeast(0)).abortWith(response.capture())
    return response.allValues.singleOrNull()?.status
  }
}
