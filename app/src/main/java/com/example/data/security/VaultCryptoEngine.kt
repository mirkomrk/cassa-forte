package com.example.data.security

import java.security.SecureRandom
import java.util.Arrays
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class WrappedKeyBlob(
  val ciphertextHex: String,
  val ivHex: String,
)

object VaultCryptoEngine {
  private const val KEY_SIZE_BYTES = 32 // 256-bit Master DEK & KEK
  private const val SALT_SIZE_BYTES = 16
  private const val GCM_IV_BYTES = 12
  private const val GCM_TAG_BITS = 128
  private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
  private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
  private const val RECOVERY_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"
  private const val RECOVERY_CODE_LENGTH = 24
  const val DEFAULT_PBKDF2_ITERATIONS = 210_000

  private val secureRandom = SecureRandom()

  fun generateMasterKey(): ByteArray =
    ByteArray(KEY_SIZE_BYTES).also { secureRandom.nextBytes(it) }

  fun generateSalt(): ByteArray =
    ByteArray(SALT_SIZE_BYTES).also { secureRandom.nextBytes(it) }

  fun generateRecoveryCode(): String {
    val chars = CharArray(RECOVERY_CODE_LENGTH) {
      RECOVERY_ALPHABET[secureRandom.nextInt(RECOVERY_ALPHABET.length)]
    }
    return buildString(RECOVERY_CODE_LENGTH + 5) {
      chars.forEachIndexed { index, ch ->
        if (index > 0 && index % 4 == 0) append('-')
        append(ch)
      }
      Arrays.fill(chars, '\u0000')
    }
  }

  fun findInvalidRecoveryChars(input: String): List<Char> =
    input
      .uppercase()
      .filter { ch -> ch != '-' && !ch.isWhitespace() && ch !in RECOVERY_ALPHABET }
      .toList()
      .distinct()

  fun countValidRecoveryChars(input: String): Int =
    input
      .uppercase()
      .count { ch -> ch in RECOVERY_ALPHABET }

  fun normalizeRecoveryCode(input: String): CharArray {
    val cleaned =
      input
        .uppercase()
        .filter { it in RECOVERY_ALPHABET }
    return cleaned.toCharArray()
  }

  fun deriveKeyFromSecret(
    secret: CharArray,
    salt: ByteArray,
    iterations: Int = DEFAULT_PBKDF2_ITERATIONS,
  ): ByteArray {
    val spec = PBEKeySpec(secret, salt, iterations, KEY_SIZE_BYTES * 8)
    return try {
      SecretKeyFactory.getInstance(PBKDF2_ALGORITHM).generateSecret(spec).encoded
    } finally {
      spec.clearPassword()
    }
  }

  fun encryptBytes(
    plaintext: ByteArray,
    key: ByteArray,
    aad: ByteArray? = null,
  ): WrappedKeyBlob {
    val iv = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }
    val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
    val secretKey = SecretKeySpec(key, "AES")
    cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
    if (aad != null && aad.isNotEmpty()) {
      cipher.updateAAD(aad)
    }
    val ciphertext = cipher.doFinal(plaintext)
    return WrappedKeyBlob(
      ciphertextHex = ciphertext.toHexString(),
      ivHex = iv.toHexString(),
    )
  }

  fun decryptBytes(
    wrapped: WrappedKeyBlob,
    key: ByteArray,
    aad: ByteArray? = null,
  ): ByteArray? =
    runCatching {
      val iv = wrapped.ivHex.hexToByteArray()
      val ciphertext = wrapped.ciphertextHex.hexToByteArray()
      val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
      val secretKey = SecretKeySpec(key, "AES")
      cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
      if (aad != null && aad.isNotEmpty()) {
        cipher.updateAAD(aad)
      }
      cipher.doFinal(ciphertext)
    }.getOrNull()

  fun encryptUtf8(
    plaintext: String,
    key: ByteArray,
    aad: String? = null,
  ): WrappedKeyBlob =
    encryptBytes(
      plaintext = plaintext.toByteArray(Charsets.UTF_8),
      key = key,
      aad = aad?.toByteArray(Charsets.UTF_8),
    )

  fun decryptUtf8(
    wrapped: WrappedKeyBlob,
    key: ByteArray,
    aad: String? = null,
  ): String? =
    decryptBytes(
      wrapped = wrapped,
      key = key,
      aad = aad?.toByteArray(Charsets.UTF_8),
    )?.toString(Charsets.UTF_8)

  fun wrapMasterKey(
    masterKey: ByteArray,
    kek: ByteArray,
    aad: ByteArray? = null,
  ): WrappedKeyBlob = encryptBytes(masterKey, kek, aad)

  fun unwrapMasterKey(
    wrapped: WrappedKeyBlob,
    kek: ByteArray,
    aad: ByteArray? = null,
  ): ByteArray? = decryptBytes(wrapped, kek, aad)

  fun serializePattern(nodes: List<Int>): CharArray =
    nodes.joinToString(separator = "-").toCharArray()

  fun wipe(vararg arrays: ByteArray) {
    arrays.forEach { Arrays.fill(it, 0.toByte()) }
  }

  fun wipe(chars: CharArray) {
    Arrays.fill(chars, '\u0000')
  }

  fun ByteArray.toHexString(): String {
    val hexChars = "0123456789abcdef"
    val out = StringBuilder(size * 2)
    for (byte in this) {
      val v = byte.toInt() and 0xFF
      out.append(hexChars[v ushr 4])
      out.append(hexChars[v and 0x0F])
    }
    return out.toString()
  }

  fun String.hexToByteArray(): ByteArray {
    require(length % 2 == 0) { "Invalid hex length" }
    return ByteArray(length / 2) { index ->
      val hi = Character.digit(this[index * 2], 16)
      val lo = Character.digit(this[index * 2 + 1], 16)
      require(hi >= 0 && lo >= 0) { "Invalid hex character" }
      ((hi shl 4) or lo).toByte()
    }
  }
}
