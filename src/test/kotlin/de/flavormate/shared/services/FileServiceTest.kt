/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.shared.services

import de.flavormate.configuration.properties.FlavorMateProperties
import de.flavormate.exceptions.FNotFoundException
import de.flavormate.shared.enums.FilePath
import java.io.ByteArrayOutputStream
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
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

  @Test
  fun `streams a file`() {
    service.createPath(FilePath.Recipe, id).resolve("a.txt").writeText("content")
    val output = ByteArrayOutputStream()

    service.streamFile(FilePath.Recipe, id, Path.of("a.txt")).write(output)

    assertThat(output.toString()).isEqualTo("content")
  }

  @Test
  fun `reports missing files as not found`() {
    assertThatThrownBy { service.streamFile(FilePath.Recipe, id, Path.of("a.txt")) }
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
