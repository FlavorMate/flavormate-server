/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.utils

import de.flavormate.exceptions.FInternalErrorException
import de.flavormate.extensions.importExport.models.ieRecipe.IERecipe
import de.flavormate.extensions.importExport.models.ieRecipe.IERecipeServing
import de.flavormate.shared.enums.Course
import de.flavormate.shared.enums.Diet
import de.flavormate.shared.enums.Language
import java.nio.file.Path
import java.time.Duration
import java.time.Instant
import java.util.zip.ZipFile
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class ExportUtilsTest {
  @TempDir lateinit var workDirectory: Path

  @Test
  fun `recipes that cannot be exported are named`() {
    val files = export("Bread", "Broken")

    assertThat(files.keys).containsExactlyInAnyOrder("Bread - (Bread-id)/recipe", "errors.txt")
    assertThat(files["errors.txt"]).contains("Broken (Broken-id)").doesNotContain("Bread")
  }

  @Test
  fun `complete exports have no further files`() {
    assertThat(export("Bread", "Cake").keys)
      .containsExactlyInAnyOrder("Bread - (Bread-id)/recipe", "Cake - (Cake-id)/recipe")
  }

  @Test
  fun `an export without any recipe fails`() {
    assertThatThrownBy { export("Broken") }.isInstanceOf(FInternalErrorException::class.java)
  }

  /** Returns the content of all exported files */
  private fun export(vararg labels: String): Map<String, String> {
    val file =
      ExportUtils.createZip(labels.map(::createRecipe), workDirectory) { input, target ->
        target.createDirectories().resolve("recipe").writeText(input.label)
        // Fails after the first file was written
        check(input.label != "Broken")
      }

    return ZipFile(file.toFile()).use { zip ->
      zip
        .entries()
        .asSequence()
        .filterNot { it.isDirectory }
        .associate { it.name to zip.getInputStream(it).reader().readText() }
    }
  }

  private fun createRecipe(label: String) =
    IERecipe(
      language = Language.EN,
      id = "$label-id",
      cookTime = Duration.ZERO,
      course = Course.MainDish,
      description = null,
      diet = Diet.Vegan,
      label = label,
      prepTime = Duration.ZERO,
      restTime = Duration.ZERO,
      serving = IERecipeServing(1.0, "portion"),
      instructionGroups = listOf(),
      ingredientGroups = listOf(),
      categories = listOf(),
      tags = listOf(),
      files = listOf(),
      cover = null,
      url = null,
      author = "author",
      createdOn = Instant.EPOCH,
      lastModifiedOn = Instant.EPOCH,
    )
}
