/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.shared.services

import de.flavormate.configuration.properties.FlavorMateProperties
import de.flavormate.exceptions.FNotFoundException
import de.flavormate.shared.enums.FilePath
import de.flavormate.shared.enums.ImageResolution
import java.io.ByteArrayOutputStream
import java.nio.file.Path
import java.nio.file.attribute.FileTime
import java.time.Duration
import java.time.Instant
import kotlin.io.path.createParentDirectories
import kotlin.io.path.exists
import kotlin.io.path.getLastModifiedTime
import kotlin.io.path.readText
import kotlin.io.path.setLastModifiedTime
import kotlin.io.path.writeText
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.mockito.Answers
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

class FileServiceTest {
  @TempDir lateinit var root: Path

  private lateinit var service: FileService

  private val id = "abcdef00-0000-4000-8000-000000000000"

  @BeforeEach
  fun setUp() {
    val properties = mock(FlavorMateProperties::class.java, Answers.RETURNS_DEEP_STUBS)
    `when`(properties.paths().files()).thenReturn(root.toString())
    service = FileService(properties)
  }

  @Test
  fun `spreads files over subfolders`() {
    assertThat(service.readPath(FilePath.Recipe, id))
      .isEqualTo(root.resolve("v3_recipes/ab/cd/$id"))
      .doesNotExist()
    assertThat(service.createPath(FilePath.Recipe, id)).isDirectory()
  }

  @ParameterizedTest
  @CsvSource(
    "W160,     W160",
    "W320,     W320",
    // The largest one that exists
    "W640,     W320",
    "W3840,    W320",
    // Never one of another shape
    "S512,     Original",
    "P64,      Original",
    "Original, Original",
  )
  fun `streams the requested image or the closest smaller one`(
    requested: ImageResolution,
    expected: ImageResolution,
  ) {
    for (existing in listOf(ImageResolution.Original, ImageResolution.W160, ImageResolution.W320)) {
      service
        .createPath(FilePath.Recipe, id)
        .resolve(existing.path)
        .createParentDirectories()
        .writeText(existing.name)
    }
    val output = ByteArrayOutputStream()

    service.streamImage(FilePath.Recipe, id, requested).write(output)

    assertThat(output.toString()).isEqualTo(expected.name)
  }

  @Test
  fun `reports missing files as not found`() {
    assertThatThrownBy { service.streamImage(FilePath.Recipe, id, ImageResolution.W320) }
      .isInstanceOf(FNotFoundException::class.java)
  }

  @Test
  fun `copies a folder to another category`() {
    val newId = "12345600-0000-4000-8000-000000000000"
    service.createPath(FilePath.RecipeDraft, id).resolve("a.txt").writeText("content")

    service.copyFolder(FilePath.RecipeDraft, id, FilePath.Recipe, newId)

    assertThat(service.readPath(FilePath.Recipe, newId).resolve("a.txt").readText())
      .isEqualTo("content")
  }

  @Test
  fun `copied folders count as new`() {
    val newId = "12345600-0000-4000-8000-000000000000"
    val old = FileTime.from(Instant.now().minus(Duration.ofDays(1)))
    service.createPath(FilePath.Recipe, id).setLastModifiedTime(old)

    service.copyFolder(FilePath.Recipe, id, FilePath.RecipeDraft, newId)

    assertThat(service.readPath(FilePath.RecipeDraft, newId).getLastModifiedTime())
      .isGreaterThan(old)
  }

  @Test
  fun `only deletes the given folder`() {
    val otherId = "abcdef00-0000-4000-8000-000000000001"
    val folder = service.createPath(FilePath.Recipe, id)
    val otherFolder = service.createPath(FilePath.Recipe, otherId)

    service.deleteFolder(FilePath.Recipe, id)
    // Deleting a folder that does not exist is not an error
    service.deleteFolder(FilePath.Recipe, id)

    assertThat(folder.exists()).isFalse()
    assertThat(otherFolder.exists()).isTrue()
  }
}
