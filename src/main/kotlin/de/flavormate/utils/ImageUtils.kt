/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.utils

import de.flavormate.exceptions.ErrorCode
import de.flavormate.exceptions.FBadRequestException
import de.flavormate.exceptions.FInternalErrorException
import de.flavormate.shared.enums.ImageResolution
import io.quarkus.logging.Log
import java.io.IOException
import java.nio.file.Path
import kotlin.io.path.createDirectories

/**
 * Converts images with ImageMagick.
 *
 * Phones store photos lying on their side together with their orientation. The orientation is lost
 * in the result, so every input has to be turned first (`-auto-orient`).
 */
object ImageUtils {
  /**
   * Creates multiple thumbnail images for the given images. The following images are created:
   * - Original => a scaled version of the original image if it's bigger than the max resolution
   * - 16/9 => a set of different resolutions with a blurred background if the original image is not
   *   16/9
   * - Scaled => a set of different resolutions keeping the original aspect ratio
   *
   * Sizes that would only enlarge the image are left out, see [ImageResolution.neededFor].
   */
  fun createDynamicImage(
    inputFile: Path,
    outputDir: Path,
    newFile: Boolean = true,
  ) {
    if (newFile) {
      // Create full image
      val entry = ImageResolution.Original
      val outputFile = outputDir.resolve(entry.path)
      outputFile.parent.createDirectories()
      scaleMagick(input = inputFile, output = outputFile, dimensions = entry.resolution)
    }

    val size = WebpUtils.readSize(outputDir.resolve(ImageResolution.Original.path))

    // Create 16/9 images
    for (entry in ImageResolution.neededFor(size, ImageResolution.wideResolutions)) {
      val outputFile = outputDir.resolve(entry.path)
      outputFile.parent.createDirectories()
      resizeMagick(input = inputFile, output = outputFile, dimensions = entry.resolution)
    }

    // Create scaled images
    for (entry in ImageResolution.neededFor(size, ImageResolution.scaledResolutions)) {
      val outputFile = outputDir.resolve(entry.path)
      outputFile.parent.createDirectories()
      scaleMagick(input = inputFile, output = outputFile, dimensions = entry.resolution)
    }
  }

  /**
   * Creates multiple thumbnail images for the given images. The following images are created:
   * - Original => a scaled version of the original image if it's bigger than the max resolution
   * - 1/1 => a set of different resolutions with a blurred background if the original image is not
   *   1/1
   *
   * Sizes that would only enlarge the image are left out, see [ImageResolution.neededFor].
   */
  fun createPlaneImage(
    inputFile: Path,
    outputDir: Path,
    newFile: Boolean = true,
  ) {
    if (newFile) {
      // Create full image
      val entry = ImageResolution.Original
      val outputFile = outputDir.resolve(entry.path)
      outputFile.parent.createDirectories()
      scaleMagick(input = inputFile, output = outputFile, dimensions = entry.resolution)
    }

    val size = WebpUtils.readSize(outputDir.resolve(ImageResolution.Original.path))

    // Create 1:1 images
    for (entry in ImageResolution.neededFor(size, ImageResolution.planeResolutions)) {
      val outputFile = outputDir.resolve(entry.path)
      outputFile.parent.createDirectories()
      resizeMagick(input = inputFile, output = outputFile, dimensions = entry.resolution)
    }
  }

  fun createOriginal(
    inputFile: Path,
    outputDir: Path,
  ) {
    // Create full image
    val entry = ImageResolution.Original
    val outputFile = outputDir.resolve(entry.path)
    outputFile.parent.createDirectories()
    scaleMagick(input = inputFile, output = outputFile, dimensions = entry.resolution)
  }

  fun resizeMagick(
    input: Path,
    output: Path,
    dimensions: String,
  ): Boolean {
    val command =
      listOf(
        "magick",
        input.toString(),
        "-auto-orient",
        "-resize",
        "$dimensions^",
        "-gravity",
        "center",
        "-extent",
        dimensions,
        "-blur",
        "0x12",
        "-fill",
        "black",
        "-colorize",
        "40%",
        "(",
        input.toString(),
        "-auto-orient",
        "-resize",
        dimensions,
        "-gravity",
        "center",
        ")",
        "-composite",
        "-quality",
        "80",
        "-strip",
        output.toString(),
      )

    runMagick(command)

    return true
  }

  fun scaleMagick(
    input: Path,
    output: Path,
    dimensions: String,
  ): Boolean {
    val command =
      listOf(
        "magick",
        input.toString(),
        "-auto-orient",
        "-thumbnail",
        "$dimensions>",
        "-quality",
        "80",
        output.toString(),
      )

    runMagick(command)

    return true
  }

  private fun runMagick(command: List<String>) {
    val process =
      try {
        ProcessBuilder(command)
          .redirectOutput(ProcessBuilder.Redirect.INHERIT)
          .redirectError(ProcessBuilder.Redirect.INHERIT)
          .start()
      } catch (e: IOException) {
        Log.error("ImageMagick could not be started", e)
        throw FInternalErrorException(message = "Images cannot be converted!")
      }

    if (process.waitFor() != 0) {
      throw FBadRequestException(
        message = "The file is not a supported image!",
        code = ErrorCode.IMAGE_UNSUPPORTED,
      )
    }
  }
}
