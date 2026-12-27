/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.urlShortener.models

import de.flavormate.core.encryption.converter.EncryptionConverter
import de.flavormate.features.token.daos.TokenEntity
import de.flavormate.shared.models.entities.TracedEntity
import jakarta.persistence.Column
import jakarta.persistence.Convert
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table

/**
 * A short link to a path that contains a token.
 *
 * Whoever knows the short or the original path can use the token. Neither can be read from the
 * database without the encryption key of the server.
 */
@Entity
@Table(name = "v3__ext__url_shortener")
class ShortenerEntity : TracedEntity() {
  @Column(name = "short_path_hash") lateinit var shortPathHash: String

  @Convert(converter = EncryptionConverter::class)
  @Column(name = "original_path")
  lateinit var originalPath: String

  /** The database deletes the link together with its token */
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "token_id", referencedColumnName = "id")
  lateinit var token: TokenEntity

  companion object {
    fun create(
      shortPathHash: String,
      originalPath: String,
      token: TokenEntity,
    ): ShortenerEntity =
      ShortenerEntity().apply {
        this.shortPathHash = shortPathHash
        this.originalPath = originalPath
        this.token = token
      }
  }
}
