/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.migrations

import db.migration.V7_0_0_005__protect_short_links
import db.migration.V7_0_0_007__detect_changed_secrets
import de.flavormate.configuration.properties.FlavorMateProperties
import de.flavormate.core.encryption.services.EncryptionService
import de.flavormate.utils.JwtUtils
import io.quarkus.test.junit.QuarkusTest
import jakarta.inject.Inject
import java.sql.Connection
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.sql.DataSource
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

/** Runs migrations on old data, in a schema of its own that is never committed */
@QuarkusTest
class MigrationTest {
  @Inject lateinit var dataSource: DataSource

  @Inject lateinit var encryptionService: EncryptionService

  @Inject lateinit var properties: FlavorMateProperties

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
      V7_0_0_005__protect_short_links().migrate(this, encryptionService)

      val row = query("SELECT * FROM v3__ext__url_shortener").single()
      assertThat(row["id"]).isEqualTo("1")
      assertThat(row["short_path_hash"]).isEqualTo(encryptionService.hash("k5xxPjG"))
      assertThat(encryptionService.decrypt(row["original_path"]))
        .isEqualTo("/v3/share/e30.e30.valid_-/some-recipe/web")

      createStatement().use { it.execute("DELETE FROM v3__token") }
      assertThat(query("SELECT * FROM v3__ext__url_shortener")).isEmpty()
    }

  @Test
  fun `missing roles are added once`() =
    inOldSchema(
      """
      CREATE TABLE v3__account (id text PRIMARY KEY);
      CREATE TABLE v3__role (id text PRIMARY KEY, value text NOT NULL);
      CREATE TABLE v3__account__role (account_id text, role_id text, PRIMARY KEY (account_id, role_id));
      INSERT INTO v3__account VALUES ('anna'), ('ben');
      INSERT INTO v3__role VALUES ('a', 'Admin'), ('u', 'User'), ('i', 'Import'), ('e', 'Export');
      INSERT INTO v3__account__role VALUES ('anna', 'a'), ('anna', 'u'), ('anna', 'i'), ('ben', 'u');
      """,
    ) {
      runScript("V7.0.0_010__add_missing_roles.sql")

      val roles =
        query("SELECT * FROM v3__account__role").groupBy({ it["account_id"] }, { it["role_id"] })
      assertThat(roles["anna"]).containsExactlyInAnyOrder("a", "u", "i", "e")
      assertThat(roles["ben"]).containsExactlyInAnyOrder("u", "i", "e")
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
      runScript("V7.0.0_004__one_account_per_oidc_login.sql")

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

  @Test
  fun `old encrypted values are converted`() {
    val current = encryptionService.encrypt("/current")

    inOldSchema(
      """
      CREATE TABLE v3__ext__auth__oidc_provider (id text PRIMARY KEY, client_secret text);
      CREATE TABLE v3__ext__url_shortener (id text PRIMARY KEY, original_path text NOT NULL);
      INSERT INTO v3__ext__auth__oidc_provider
      VALUES ('1', '${encryptCbc("secret")}'), ('2', NULL), ('3', 'unreadable');
      INSERT INTO v3__ext__url_shortener
      VALUES ('1', '${encryptCbc("/old")}'), ('2', '$current'), ('3', 'unreadable');
      """,
    ) {
      V7_0_0_007__detect_changed_secrets().migrate(this, properties)

      val secrets =
        query("SELECT * FROM v3__ext__auth__oidc_provider ORDER BY id").map { it["client_secret"] }
      assertThat(encryptionService.decrypt(secrets[0])).isEqualTo("secret")
      assertThat(secrets.drop(1)).containsExactly(null, null)

      val paths =
        query("SELECT * FROM v3__ext__url_shortener ORDER BY id").map { it["original_path"] }
      assertThat(paths.map(encryptionService::decrypt)).containsExactly("/old", "/current")
      assertThat(paths[1]).isEqualTo(current)
    }
  }

  @Test
  fun `nobody counts as new after the first login was reset`() =
    inOldSchema(
      """
      CREATE TABLE v3__account (id text PRIMARY KEY, first_login bool DEFAULT true NOT NULL);
      INSERT INTO v3__account VALUES ('1'), ('2');
      """,
    ) {
      runScript("V7.0.0_006__reset_first_login.sql")

      assertThat(query("SELECT * FROM v3__account").map { it["first_login"] }).containsOnly("f")
    }

  @Test
  fun `existing images keep their order and cover`() =
    inOldSchema(
      """
      CREATE TABLE v3__recipe (id text PRIMARY KEY, cover_file text);
      CREATE TABLE v3__recipe_draft (id text PRIMARY KEY);
      CREATE TABLE v3__recipe__file (id text PRIMARY KEY, recipe_id text, created_on timestamptz);
      CREATE TABLE v3__recipe_draft__file
      (
          id              text PRIMARY KEY,
          recipe_draft_id text,
          created_on      timestamptz
      );
      INSERT INTO v3__recipe VALUES ('r1', 'new'), ('r2', 'other');
      INSERT INTO v3__recipe__file
      VALUES ('new', 'r1', '2026-03-01'), ('old', 'r1', '2026-01-01'), ('mid', 'r1', '2026-02-01'),
             ('other', 'r2', '2026-02-15');
      INSERT INTO v3__recipe_draft VALUES ('d1');
      INSERT INTO v3__recipe_draft__file
      VALUES ('b', 'd1', '2026-02-01'), ('a', 'd1', '2026-01-01');
      """,
    ) {
      runScript("V7.0.0_009__choose_cover_and_order_images.sql")

      fun positions(table: String) =
        query("SELECT * FROM $table").associate { it["id"] to it["index"] }
      assertThat(positions("v3__recipe__file"))
        .isEqualTo(mapOf("old" to "0", "mid" to "1", "new" to "2", "other" to "0"))
      assertThat(positions("v3__recipe_draft__file")).isEqualTo(mapOf("a" to "0", "b" to "1"))
      val recipes = query("SELECT * FROM v3__recipe")
      assertThat(recipes.map { it["cover_file"] }).containsExactlyInAnyOrder("new", "other")
      assertThat(recipes.map { it["cover_chosen"] }).containsOnly("f")
    }

  /** The way values were encrypted before AES-GCM */
  private fun encryptCbc(text: String): String {
    val key = Base64.getDecoder().decode(properties.database().encryptionKey())
    val iv = ByteArray(16) { it.toByte() }
    val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
    cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))

    return Base64.getEncoder().encodeToString(iv + cipher.doFinal(text.toByteArray()))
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

  private fun Connection.query(sql: String): List<Map<String, String?>> =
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
