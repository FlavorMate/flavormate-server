/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.recipeDraft.services.file

import de.flavormate.exceptions.FForbiddenException
import de.flavormate.exceptions.FNotFoundException
import de.flavormate.features.recipeDraft.daos.models.RecipeDraftFileEntity
import de.flavormate.features.recipeDraft.repositories.RecipeDraftFileRepository
import de.flavormate.features.recipeDraft.repositories.RecipeDraftRepository
import de.flavormate.shared.enums.FilePath
import de.flavormate.shared.enums.ImageResolution
import de.flavormate.shared.services.AuthorizationDetails
import de.flavormate.shared.services.FileService
import de.flavormate.shared.services.TransactionService
import de.flavormate.utils.ImageUtils
import jakarta.enterprise.context.RequestScoped
import java.io.File
import kotlin.io.path.name

@RequestScoped
class RecipeDraftFileMutationService(
  private val authorizationDetails: AuthorizationDetails,
  private val draftRepository: RecipeDraftRepository,
  private val fileRepository: RecipeDraftFileRepository,
  private val fileService: FileService,
  private val transactionService: TransactionService,
) {
  fun deleteRecipeDraftsIdFilesFile(
    id: String,
    file: String,
  ) {
    transactionService.initialize()

    val draftEntity =
      draftRepository.findById(id = id)
        ?: throw FNotFoundException(message = "Recipe draft not found!")

    if (!authorizationDetails.isAdminOrOwner(target = draftEntity)) {
      throw FForbiddenException(message = "You are not allowed to delete files!")
    }

    val fileEntity =
      draftEntity.files.find { it.id == file }
        ?: throw FNotFoundException(message = "File not found!")

    transactionService.pendingOperations.add {
      fileService.deleteFolder(prefix = FilePath.RecipeDraft, uuid = fileEntity.id)
    }

    if (draftEntity.coverFileId == fileEntity.id) draftEntity.coverFileId = null

    // orphanRemoval also removes the old image from the db
    draftEntity.files.remove(fileEntity)
  }

  fun createRecipeDraftsIdFilesFile(
    id: String,
    file: File,
  ) {
    val recipeDraft =
      draftRepository.findById(id) ?: throw FNotFoundException(message = "Recipe draft not found!")

    if (!authorizationDetails.isAdminOrOwner(recipeDraft)) {
      throw FForbiddenException(message = "You are not allowed to upload files!")
    }

    val fileEntity =
      RecipeDraftFileEntity.create(
          account = recipeDraft.ownedBy,
          recipeDraft = recipeDraft,
          // Uploads at the same time can get the same index, then their date decides
          index = recipeDraft.files.maxOfOrNull { it.index + 1 } ?: 0,
          temporaryFile = ImageResolution.Original.fileName.name,
        )
        .also { fileRepository.persist(it) }

    val path = fileService.createPath(prefix = FilePath.RecipeDraft, uuid = fileEntity.id)

    ImageUtils.createOriginal(inputFile = file.toPath(), outputDir = path)
  }
}
