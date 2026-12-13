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

  fun encryptRawBytes(
    plaintext: ByteArray,
    key: ByteArray,
    aad: ByteArray? = null,
  ): ByteArray {
    val iv = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }
    val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
    val secretKey = SecretKeySpec(key, "AES")
    cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
    if (aad != null && aad.isNotEmpty()) {
      cipher.updateAAD(aad)
    }
    val ciphertext = cipher.doFinal(plaintext)
    val packed = ByteArray(iv.size + ciphertext.size)
    System.arraycopy(iv, 0, packed, 0, iv.size)
    System.arraycopy(ciphertext, 0, packed, iv.size, ciphertext.size)
    return packed
  }

  fun decryptRawBytes(
    packed: ByteArray,
    key: ByteArray,
    aad: ByteArray? = null,
  ): ByteArray? =
    runCatching {
      if (packed.size <= GCM_IV_BYTES) return null
      val iv = packed.copyOfRange(0, GCM_IV_BYTES)
      val ciphertext = packed.copyOfRange(GCM_IV_BYTES, packed.size)
      val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
      val secretKey = SecretKeySpec(key, "AES")
      cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
      if (aad != null && aad.isNotEmpty()) {
        cipher.updateAAD(aad)
      }
      cipher.doFinal(ciphertext)
    }.getOrNull()

  fun encodeBase64(data: ByteArray): String {
    if (data.isEmpty()) return ""
    val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    val out = StringBuilder(((data.size + 2) / 3) * 4)
    var i = 0
    while (i < data.size) {
      val b0 = data[i].toInt() and 0xFF
      val hasB1 = i + 1 < data.size
      val hasB2 = i + 2 < data.size
      val b1 = if (hasB1) data[i + 1].toInt() and 0xFF else 0
      val b2 = if (hasB2) data[i + 2].toInt() and 0xFF else 0
      val triple = (b0 shl 16) or (b1 shl 8) or b2
      out.append(alphabet[(triple ushr 18) and 0x3F])
      out.append(alphabet[(triple ushr 12) and 0x3F])
      out.append(if (hasB1) alphabet[(triple ushr 6) and 0x3F] else '=')
      out.append(if (hasB2) alphabet[triple and 0x3F] else '=')
      i += 3
    }
    return out.toString()
  }

  fun decodeBase64(encoded: String): ByteArray? {
    if (encoded.isEmpty()) return ByteArray(0)
    val cleaned = encoded.trim()
    if (cleaned.length % 4 != 0) return null
    val padding =
      when {
        cleaned.endsWith("==") -> 2
        cleaned.endsWith("=") -> 1
        else -> 0
      }
    val out = ByteArray((cleaned.length / 4) * 3 - padding)
    var outIdx = 0
    var i = 0
    while (i < cleaned.length) {
      val c0 = decodeBase64Char(cleaned[i])
      val c1 = decodeBase64Char(cleaned[i + 1])
      val c2Char = cleaned[i + 2]
      val c3Char = cleaned[i + 3]
      val c2 = if (c2Char == '=') 0 else decodeBase64Char(c2Char)
      val c3 = if (c3Char == '=') 0 else decodeBase64Char(c3Char)
      if (c0 < 0 || c1 < 0 || c2 < 0 || c3 < 0) return null
      if (c2Char == '=' && c3Char != '=') return null
      if ((c2Char == '=' || c3Char == '=') && i + 4 < cleaned.length) return null
      val triple = (c0 shl 18) or (c1 shl 12) or (c2 shl 6) or c3
      if (outIdx < out.size) out[outIdx++] = ((triple ushr 16) and 0xFF).toByte()
      if (c2Char != '=' && outIdx < out.size) out[outIdx++] = ((triple ushr 8) and 0xFF).toByte()
      if (c3Char != '=' && outIdx < out.size) out[outIdx++] = (triple and 0xFF).toByte()
      i += 4
    }
    return out
  }

  private fun decodeBase64Char(ch: Char): Int =
    when (ch) {
      in 'A'..'Z' -> ch - 'A'
      in 'a'..'z' -> ch - 'a' + 26
      in '0'..'9' -> ch - '0' + 52
      '+' -> 62
      '/' -> 63
      else -> -1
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
