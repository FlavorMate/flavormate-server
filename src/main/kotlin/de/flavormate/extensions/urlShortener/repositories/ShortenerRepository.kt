/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.urlShortener.repositories

import de.flavormate.extensions.urlShortener.models.ShortenerEntity
import io.quarkus.hibernate.orm.panache.kotlin.PanacheRepositoryBase
import jakarta.enterprise.context.ApplicationScoped

@ApplicationScoped
class ShortenerRepository : PanacheRepositoryBase<ShortenerEntity, String> {
  fun findByShortPathHash(shortPathHash: String): ShortenerEntity? {
    val params = mapOf("shortPathHash" to shortPathHash)

    return find("shortPathHash = :shortPathHash", params).firstResult()
  }
}
