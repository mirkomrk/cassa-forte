package com.example.data.security

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import androidx.biometric.BiometricManager
import com.example.data.security.VaultCryptoEngine.hexToByteArray
import com.example.data.security.VaultCryptoEngine.toHexString
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class BiometricKeyManager(context: Context) {
  private val appContext = context.applicationContext

  fun isStrongBiometricAvailable(): Boolean {
    val biometricManager = BiometricManager.from(appContext)
    return biometricManager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
      BiometricManager.BIOMETRIC_SUCCESS
  }

  fun createEnrollCipher(): Cipher? =
    runCatching {
      val secretKey = generateOrReplaceBiometricKey()
      Cipher.getInstance(TRANSFORMATION).apply {
        init(Cipher.ENCRYPT_MODE, secretKey)
      }
    }.getOrNull()

  fun createUnlockCipher(ivHex: String): Cipher? {
    if (ivHex.isBlank()) return null
    return runCatching {
      val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
      val secretKey = keyStore.getKey(KEY_ALIAS, null) as? SecretKey ?: return null
      val iv = ivHex.hexToByteArray()
      Cipher.getInstance(TRANSFORMATION).apply {
        init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
      }
    }.getOrElse { error ->
      if (error is KeyPermanentlyInvalidatedException) {
        deleteBiometricKey()
      }
      null
    }
  }

  fun wrapWithAuthenticatedCipher(masterKey: ByteArray, cipher: Cipher): WrappedKeyBlob {
    val ciphertext = cipher.doFinal(masterKey)
    val iv = cipher.iv
    return WrappedKeyBlob(
      ciphertextHex = ciphertext.toHexString(),
      ivHex = iv.toHexString(),
    )
  }

  fun unwrapWithAuthenticatedCipher(wrapped: WrappedKeyBlob, cipher: Cipher): ByteArray? =
    runCatching {
      val ciphertext = wrapped.ciphertextHex.hexToByteArray()
      cipher.doFinal(ciphertext)
    }.getOrNull()

  fun deleteBiometricKey() {
    runCatching {
      val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
      if (keyStore.containsAlias(KEY_ALIAS)) {
        keyStore.deleteEntry(KEY_ALIAS)
      }
    }
  }

  private fun generateOrReplaceBiometricKey(): SecretKey {
    deleteBiometricKey()
    val keyGenerator =
      KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
    val builder =
      KeyGenParameterSpec.Builder(
          KEY_ALIAS,
          KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .setUserAuthenticationRequired(true)
        .setInvalidatedByBiometricEnrollment(true)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
    } else {
      @Suppress("DEPRECATION")
      builder.setUserAuthenticationValidityDurationSeconds(-1)
    }

    keyGenerator.init(builder.build())
    return keyGenerator.generateKey()
  }

  private companion object {
    const val ANDROID_KEYSTORE = "AndroidKeyStore"
    const val KEY_ALIAS = "vault_biometric_dek_wrapper"
    const val TRANSFORMATION = "AES/GCM/NoPadding"
    const val GCM_TAG_BITS = 128
  }
}
