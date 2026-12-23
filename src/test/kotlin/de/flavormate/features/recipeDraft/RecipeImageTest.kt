/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.recipeDraft

import de.flavormate.core.cron.FileCron
import de.flavormate.core.cron.ImageCron
import de.flavormate.core.cron.ImageCron.Companion.MAX_ATTEMPTS
import de.flavormate.features.recipeDraft.repositories.RecipeDraftFileRepository
import de.flavormate.shared.enums.FilePath
import de.flavormate.shared.enums.ImageResolution
import de.flavormate.shared.services.FileService
import de.flavormate.testing.TestAccounts
import de.flavormate.testing.TestImages
import de.flavormate.testing.createDraft
import de.flavormate.testing.createRecipe
import de.flavormate.testing.createRecipeWithImage
import de.flavormate.testing.editRecipe
import de.flavormate.testing.fillDraft
import de.flavormate.testing.getDraft
import de.flavormate.testing.getRecipe
import de.flavormate.testing.givenToken
import de.flavormate.testing.login
import de.flavormate.testing.newId
import de.flavormate.testing.original
import de.flavormate.testing.publishDraft
import de.flavormate.testing.uploadDraftImage
import de.flavormate.utils.ImageSize
import de.flavormate.utils.WebpUtils
import io.quarkus.narayana.jta.QuarkusTransaction
import io.quarkus.test.junit.QuarkusTest
import jakarta.inject.Inject
import java.nio.file.Path
import java.nio.file.attribute.FileTime
import java.time.Duration
import java.time.Instant
import kotlin.io.path.createDirectories
import kotlin.io.path.createParentDirectories
import kotlin.io.path.deleteExisting
import kotlin.io.path.exists
import kotlin.io.path.setLastModifiedTime
import kotlin.io.path.writeText
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@QuarkusTest
class RecipeImageTest {
  @Inject lateinit var accounts: TestAccounts

  @Inject lateinit var fileService: FileService

  @Inject lateinit var draftFileRepository: RecipeDraftFileRepository

  @Inject lateinit var imageCron: ImageCron

  @Inject lateinit var fileCron: FileCron

  private lateinit var token: String

  @BeforeEach
  fun createAccount() {
    token = login(accounts.create()).access
  }

  @Test
  fun `images can be uploaded, read and deleted`() {
    val draftId = createDraft(token)
    val fileId = uploadDraftImage(token, draftId)
    val path = "/v3/recipe-drafts/$draftId/files/$fileId"

    givenToken(token).get("$path?resolution=Original").then().statusCode(200).contentType(WEBP)
    // There are no smaller versions yet, the original is sent instead
    givenToken(token).get("$path?resolution=W640").then().statusCode(200).contentType(WEBP)

    givenToken(token).delete(path).then().statusCode(204)

    assertThat(getDraft(token, draftId).getList<Any>("files")).isEmpty()
    assertThat(fileService.readPath(FilePath.RecipeDraft, fileId)).doesNotExist()
  }

  @Test
  fun `an upload returns the new image`() {
    val draftId = createDraft(token)
    uploadDraftImage(token, draftId)

    val image =
      givenToken(token)
        .multiPart("file", TestImages.create())
        .post("/v3/recipe-drafts/$draftId/files")
        .then()
        .statusCode(200)
        .extract()
        .jsonPath()

    // The same object as in the draft
    assertThat(image.getMap<String, Any>(""))
      .isEqualTo(getDraft(token, draftId).getMap<String, Any>("files[1]"))
    assertThat(image.getInt("index")).isEqualTo(1)
    givenToken(token).get("${image.getString("path")}?resolution=W640").then().statusCode(200)
  }

  @Test
  fun `photos of an iPhone are converted`() {
    val draftId = createDraft(token)

    val fileId =
      givenToken(token)
        .multiPart("file", TestImages.createHeic())
        .post("/v3/recipe-drafts/$draftId/files")
        .then()
        .statusCode(200)
        .extract()
        .jsonPath()
        .getString("id")

    assertThat(WebpUtils.readSize(fileService.original(FilePath.RecipeDraft, fileId)))
      .isEqualTo(ImageSize(width = 320, height = 240))
  }

  @Test
  fun `files that are not an image are rejected`() {
    val draftId = createDraft(token)

    givenToken(token)
      .multiPart("file", TestImages.createBroken())
      .post("/v3/recipe-drafts/$draftId/files")
      .then()
      .statusCode(400)

    assertThat(getDraft(token, draftId).getList<Any>("files")).isEmpty()
  }

  @Test
  fun `files are only accessible through their own draft`() {
    val fileId = uploadDraftImage(token, createDraft(token))
    val other = login(accounts.create()).access
    val path = "/v3/recipe-drafts/${createDraft(other)}/files/$fileId"

    givenToken(other).get("$path?resolution=Original").then().statusCode(404)
    givenToken(other).delete(path).then().statusCode(404)

    assertThat(fileService.original(FilePath.RecipeDraft, fileId)).exists()
  }

  @Test
  fun `publishing moves the images to the recipe`() {
    val draftId = createDraft(token)
    fillDraft(token, draftId)
    val draftFileId = uploadDraftImage(token, draftId)

    val recipeId = publishDraft(token, draftId)

    val recipe = getRecipe(token, recipeId)
    val fileId = recipe.getList<String>("files.id").single()
    assertThat(recipe.getString("cover.id")).isEqualTo(fileId)
    assertThat(fileService.original(FilePath.Recipe, fileId)).exists()
    assertThat(fileService.readPath(FilePath.RecipeDraft, draftFileId)).doesNotExist()
    givenToken(token)
      .get("/v3/recipes/$recipeId/cover?resolution=W640")
      .then()
      .statusCode(200)
      .contentType(WEBP)
  }

  @Test
  fun `images removed from an edited recipe are deleted`() {
    val recipeId = createRecipeWithImage(token)
    val fileId = getRecipe(token, recipeId).getString("cover.id")
    val draftId = editRecipe(token, recipeId)
    val draftFileId = getDraft(token, draftId).getList<String>("files.id").single()

    givenToken(token).delete("/v3/recipe-drafts/$draftId/files/$draftFileId").then().statusCode(204)
    // The recipe keeps its image until the draft is published
    assertThat(fileService.original(FilePath.Recipe, fileId)).exists()
    publishDraft(token, draftId)

    val recipe = getRecipe(token, recipeId)
    assertThat(recipe.getList<Any>("files")).isEmpty()
    assertThat(recipe.getString("cover")).isNull()
    assertThat(fileService.readPath(FilePath.Recipe, fileId)).doesNotExist()
  }

  @Test
  fun `recipes without an image have no cover`() {
    givenToken(token)
      .get("/v3/recipes/${createRecipe(token)}/cover?resolution=Original")
      .then()
      .statusCode(404)
  }

  @Test
  fun `the image job creates the smaller versions`() {
    val recipeId = createRecipeWithImage(token)
    val fileId = getRecipe(token, recipeId).getString("cover.id")
    val folder = fileService.readPath(FilePath.Recipe, fileId)
    // The image has 64 x 48 pixels
    val resolutions = listOf(ImageResolution.W160, ImageResolution.S32, ImageResolution.S64)
    val tooLarge =
      ImageResolution.wideResolutions + ImageResolution.scaledResolutions - resolutions.toSet()
    assertThat(resolutions).noneMatch { folder.resolve(it.path).exists() }

    // Other tests might have left images behind, and each run only handles ten of them
    var runs = 0
    while (!resolutions.all { folder.resolve(it.path).exists() } && runs++ < 10) {
      imageCron.generateThumbnails()
    }

    assertThat(resolutions).allMatch { folder.resolve(it.path).exists() }
    assertThat(tooLarge).noneMatch { folder.resolve(it.path).exists() }
    val path = "/v3/recipes/$recipeId/files/$fileId"
    val largest = download("$path?resolution=W160")
    assertThat(download("$path?resolution=W3840")).isEqualTo(largest)
    assertThat(download("/v3/recipes/$recipeId/cover?resolution=W640")).isEqualTo(largest)
    assertThat(download("$path?resolution=Original")).isNotEqualTo(largest)
  }

  private fun download(path: String): ByteArray =
    givenToken(token).get(path).then().statusCode(200).contentType(WEBP).extract().asByteArray()

  /** Up to version 6, all resolutions were created */
  @Test
  fun `the file job removes enlarged versions of old images`() {
    val draftId = createDraft(token)
    val fileId = uploadDraftImage(token, draftId, width = 900)
    val broken = uploadDraftImage(token, draftId).also { breakImage(it) }
    val folder = fileService.readPath(FilePath.RecipeDraft, fileId)
    val resolutions = ImageResolution.wideResolutions + ImageResolution.scaledResolutions
    for (resolution in resolutions) {
      folder.resolve(resolution.path).createParentDirectories().writeText("image")
    }
    setSchema(listOf(fileId, broken), 2)

    fileCron.run()

    // The image has 900 x 48 pixels, so W960 and S1024 already show all of it
    val tooLarge =
      ImageResolution.wideResolutions.dropWhile { it != ImageResolution.W1280 } +
        ImageResolution.scaledResolutions.dropWhile { it != ImageResolution.S2048 }
    assertThat(resolutions.filterNot { folder.resolve(it.path).exists() })
      .containsExactlyInAnyOrderElementsOf(tooLarge)
    assertThat(fileService.original(FilePath.RecipeDraft, fileId)).exists()
    // Every image is only checked once
    assertThat(findBySchema(2)).doesNotContain(fileId, broken)
  }

  private fun setSchema(
    ids: List<String>,
    schema: Int,
  ) = QuarkusTransaction.requiringNew().run { draftFileRepository.updateSchema(ids, schema) }

  private fun findBySchema(schema: Int): List<String> =
    QuarkusTransaction.requiringNew().call {
      draftFileRepository.findIdsBySchema(schema, Int.MAX_VALUE)
    }

  @Test
  fun `images copied to a draft get smaller versions`() {
    val draftId = editRecipe(token, createRecipeWithImage(token))
    val fileId = getDraft(token, draftId).getString("files[0].id")
    val smallest =
      fileService.readPath(FilePath.RecipeDraft, fileId).resolve(ImageResolution.S32.path)

    var runs = 0
    while (!smallest.exists() && runs++ < 10) imageCron.generateThumbnails()

    assertThat(smallest).exists()
  }

  @Test
  fun `broken images do not block the image job`() {
    val draftId = createDraft(token)
    // More than one run can handle
    repeat(11) { breakImage(uploadDraftImage(token, draftId)) }
    val intact = fileService.readPath(FilePath.RecipeDraft, uploadDraftImage(token, draftId))
    val smallest = intact.resolve(ImageResolution.S32.path)

    var runs = 0
    while (!smallest.exists() && runs++ < 10) imageCron.generateThumbnails()

    assertThat(smallest).exists()
  }

  @Test
  fun `the image job gives up on broken images until the file job runs`() {
    val broken = uploadDraftImage(token, createDraft(token))
    breakImage(broken)
    // Other images could need many runs
    repeat(MAX_ATTEMPTS - 1) { increaseFailedAttempts(broken) }
    val new = uploadDraftImage(token, createDraft(token))
    assertThat(pendingImages()).containsSubsequence(new, broken)

    var runs = 0
    while (broken in pendingImages() && runs++ < 20) imageCron.generateThumbnails()
    assertThat(pendingImages()).doesNotContain(broken)

    fileCron.clean(Duration.ZERO)
    assertThat(pendingImages()).contains(broken)
  }

  @Test
  fun `the file job removes unknown folders and entries without a file`() {
    val orphan = newId()
    fileService
      .readPath(FilePath.Recipe, orphan)
      .createDirectories()
      .resolve("original.webp")
      .writeText("orphan")
    val intact = createRecipeWithImage(token)
    val intactFile = getRecipe(token, intact).getString("cover.id")
    val broken = createRecipeWithImage(token)
    val brokenFile = getRecipe(token, broken).getString("cover.id")
    fileService.readPath(FilePath.Recipe, brokenFile).toFile().deleteRecursively()

    fileCron.clean(Duration.ZERO)

    assertThat(fileService.readPath(FilePath.Recipe, orphan)).doesNotExist()
    assertThat(fileService.original(FilePath.Recipe, intactFile)).exists()
    assertThat(getRecipe(token, intact).getList<String>("files.id")).containsExactly(intactFile)
    assertThat(getRecipe(token, broken).getList<Any>("files")).isEmpty()
  }

  /** An upload creates the folder before the entry is saved, publishing a draft afterwards */
  @Test
  fun `the file job keeps what was just created`() {
    val new = createFolder(newId())
    val old = createFolder(newId())
    old.setLastModifiedTime(FileTime.from(Instant.now().minus(Duration.ofHours(2))))
    val recipe = createRecipeWithImage(token)
    val fileId = getRecipe(token, recipe).getString("cover.id")
    fileService.readPath(FilePath.Recipe, fileId).toFile().deleteRecursively()
    val draftId = createDraft(token)
    val draftFileId = uploadDraftImage(token, draftId)
    fileService.original(FilePath.RecipeDraft, draftFileId).deleteExisting()

    fileCron.run()

    assertThat(new).exists()
    assertThat(old).doesNotExist()
    assertThat(getRecipe(token, recipe).getList<String>("files.id")).containsExactly(fileId)
    assertThat(getDraft(token, draftId).getList<String>("files.id")).containsExactly(draftFileId)
  }

  private fun createFolder(id: String): Path =
    fileService.readPath(FilePath.Recipe, id).createDirectories().also {
      it.resolve("original.webp").writeText("image")
    }

  @Test
  fun `the file job removes all entries without an image in one run`() {
    val draftId = createDraft(token)
    repeat(15) {
      fileService.original(FilePath.RecipeDraft, uploadDraftImage(token, draftId)).deleteExisting()
    }

    fileCron.clean(Duration.ZERO)

    assertThat(getDraft(token, draftId).getList<Any>("files")).isEmpty()
  }

  /** Replaces the stored image with a file that ImageMagick cannot read */
  private fun breakImage(draftFileId: String) =
    fileService.original(FilePath.RecipeDraft, draftFileId).writeText("not an image")

  private fun pendingImages(): List<String> =
    QuarkusTransaction.requiringNew().call {
      draftFileRepository.findAllTemporary(Int.MAX_VALUE, MAX_ATTEMPTS)
    }

  private fun increaseFailedAttempts(draftFileId: String) =
    QuarkusTransaction.requiringNew().run {
      draftFileRepository.increaseFailedAttempts(draftFileId)
    }

  companion object {
    private const val WEBP = "image/webp"
  }
}
