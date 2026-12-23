/* Licensed under AGPLv3 2024 - 2026 */
@file:Suppress("ClassName", "ktlint:standard:class-naming", "ktlint:standard:filename")

package db.migration

import de.flavormate.configuration.properties.FlavorMateProperties
import de.flavormate.core.encryption.services.EncryptionService
import de.flavormate.utils.JwtUtils
import io.smallrye.config.SmallRyeConfig
import java.sql.Connection
import org.eclipse.microprofile.config.ConfigProvider
import org.flywaydb.core.api.migration.BaseJavaMigration
import org.flywaydb.core.api.migration.Context

/**
 * Short links contained their token in plain text and were never deleted. Existing links keep
 * working, links without a stored token did not work anymore and are deleted.
 *
 * Not written in SQL, because the database does not know the encryption key. Migrations run before
 * the beans are available.
 */
class V7_0_0_005__protect_short_links : BaseJavaMigration() {
  override fun migrate(context: Context) {
    val properties =
      ConfigProvider.getConfig()
        .unwrap(SmallRyeConfig::class.java)
        .getConfigMapping(FlavorMateProperties::class.java)

    migrate(context.connection, EncryptionService(properties))
  }

  fun migrate(
    connection: Connection,
    encryptionService: EncryptionService,
  ) {
    connection.createStatement().use {
      it.execute(
        """
        ALTER TABLE v3__ext__url_shortener
            DROP CONSTRAINT original_path_unique,
            ADD COLUMN token_id text;
        ALTER TABLE v3__ext__url_shortener
            RENAME COLUMN short_path TO short_path_hash;
        """
          .trimIndent(),
      )
    }

    val links =
      connection.createStatement().use { statement ->
        statement
          .executeQuery("SELECT id, short_path_hash, original_path FROM v3__ext__url_shortener")
          .use { rows ->
            buildList {
              while (rows.next()) {
                add(Triple(rows.getString(1), rows.getString(2), rows.getString(3)))
              }
            }
          }
      }

    connection
      .prepareStatement(
        """
        UPDATE v3__ext__url_shortener
        SET short_path_hash = ?,
            original_path   = ?,
            token_id        = (SELECT t.id FROM v3__token t WHERE t.id = ?)
        WHERE id = ?
        """
          .trimIndent(),
      )
      .use { statement ->
        for ((id, shortPath, originalPath) in links) {
          // A JWT consists of three parts, no other segment of these paths contains a dot
          val token = originalPath.split("/").firstOrNull { it.count { char -> char == '.' } == 2 }

          statement.setString(1, encryptionService.hash(shortPath))
          statement.setString(2, encryptionService.encrypt(originalPath))
          statement.setString(3, token?.let(JwtUtils::hashJWT))
          statement.setString(4, id)
          statement.addBatch()
        }
        statement.executeBatch()
      }

    connection.createStatement().use {
      it.execute(
        """
        DELETE FROM v3__ext__url_shortener WHERE token_id IS NULL;
        ALTER TABLE v3__ext__url_shortener
            ALTER COLUMN token_id SET NOT NULL,
            ADD CONSTRAINT token_id__fk
                FOREIGN KEY (token_id)
                    REFERENCES v3__token (id)
                    ON DELETE CASCADE;
        CREATE INDEX v3__ext__url_shortener__token_id__idx ON v3__ext__url_shortener (token_id);
        """
          .trimIndent(),
      )
    }
  }
}
