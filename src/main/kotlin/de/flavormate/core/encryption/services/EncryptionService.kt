/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.core.encryption.services

import de.flavormate.configuration.properties.FlavorMateProperties
import jakarta.enterprise.context.ApplicationScoped
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.*
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Encrypts database values the server needs in plain text again, such as the client secrets of
 * identity providers and the targets of short links. Everything that only has to be compared is
 * hashed instead.
 *
 * The result is [PREFIX], followed by the Base64 encoded, random initialization vector and the
 * encrypted text. AES-GCM detects if a value was changed or encrypted with another key. Changing
 * `FLAVORMATE_DB_ENCRYPTION_KEY` makes existing values unreadable.
 */
@ApplicationScoped
class EncryptionService(
  flavorMateProperties: FlavorMateProperties,
) {
  companion object {
    const val ENCRYPTION_ALGO: String = "AES/GCM/NoPadding"
    const val IV_SIZE: Int = 12
    const val TAG_BITS: Int = 128

    /** Not part of the Base64 alphabet, so older values cannot start with it */
    const val PREFIX: String = "gcm:"
    const val HASH_ALGO: String = "HmacSHA256"
  }

  private var key: SecretKeySpec

  init {
    val decodedKey = Base64.getDecoder().decode(flavorMateProperties.database().encryptionKey())
    this.key = SecretKeySpec(decodedKey, "AES")
  }

  fun encrypt(plaintext: String): String {
    try {
      val cipher = Cipher.getInstance(ENCRYPTION_ALGO)
      val iv = ByteArray(IV_SIZE)
      val random = SecureRandom()
      random.nextBytes(iv)

      val spec = GCMParameterSpec(TAG_BITS, iv)
      cipher.init(Cipher.ENCRYPT_MODE, key, spec)
      val ciphertext = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))

      val result = ByteArray(iv.size + ciphertext.size)
      System.arraycopy(iv, 0, result, 0, iv.size)
      System.arraycopy(ciphertext, 0, result, iv.size, ciphertext.size)

      return PREFIX + Base64.getEncoder().encodeToString(result)
    } catch (e: Exception) {
      throw IllegalStateException("Encryption failed", e)
    }
  }

  /**
   * Hashes values that are too short for a plain hash, because all of them could be tried out. This
   * is not possible without the key.
   */
  fun hash(plaintext: String): String {
    val mac = Mac.getInstance(HASH_ALGO)
    mac.init(SecretKeySpec(key.encoded, HASH_ALGO))

    return HexFormat.of().formatHex(mac.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8)))
  }

  fun decrypt(encrypted: String?): String {
    try {
      require(encrypted != null && encrypted.startsWith(PREFIX)) { "Unknown format" }

      val data = Base64.getDecoder().decode(encrypted.removePrefix(PREFIX))
      val iv = data.copyOfRange(0, IV_SIZE)
      val ciphertext = data.copyOfRange(IV_SIZE, data.size)

      val cipher = Cipher.getInstance(ENCRYPTION_ALGO)
      val spec = GCMParameterSpec(TAG_BITS, iv)
      cipher.init(Cipher.DECRYPT_MODE, key, spec)
      val plaintext = cipher.doFinal(ciphertext)

      return String(plaintext, StandardCharsets.UTF_8)
    } catch (e: Exception) {
      throw IllegalStateException("Decryption failed", e)
    }
  }
}
