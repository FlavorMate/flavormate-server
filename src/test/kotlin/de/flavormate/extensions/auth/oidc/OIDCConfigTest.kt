/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.auth.oidc

import de.flavormate.configuration.properties.FlavorMateProperties
import de.flavormate.extensions.auth.oidc.config.OIDCConfig
import de.flavormate.extensions.auth.oidc.dao.models.OIDCProviderEntity
import de.flavormate.extensions.auth.oidc.dto.models.OIDCConfigWrapper
import de.flavormate.extensions.auth.oidc.repositories.OIDCProviderRepository
import de.flavormate.testing.TestImages
import java.nio.file.Path
import kotlin.io.path.createParentDirectories
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.Mockito.RETURNS_DEEP_STUBS
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

class OIDCConfigTest {
  @TempDir lateinit var providers: Path

  @ParameterizedTest
  @ValueSource(strings = ["a.png", "icons/a.png"])
  fun `icons can be in a subfolder`(iconPath: String) {
    TestImages.create().copyTo(providers.resolve(iconPath).createParentDirectories().toFile())
    val properties = mock(FlavorMateProperties::class.java, RETURNS_DEEP_STUBS)
    `when`(properties.paths().providers()).thenReturn(providers.toString())
    val provider = OIDCProviderEntity.create(issuer = "issuer", clientId = "client")
    val repository = mock(OIDCProviderRepository::class.java)
    `when`(repository.findByIssuerAndClientId("issuer", "client")).thenReturn(provider)

    OIDCConfig(properties, repository).upsertOIDCProviders(listOf(createWrapper(iconPath)))

    // The signature of WebP files
    assertThat(provider.icon!!.decodeToString(0, 4)).isEqualTo("RIFF")
  }

  private fun createWrapper(iconPath: String) =
    OIDCConfigWrapper(
      issuer = "issuer",
      clientId = "client",
      clientSecret = null,
      label = "Provider",
      iconPath = iconPath,
      overrideRedirectUri = false,
      urlTokenEndpoint = "https://example.org/token",
      urlDiscoveryEndpoint = "https://example.org/.well-known/openid-configuration",
    )
}
