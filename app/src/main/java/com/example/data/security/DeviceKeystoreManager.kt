package com.example.data.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.example.data.security.VaultCryptoEngine.hexToByteArray
import com.example.data.security.VaultCryptoEngine.toHexString
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

sealed interface KeySealResult {
  data class Success(val blob: WrappedKeyBlob) : KeySealResult
  data object KeyLostOrCorrupted : KeySealResult
}

interface KeySealProvider {
  fun hasSealKey(): Boolean
  fun sealBlob(blob: WrappedKeyBlob, aad: String): WrappedKeyBlob?
  fun unsealBlob(sealed: WrappedKeyBlob, aad: String): KeySealResult
  fun resetSealKey()
}

class PassthroughKeySealProvider : KeySealProvider {
  private var keyPresent = true

  override fun hasSealKey(): Boolean = keyPresent

  override fun sealBlob(blob: WrappedKeyBlob, aad: String): WrappedKeyBlob {
    keyPresent = true
    return blob
  }

  override fun unsealBlob(sealed: WrappedKeyBlob, aad: String): KeySealResult =
    if (keyPresent) KeySealResult.Success(sealed) else KeySealResult.KeyLostOrCorrupted

  override fun resetSealKey() {
    keyPresent = true
  }

  fun simulateKeyLoss() {
    keyPresent = false
  }
}

class AndroidKeystoreSealProvider : KeySealProvider {
  override fun hasSealKey(): Boolean =
    runCatching {
      val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
      ks.containsAlias(KEY_ALIAS)
    }.getOrDefault(false)

  override fun sealBlob(blob: WrappedKeyBlob, aad: String): WrappedKeyBlob? =
    runCatching {
      val key = getOrCreateKey()
      val payload = "${blob.ciphertextHex}$SEPARATOR${blob.ivHex}".toByteArray(Charsets.UTF_8)
      val cipher = Cipher.getInstance(TRANSFORMATION)
      cipher.init(Cipher.ENCRYPT_MODE, key)
      cipher.updateAAD(aad.toByteArray(Charsets.UTF_8))
      val ciphertext = cipher.doFinal(payload)
      WrappedKeyBlob(
        ciphertextHex = ciphertext.toHexString(),
        ivHex = cipher.iv.toHexString(),
      )
    }.getOrNull()

  override fun unsealBlob(sealed: WrappedKeyBlob, aad: String): KeySealResult {
    return runCatching {
      val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
      val key = ks.getKey(KEY_ALIAS, null) as? SecretKey
        ?: return KeySealResult.KeyLostOrCorrupted
      val cipher = Cipher.getInstance(TRANSFORMATION)
      val iv = sealed.ivHex.hexToByteArray()
      cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
      cipher.updateAAD(aad.toByteArray(Charsets.UTF_8))
      val plain = cipher.doFinal(sealed.ciphertextHex.hexToByteArray()).toString(Charsets.UTF_8)
      val parts = plain.split(SEPARATOR)
      if (parts.size != 2) return KeySealResult.KeyLostOrCorrupted
      KeySealResult.Success(WrappedKeyBlob(ciphertextHex = parts[0], ivHex = parts[1]))
    }.getOrElse { KeySealResult.KeyLostOrCorrupted }
  }

  override fun resetSealKey() {
    runCatching {
      val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
      if (ks.containsAlias(KEY_ALIAS)) {
        ks.deleteEntry(KEY_ALIAS)
      }
    }
  }

  private fun getOrCreateKey(): SecretKey {
    val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
    if (existing != null) return existing

    val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
    val spec =
      KeyGenParameterSpec.Builder(
          KEY_ALIAS,
          KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .setRandomizedEncryptionRequired(true)
        .build()
    generator.init(spec)
    return generator.generateKey()
  }

  private companion object {
    const val ANDROID_KEYSTORE = "AndroidKeyStore"
    const val KEY_ALIAS = "vault_device_seal_key"
    const val TRANSFORMATION = "AES/GCM/NoPadding"
    const val GCM_TAG_BITS = 128
    const val SEPARATOR = "|"
  }
}
