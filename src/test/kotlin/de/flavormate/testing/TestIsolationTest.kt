/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.testing

import de.flavormate.configuration.properties.FlavorMateProperties
import io.quarkus.test.junit.QuarkusTest
import jakarta.inject.Inject
import java.nio.file.Path
import org.assertj.core.api.Assertions.assertThat
import org.eclipse.microprofile.config.ConfigProvider
import org.junit.jupiter.api.Test

/** Guards against tests touching the data of a locally configured instance. */
@QuarkusTest
class TestIsolationTest {
  @Inject lateinit var properties: FlavorMateProperties

  @Test
  fun `uses temporary folders`() {
    val tempFolder = Path.of(System.getProperty("java.io.tmpdir"))

    assertThat(Path.of(properties.paths().files())).startsWith(tempFolder)
    assertThat(Path.of(properties.paths().providers())).startsWith(tempFolder)
  }

  @Test
  fun `does not load a local env file`() {
    val sources = ConfigProvider.getConfig().configSources.map { it.name }

    assertThat(sources).noneMatch { it.contains(".env") }
  }

  @Test
  fun `does not configure external oidc providers`() {
    assertThat(properties.auth().oidc()).isEmpty()
  }
}
