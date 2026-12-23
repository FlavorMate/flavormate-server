/* Licensed under AGPLv3 2024 - 2026 */
@file:Suppress("ClassName", "ktlint:standard:class-naming", "ktlint:standard:filename")

package db.migration

import de.flavormate.configuration.properties.FlavorMateProperties
import de.flavormate.core.encryption.services.EncryptionService
import io.quarkus.logging.Log
import io.smallrye.config.SmallRyeConfig
import java.sql.Connection
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import org.eclipse.microprofile.config.ConfigProvider
import org.flywaydb.core.api.migration.BaseJavaMigration
import org.flywaydb.core.api.migration.Context

/**
 * Values were encrypted with AES-CBC, which does not notice changes. They are encrypted again with
 * AES-GCM.
 *
 * Values of another encryption key cannot be read and were useless before. Client secrets are
 * removed, because the server saves them again from its configuration. Short links are deleted.
 */
class V6_3_4_007__detect_changed_secrets : BaseJavaMigration() {
  override fun migrate(context: Context) {
    val properties =
      ConfigProvider.getConfig()
        .unwrap(SmallRyeConfig::class.java)
        .getConfigMapping(FlavorMateProperties::class.java)

    migrate(context.connection, properties)
  }

  fun migrate(
    connection: Connection,
    properties: FlavorMateProperties,
  ) {
    val encryptionService = EncryptionService(properties)
    val key =
      SecretKeySpec(Base64.getDecoder().decode(properties.database().encryptionKey()), "AES")

    fun convert(value: String): String? = runCatching {
      encryptionService.encrypt(decryptCbc(value, key))
    }
      .getOrNull()

    for ((id, value) in connection.findOldValues("v3__ext__auth__oidc_provider", "client_secret")) {
      val converted = convert(value)
      if (converted == null) Log.warn("Removed the unreadable client secret of the provider $id")

      connection.execute(
        "UPDATE v3__ext__auth__oidc_provider SET client_secret = ? WHERE id = ?",
        converted,
        id,
      )
    }

    for ((id, value) in connection.findOldValues("v3__ext__url_shortener", "original_path")) {
      val converted = convert(value)

      if (converted == null) {
        Log.warn("Deleted the unreadable short link $id")
        connection.execute("DELETE FROM v3__ext__url_shortener WHERE id = ?", id)
      } else {
        connection.execute(
          "UPDATE v3__ext__url_shortener SET original_path = ? WHERE id = ?",
          converted,
          id,
        )
      }
    }
  }

  private fun decryptCbc(
    value: String,
    key: SecretKeySpec,
  ): String {
    val data = Base64.getDecoder().decode(value)
    val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
    cipher.init(Cipher.DECRYPT_MODE, key, IvParameterSpec(data, 0, CBC_IV_SIZE))

    return String(cipher.doFinal(data, CBC_IV_SIZE, data.size - CBC_IV_SIZE), Charsets.UTF_8)
  }

  /** The migration of the short links already uses the new format, unless it ran earlier */
  private fun Connection.findOldValues(
    table: String,
    column: String,
  ): List<Pair<String, String>> =
    createStatement().use { statement ->
      statement
        .executeQuery(
          "SELECT id, $column FROM $table WHERE $column NOT LIKE '${EncryptionService.PREFIX}%'",
        )
        .use { rows ->
          buildList { while (rows.next()) add(rows.getString(1) to rows.getString(2)) }
        }
    }

  private fun Connection.execute(
    sql: String,
    vararg parameters: String?,
  ) {
    prepareStatement(sql).use { statement ->
      parameters.forEachIndexed { index, value -> statement.setString(index + 1, value) }
      statement.executeUpdate()
    }
  }

  private companion object {
    const val CBC_IV_SIZE = 16
  }
}
