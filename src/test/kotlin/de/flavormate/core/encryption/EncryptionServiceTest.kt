/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.core.encryption

import de.flavormate.configuration.properties.FlavorMateProperties
import de.flavormate.core.encryption.services.EncryptionService
import java.util.Base64
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.mockito.Answers
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

class EncryptionServiceTest {
  private val service = createService(ByteArray(32) { 1 })

  @Test
  fun `decrypts what it encrypted`() {
    for (text in listOf("client-secret", "äöü 🍰", "", "x".repeat(1000))) {
      assertThat(service.decrypt(service.encrypt(text))).isEqualTo(text)
    }
  }

  @Test
  fun `does not reveal equal values`() {
    assertThat(service.encrypt("secret")).isNotEqualTo(service.encrypt("secret"))
  }

  @Test
  fun `hashes depend on the text and the key`() {
    val otherService = createService(ByteArray(32) { 2 })

    assertThat(service.hash("k5xxPjG")).isEqualTo(service.hash("k5xxPjG")).hasSize(64)
    assertThat(service.hash("k5xxPjG")).isNotEqualTo(service.hash("k5xxPjH"))
    assertThat(service.hash("k5xxPjG")).isNotEqualTo(otherService.hash("k5xxPjG"))
  }

  @Test
  fun `fails for invalid data`() {
    assertThatThrownBy { service.decrypt("not encrypted") }
      .isInstanceOf(IllegalStateException::class.java)
    assertThatThrownBy { service.decrypt(null) }.isInstanceOf(IllegalStateException::class.java)
  }

  @Test
  fun `fails with another key`() {
    val otherService = createService(ByteArray(32) { 2 })
    val encrypted = service.encrypt("client-secret")

    assertThatThrownBy { otherService.decrypt(encrypted) }
      .isInstanceOf(IllegalStateException::class.java)
  }

  @Test
  fun `detects every change`() {
    val encrypted = service.encrypt("secret")
    val data = Base64.getDecoder().decode(encrypted.removePrefix(EncryptionService.PREFIX))

    for (index in data.indices) {
      val changed = data.copyOf().also { it[index] = (it[index] + 1).toByte() }

      assertThatThrownBy {
          service.decrypt(
            EncryptionService.PREFIX + Base64.getEncoder().encodeToString(changed),
          )
        }
        .describedAs("byte $index")
        .isInstanceOf(IllegalStateException::class.java)
    }
  }

  private fun createService(key: ByteArray): EncryptionService {
    val properties = mock(FlavorMateProperties::class.java, Answers.RETURNS_DEEP_STUBS)
    `when`(properties.database().encryptionKey())
      .thenReturn(Base64.getEncoder().encodeToString(key))
    return EncryptionService(properties)
  }
}
