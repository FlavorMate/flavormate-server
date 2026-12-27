/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.core.cron

import de.flavormate.features.account.dao.models.AccountFileEntity
import de.flavormate.features.account.repositories.AccountFileRepository
import de.flavormate.features.recipe.daos.models.RecipeFileEntity
import de.flavormate.features.recipe.repositories.RecipeFileRepository
import de.flavormate.features.recipeDraft.daos.models.RecipeDraftFileEntity
import de.flavormate.features.recipeDraft.repositories.RecipeDraftFileRepository
import de.flavormate.shared.enums.FilePath
import de.flavormate.shared.enums.ImageResolution
import de.flavormate.shared.interfaces.CRepository
import de.flavormate.shared.services.CoverService
import de.flavormate.shared.services.FileService
import de.flavormate.utils.DatabaseUtils
import de.flavormate.utils.ImageUtils
import de.flavormate.utils.MimeTypes
import de.flavormate.utils.WebpUtils
import io.quarkus.logging.Log
import io.quarkus.narayana.jta.QuarkusTransaction
import io.quarkus.runtime.Startup
import io.quarkus.scheduler.Scheduled
import jakarta.enterprise.context.ApplicationScoped
import jakarta.transaction.Transactional
import java.nio.file.DirectoryNotEmptyException
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import java.time.Instant
import kotlin.io.path.*
import org.apache.commons.io.FileUtils

/**
 * Keeps the files folder and the database in sync, at startup and every night.
 *
 * Deletes folders that no database entry refers to as well as entries without files, and creates
 * the image sizes of old entries. Covers whose image was deleted are replaced, and enlarged
 * versions of small images removed.
 *
 * New folders and entries are skipped for an hour. Images are saved before or after their entry, so
 * one of them can be missing for a moment, and for longer during a large import.
 *
 * **This deletes real images if the database is empty or belongs to another files folder.** Restore
 * the database before starting the server, and never point tests at the files of a real server.
 */
@ApplicationScoped
class FileCron(
  private val coverService: CoverService,
  private val fileAccountRepository: AccountFileRepository,
  private val fileService: FileService,
  private val fileRecipeRepository: RecipeFileRepository,
  private val fileRecipeDraftRepository: RecipeDraftFileRepository,
) {
  @Scheduled(cron = "5 0 0 * * ?") @Startup fun run() = clean(MIN_AGE)

  /** @param minAge Folders and entries that are younger stay untouched. */
  fun clean(minAge: Duration) {
    val createdBefore = Instant.now().minus(minAge)

    Log.info("Start deleting empty or orphan folders")

    cleanCategory(FilePath.AccountAvatar, fileAccountRepository, createdBefore)

    cleanCategory(FilePath.Recipe, fileRecipeRepository, createdBefore)

    cleanCategory(FilePath.RecipeDraft, fileRecipeDraftRepository, createdBefore)

    Log.info("Finished deleting empty or orphan folders")

    Log.info("Start deleting missing db entries")

    cleanAvatarTable(FilePath.AccountAvatar, fileAccountRepository, createdBefore)

    cleanRecipeTable(FilePath.Recipe, fileRecipeRepository, createdBefore)

    cleanRecipeDraftTable(FilePath.RecipeDraft, fileRecipeDraftRepository, createdBefore)

    Log.info("Finished deleting missing db entries")

    renumberImages()

    coverService.updateCovers()

    Log.info("Start generating missing thumbnails")

    createMissingThumbnails()

    Log.info("Finished generating missing thumbnails")

    removeEnlargedImages(FilePath.AccountAvatar, fileAccountRepository)
    removeEnlargedImages(FilePath.Recipe, fileRecipeRepository)
    removeEnlargedImages(FilePath.RecipeDraft, fileRecipeDraftRepository)

    resetFailedImages()
  }

  /** Lets [ImageCron] try images again that it has given up on */
  private fun resetFailedImages() {
    QuarkusTransaction.requiringNew().run {
      fileRecipeRepository.resetFailedAttempts()
      fileRecipeDraftRepository.resetFailedAttempts()
    }
  }

  @Transactional
  fun cleanCategory(
    prefix: FilePath,
    repository: CRepository<*>,
    createdBefore: Instant,
  ) {
    val path = fileService.rootPath(prefix)
    path.createDirectories()

    for (segment1 in listFolders(path)) {
      executeFolder(segment1, createdBefore) { segment2 ->
        executeFolder(segment2, createdBefore) { folder ->
          if (isOld(folder, createdBefore) && !repository.existsById(folder.fileName.toString())) {
            deleteFolder(folder)
          }
        }
      }
    }

    for (id in repository.findIdsCreatedBefore(createdBefore)) {
      if (!fileService.readPath(prefix, id).exists()) {
        repository.deleteById(id)
      }
    }
  }

  /** Calls [callback] for all subfolders and deletes the [folder] if none of them is left */
  private fun executeFolder(
    folder: Path,
    createdBefore: Instant,
    callback: (Path) -> Unit,
  ) {
    // Has to be checked first, because deleting a subfolder changes the date
    val isOld = isOld(folder, createdBefore)

    listFolders(folder).forEach { callback(it) }

    if (isOld && listFolders(folder).isEmpty()) {
      try {
        // Not recursive, because an upload could add its folder at this moment
        folder.deleteExisting()
      } catch (_: DirectoryNotEmptyException) {
        Log.debug("Keeping folder ${folder.absolutePathString()}, which is not empty")
      }
    }
  }

  private fun listFolders(folder: Path): List<Path> =
    Files.list(folder).use { files -> files.filter(Files::isDirectory).toList() }

  private fun isOld(
    folder: Path,
    createdBefore: Instant,
  ): Boolean = folder.getLastModifiedTime().toInstant().isBefore(createdBefore)

  fun deleteFolder(folder: Path) {
    Log.info("Deleting empty folder: ${folder.absolutePathString()}")
    FileUtils.deleteDirectory(folder.toFile())
  }

  @Transactional
  fun cleanAvatarTable(
    prefix: FilePath,
    repository: AccountFileRepository,
    createdBefore: Instant,
  ) {
    repository.find("createdOn < ?1", createdBefore).list().forEach { data ->
      // Check filesystem existence outside the main logic if possible
      val path = fileService.readPath(prefix, data.id)
      val isNonExistent =
        !path.exists() || Files.list(path).use { stream -> stream.findAny().isEmpty }

      if (data.ownedBy.avatar?.id != data.id) {
        Log.info("Deleting orphan db entry: ${data.id}")
        repository.deleteById(data.id)
      } else if (isNonExistent) {
        Log.info("Deleting entry with non-existent files: ${data.id}")
        data.ownedBy.avatar = null
        repository.deleteById(data.id)
      }
    }
  }

  @Transactional
  fun cleanRecipeTable(
    prefix: FilePath,
    repository: RecipeFileRepository,
    createdBefore: Instant,
  ) {
    repository.find("createdOn < ?1", createdBefore).list().forEach { data ->
      // Check filesystem existence outside the main logic if possible
      val path = fileService.readPath(prefix, data.id)
      val isNonExistent =
        !path.exists() ||
          Files.list(path).use { stream -> stream.findAny().isEmpty } ||
          !path.resolve(ImageResolution.Original.path).exists()

      if (isNonExistent) {
        Log.info("Deleting entry with non-existent files: ${data.id}")
        data.recipe.files.removeIf { it.id == data.id }
        repository.deleteById(data.id)
      }
    }
  }

  @Transactional
  fun cleanRecipeDraftTable(
    prefix: FilePath,
    repository: RecipeDraftFileRepository,
    createdBefore: Instant,
  ) {
    repository.find("createdOn < ?1", createdBefore).list().forEach { data ->
      // Check filesystem existence outside the main logic if possible
      val path = fileService.readPath(prefix, data.id)
      val isNonExistent =
        !path.exists() ||
          Files.list(path).use { stream -> stream.findAny().isEmpty } ||
          !path.resolve(ImageResolution.Original.path).exists()

      if (isNonExistent) {
        Log.info("Deleting entry with non-existent files: ${data.id}")
        data.recipeDraft.files.removeIf { it.id == data.id }
        repository.deleteById(data.id)
      }
    }
  }

  /**
   * Needs its own transaction. A recipe still refers to its deleted cover in the one that deletes
   * it, and would save it again.
   */
  @Transactional
  fun renumberImages() {
    fileRecipeRepository.renumberAll()
    fileRecipeDraftRepository.renumberAll()
  }

  fun createMissingThumbnails() {
    var count = fileAccountRepository.findBySchema(1).count()
    DatabaseUtils.batchedRunSingle(query = fileAccountRepository.findBySchema(1)) {
      item,
      currentIndex ->
      Log.info("Creating missing account thumbnails ($currentIndex/$count)")
      createMissingAccountThumbnail(item)
    }

    count = fileRecipeRepository.findBySchema(1).count()
    DatabaseUtils.batchedRunSingle(query = fileRecipeRepository.findBySchema(1)) {
      item,
      currentIndex ->
      Log.info("Creating missing recipe thumbnails ($currentIndex/$count)")
      createMissingRecipeThumbnail(item)
    }

    count = fileRecipeDraftRepository.findBySchema(1).count()
    DatabaseUtils.batchedRunSingle(query = fileRecipeDraftRepository.findBySchema(1)) {
      item,
      currentIndex ->
      Log.info("Creating missing recipe draft thumbnails ($currentIndex/$count)")
      createMissingRecipeDraftThumbnail(item)
    }
  }

  fun createMissingAccountThumbnail(item: AccountFileEntity) {
    val file = fileAccountRepository.findById(item.id) ?: return
    val path = fileService.readPath(prefix = FilePath.AccountAvatar, uuid = file.id)
    val inputFile = path.resolve("Original${MimeTypes.WEBP_EXTENSION}")

    if (file.schema < 2) {
      ImageUtils.createPlaneImage(inputFile = inputFile, outputDir = path, newFile = true)
      path
        .listDirectoryEntries()
        .filter { it.isRegularFile() && it.name != ImageResolution.Original.path.name }
        .forEach { it.deleteExisting() }
      file.schema = CURRENT_SCHEMA
    }
  }

  fun createMissingRecipeThumbnail(item: RecipeFileEntity) {
    val file = fileRecipeRepository.findById(item.id) ?: return
    val path = fileService.readPath(prefix = FilePath.Recipe, uuid = file.id)
    val inputFile = path.resolve(ImageResolution.Original.path)

    if (file.schema < 2) {
      ImageUtils.createDynamicImage(inputFile = inputFile, outputDir = path, newFile = false)
      path
        .listDirectoryEntries()
        .filter { it.isRegularFile() && it.name != ImageResolution.Original.path.name }
        .forEach { it.deleteExisting() }
      file.schema = CURRENT_SCHEMA
    }
  }

  fun createMissingRecipeDraftThumbnail(item: RecipeDraftFileEntity) {
    val file = fileRecipeDraftRepository.findById(item.id) ?: return
    val path = fileService.readPath(prefix = FilePath.RecipeDraft, uuid = file.id)
    val inputFile = path.resolve(ImageResolution.Original.path)

    if (file.schema < 2) {
      ImageUtils.createDynamicImage(inputFile = inputFile, outputDir = path, newFile = false)
      path
        .listDirectoryEntries()
        .filter { it.isRegularFile() && it.name != ImageResolution.Original.path.name }
        .forEach { it.deleteExisting() }
      file.schema = CURRENT_SCHEMA
    }
  }

  /**
   * Up to version 6, all resolutions were created, even if they are larger than the image. Their
   * entries have the schema `2`.
   */
  private fun removeEnlargedImages(
    prefix: FilePath,
    repository: CRepository<*>,
  ) {
    var count = 0

    while (true) {
      val ids = QuarkusTransaction.requiringNew().call { repository.findIdsBySchema(2, BATCH_SIZE) }
      if (ids.isEmpty()) break

      for (id in ids) {
        // Only wastes space, so the image is not tried again
        runCatching { count += removeEnlargedImages(fileService.readPath(prefix, id)) }
          .onFailure { Log.warn("Could not remove the enlarged versions of the image $id", it) }
      }

      QuarkusTransaction.requiringNew().run { repository.updateSchema(ids, CURRENT_SCHEMA) }
    }

    if (count > 0) Log.info("Removed $count enlarged versions of images in ${prefix.path}")
  }

  private fun removeEnlargedImages(folder: Path): Int {
    val size = WebpUtils.readSize(folder.resolve(ImageResolution.Original.path))

    return SHAPES.flatMap { it - ImageResolution.neededFor(size, it).toSet() }
      .count { folder.resolve(it.path).deleteIfExists() }
  }

  private companion object {
    val MIN_AGE: Duration = Duration.ofHours(1)

    const val BATCH_SIZE = 500

    /**
     * `1`: other file names, `2`: all resolutions, `3`: only the ones the image is large enough for
     */
    const val CURRENT_SCHEMA = 3

    val SHAPES =
      listOf(
        ImageResolution.planeResolutions,
        ImageResolution.wideResolutions,
        ImageResolution.scaledResolutions,
      )
  }
}
