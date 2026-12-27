/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.urlShortener.services

import de.flavormate.configuration.properties.FlavorMateProperties
import de.flavormate.core.encryption.services.EncryptionService
import de.flavormate.exceptions.FNotFoundException
import de.flavormate.extensions.urlShortener.models.ShortenerEntity
import de.flavormate.extensions.urlShortener.repositories.ShortenerRepository
import de.flavormate.features.token.repositories.TokenRepository
import de.flavormate.utils.JwtUtils
import io.viascom.nanoid.NanoId
import jakarta.enterprise.context.ApplicationScoped
import org.apache.hc.core5.net.URIBuilder

@ApplicationScoped
class ShortenerService(
  val repository: ShortenerRepository,
  val flavorMateProperties: FlavorMateProperties,
  val encryptionService: EncryptionService,
  val tokenRepository: TokenRepository,
) {
  private val server
    get() = flavorMateProperties.server().url()

  fun findByShortPath(shortPath: String): String {
    val entity =
      repository.findByShortPathHash(encryptionService.hash(shortPath))
        ?: throw FNotFoundException(message = "No shortened path found for $shortPath")

    return URIBuilder(server).appendPath(entity.originalPath).toString()
  }

  /** @param token The token in the [originalPath]. The link is deleted together with it. */
  fun generateUrl(
    originalPath: String,
    token: String,
  ): String {
    val shortPath = NanoId.generate(size = 7)

    repository.persist(
      ShortenerEntity.create(
        shortPathHash = encryptionService.hash(shortPath),
        originalPath = originalPath,
        token =
          tokenRepository.findByToken(JwtUtils.hashJWT(token))
            ?: error("Only stored tokens can be shortened"),
      ),
    )

    return URIBuilder(server).appendPathSegments("s", shortPath).toString()
  }
}
