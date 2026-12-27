/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.utils

import de.flavormate.exceptions.FBadRequestException
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.outputStream
import kotlin.io.path.readText
import kotlin.io.path.writeText
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class ZipUtilsTest {
  @TempDir lateinit var tempDir: Path

  @Test
  fun `restores a zipped folder`() {
    val source = tempDir.resolve("source")
    source.resolve("nested/folder").createDirectories().resolve("b.txt").writeText("b")
    source.resolve("a.txt").writeText("ä")
    val zip = tempDir.resolve("out.zip")
    val target = tempDir.resolve("target")

    ZipUtils.zipFile(source, zip)
    ZipUtils.unzipDir(zip, target, UnzipLimit(1_000_000))

    assertThat(target.resolve("a.txt").readText()).isEqualTo("ä")
    assertThat(target.resolve("nested/folder/b.txt").readText()).isEqualTo("b")
  }

  @Test
  fun `refuses entries outside of the target folder`() {
    val zip = tempDir.resolve("evil.zip")
    ZipOutputStream(zip.outputStream()).use {
      it.putNextEntry(ZipEntry("../evil.txt"))
      it.write("evil".toByteArray())
      it.closeEntry()
    }

    assertThatThrownBy { ZipUtils.unzipDir(zip, tempDir.resolve("target"), UnzipLimit(1_000_000)) }
      .isInstanceOf(IllegalArgumentException::class.java)
    assertThat(tempDir.resolve("evil.txt").exists()).isFalse()
  }

  @Test
  fun `empty files and folders count as well`() {
    val zip = tempDir.resolve("many.zip")
    ZipOutputStream(zip.outputStream()).use { out ->
      repeat(1000) { out.putNextEntry(ZipEntry("folder$it/empty.txt")) }
    }

    assertThatThrownBy {
        ZipUtils.unzipDir(zip, tempDir.resolve("target"), UnzipLimit(1_000_000))
      }
      .isInstanceOf(FBadRequestException::class.java)
  }
}
