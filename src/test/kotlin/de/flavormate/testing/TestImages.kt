/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.testing

import de.flavormate.shared.enums.FilePath
import de.flavormate.shared.services.FileService
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Path
import javax.imageio.ImageIO

/** Uploaded images are converted with ImageMagick, so `magick` has to be installed */
object TestImages {
  fun create(
    color: Color = Color.ORANGE,
    width: Int = 64,
  ): File {
    val image = BufferedImage(width, 48, BufferedImage.TYPE_INT_RGB)
    image.createGraphics().apply {
      paint = color
      fillRect(0, 0, image.width, image.height)
      dispose()
    }
    return File.createTempFile("test-image", ".png").apply {
      deleteOnExit()
      ImageIO.write(image, "png", this)
    }
  }

  /** The format of iPhone photos, 320 x 240. ImageMagick needs an additional decoder for it. */
  fun createHeic(): File =
    File.createTempFile("test-image", ".heic").apply {
      deleteOnExit()
      writeBytes(TestImages::class.java.getResource("/images/photo.heic")!!.readBytes())
    }

  /** A file that ImageMagick cannot read */
  fun createBroken(): File =
    File.createTempFile("test-image", ".png").apply {
      deleteOnExit()
      writeText("not an image")
    }
}

/** Uploads an image to a draft, returns the id of the file */
fun uploadDraftImage(
  token: String,
  draftId: String,
  width: Int = 64,
): String =
  givenToken(token)
    .multiPart("file", TestImages.create(width = width))
    .post("/v3/recipe-drafts/$draftId/files")
    .then()
    .statusCode(200)
    .extract()
    .jsonPath()
    .getString("id")

/** Creates and publishes a recipe with one image, returns its id */
fun createRecipeWithImage(
  token: String,
  label: String = "Recipe",
  tags: List<String> = listOf(),
  categories: List<String> = listOf(),
): String {
  val draftId = createDraft(token)
  fillDraft(token, draftId, label = label, tags = tags, categories = categories)
  uploadDraftImage(token, draftId)
  return publishDraft(token, draftId)
}

fun FileService.original(
  prefix: FilePath,
  id: String,
): Path = readPath(prefix, id).resolve("original.webp")
