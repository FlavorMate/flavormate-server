/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.testing

import io.quarkus.test.common.DevServicesContext
import io.quarkus.test.common.QuarkusTestResourceLifecycleManager
import io.quarkus.test.common.TestResourceScope
import io.quarkus.test.common.WithTestResource
import java.nio.file.Files
import java.nio.file.Path
import java.security.Key
import java.security.KeyPairGenerator
import java.util.Base64
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText

/**
 * Gives the application under test its own JWT keys and folders.
 *
 * Quarkus maps variables such as `FLAVORMATE_PATHS_FILES` from a local `.env` directly to
 * `flavormate.paths.files`, which wins over the test yaml. `FileCron` deletes every folder on
 * startup that is unknown to the (empty) test database, so it must never see the real path. Values
 * returned here take precedence over `.env`.
 *
 * It also passes on the url of the database container, because the url in application.yaml would
 * win over it otherwise.
 */
class IsolatedEnvironmentResource :
  QuarkusTestResourceLifecycleManager, DevServicesContext.ContextAware {
  private lateinit var root: Path

  private var databaseUrl: String? = null

  override fun setIntegrationTestContext(context: DevServicesContext) {
    databaseUrl = context.devServicesProperties()[JDBC_URL]
  }

  override fun start(): Map<String, String> {
    root = Files.createTempDirectory("flavormate-test")

    val keyPair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()

    return mapOf(
      "flavormate.auth.jwt.public-key" to writeKey("public.pem", "PUBLIC KEY", keyPair.public),
      "flavormate.auth.jwt.private-key" to writeKey("private.pem", "PRIVATE KEY", keyPair.private),
      "flavormate.paths.files" to createFolder("files"),
      "flavormate.paths.providers" to createFolder("providers"),
      "flavormate.server.url" to SERVER_URL,
      "flavormate.server.path" to "/",
      "flavormate.server.port" to "8080",
      // Tests import from local web servers. 127.0.0.1 stays forbidden
      "flavormate.import.allowed-hosts" to "localhost",
      "flavormate.general.admin.display-name" to ADMIN_USERNAME,
      "flavormate.general.admin.username" to ADMIN_USERNAME,
      "flavormate.general.admin.password" to ADMIN_PASSWORD,
      "flavormate.general.admin.email" to "admin@example.org",
      "flavormate.mailer.from" to "flavormate@example.org",
      "flavormate.mailer.host" to "localhost",
      "flavormate.mailer.port" to "2525",
      "flavormate.mailer.tls" to "false",
      "flavormate.mailer.username" to "unused",
      "flavormate.mailer.password" to "unused",
    ) + listOfNotNull(databaseUrl?.let { JDBC_URL to it })
  }

  override fun stop() {
    if (::root.isInitialized) root.toFile().deleteRecursively()
  }

  private fun createFolder(name: String): String = root.resolve(name).createDirectories().toString()

  private fun writeKey(
    fileName: String,
    type: String,
    key: Key,
  ): String {
    val content = Base64.getMimeEncoder(64, "\n".toByteArray()).encodeToString(key.encoded)

    return root
      .resolve(fileName)
      .apply { writeText("-----BEGIN $type-----\n$content\n-----END $type-----\n") }
      .toString()
  }

  companion object {
    private const val JDBC_URL = "quarkus.datasource.jdbc.url"

    const val SERVER_URL = "http://flavormate.test"
    const val ADMIN_USERNAME = "admin"
    const val ADMIN_PASSWORD = "admin-password"
  }
}

/** Registers [IsolatedEnvironmentResource] for every `@QuarkusTest`. */
@WithTestResource(IsolatedEnvironmentResource::class, scope = TestResourceScope.GLOBAL)
private class GlobalTestResources
