/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.account.services.file

import de.flavormate.exceptions.FNotFoundException
import de.flavormate.features.account.repositories.AccountFileRepository
import de.flavormate.shared.enums.FilePath
import de.flavormate.shared.enums.ImageResolution
import de.flavormate.shared.services.FileService
import jakarta.enterprise.context.RequestScoped
import jakarta.ws.rs.core.StreamingOutput

@RequestScoped
class AccountFileQueryService(
  private val repository: AccountFileRepository,
  private val fileService: FileService,
) {
  fun getAccountsIdFile(
    id: String,
    resolution: ImageResolution,
  ): StreamingOutput {
    val avatar =
      repository.findByOwnedById(id = id) ?: throw FNotFoundException(message = "Avatar not found")

    return fileService.streamImage(
      prefix = FilePath.AccountAvatar,
      uuid = avatar.id,
      resolution = resolution,
    )
  }
}
