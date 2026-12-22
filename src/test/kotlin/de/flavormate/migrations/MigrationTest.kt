/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.migrations

import db.migration.V6_3_4_005__protect_short_links
import de.flavormate.core.encryption.services.EncryptionService
import de.flavormate.utils.JwtUtils
import io.quarkus.test.junit.QuarkusTest
import jakarta.inject.Inject
import java.sql.Connection
import javax.sql.DataSource
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

/** Runs migrations on old data, in a schema of its own that is never committed */
@QuarkusTest
class MigrationTest {
  @Inject lateinit var dataSource: DataSource

  @Inject lateinit var encryptionService: EncryptionService

  @Test
  fun `existing short links are protected and keep working`() =
    inOldSchema(
      """
      CREATE TABLE v3__token (id text PRIMARY KEY);
      CREATE TABLE v3__ext__url_shortener
      (
          id            text PRIMARY KEY,
          short_path    text NOT NULL,
          original_path text NOT NULL,
          CONSTRAINT short_path_unique UNIQUE (short_path),
          CONSTRAINT original_path_unique UNIQUE (original_path)
      );
      INSERT INTO v3__token VALUES ('${JwtUtils.hashJWT("e30.e30.valid_-")}');
      INSERT INTO v3__ext__url_shortener
      VALUES ('1', 'k5xxPjG', '/v3/share/e30.e30.valid_-/some-recipe/web'),
             ('2', 'expired', '/v3/recovery/password/reset/e30.e30.expired'),
             ('3', 'unknown', '/v3/some/path');
      """,
    ) {
      V6_3_4_005__protect_short_links().migrate(this, encryptionService)

      val row = query("SELECT * FROM v3__ext__url_shortener").single()
      assertThat(row["id"]).isEqualTo("1")
      assertThat(row["short_path_hash"]).isEqualTo(encryptionService.hash("k5xxPjG"))
      assertThat(encryptionService.decrypt(row["original_path"]))
        .isEqualTo("/v3/share/e30.e30.valid_-/some-recipe/web")

      createStatement().use { it.execute("DELETE FROM v3__token") }
      assertThat(query("SELECT * FROM v3__ext__url_shortener")).isEmpty()
    }

  @Test
  fun `the first link of a provider login stays`() =
    inOldSchema(
      """
      CREATE TABLE v3__ext__auth__oidc_mapping
      (
          id          text PRIMARY KEY,
          provider_id text        NOT NULL,
          subject     text        NOT NULL,
          account_id  text        NOT NULL,
          created_on  timestamptz NOT NULL,
          CONSTRAINT v3__ext__auth__oidc_mapping__unique UNIQUE (provider_id, subject, account_id)
      );
      INSERT INTO v3__ext__auth__oidc_mapping
      VALUES ('1', 'p1', 'anna', 'a2', '2026-02-01'),
             ('2', 'p1', 'anna', 'a1', '2026-01-01'),
             ('3', 'p1', 'anna', 'a3', '2026-02-01'),
             ('4', 'p2', 'anna', 'a2', '2026-03-01'),
             ('5', 'p1', 'ben', 'a1', '2026-03-01');
      """,
    ) {
      runScript("V6.3.4_004__one_account_per_oidc_login.sql")

      assertThat(query("SELECT id FROM v3__ext__auth__oidc_mapping").map { it["id"] })
        .containsExactlyInAnyOrder("2", "4", "5")
      assertThatThrownBy {
          createStatement().use {
            it.execute(
              "INSERT INTO v3__ext__auth__oidc_mapping VALUES ('6', 'p1', 'anna', 'a4', now())",
            )
          }
        }
        .hasMessageContaining("v3__ext__auth__oidc_mapping__unique")
    }

  private fun inOldSchema(
    setup: String,
    test: Connection.() -> Unit,
  ) {
    dataSource.connection.use { connection ->
      connection.autoCommit = false
      try {
        connection.createStatement().use {
          it.execute("CREATE SCHEMA migration_test; SET LOCAL search_path TO migration_test;")
          it.execute(setup)
        }
        connection.test()
      } finally {
        connection.rollback()
      }
    }
  }

  private fun Connection.runScript(name: String) {
    val sql =
      checkNotNull(Thread.currentThread().contextClassLoader.getResource("db/migration/$name"))
        .readText()
    createStatement().use { it.execute(sql.replace("public.", "")) }
  }

  private fun Connection.query(sql: String): List<Map<String, String>> =
    createStatement().use { statement ->
      statement.executeQuery(sql).use { rows ->
        buildList {
          while (rows.next()) {
            add(
              (1..rows.metaData.columnCount).associate {
                rows.metaData.getColumnName(it) to rows.getString(it)
              },
            )
          }
        }
      }
    }
}
