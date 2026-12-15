package com.example.data.security

import java.security.SecureRandom
import kotlin.math.log2
import kotlin.math.roundToInt

enum class PasswordStrengthLevel {
  WEAK,
  FAIR,
  STRONG,
  VERY_STRONG,
}

data class PasswordStrengthResult(
  val level: PasswordStrengthLevel,
  val entropyBits: Int,
  val progress: Float,
)

data class PasswordGeneratorConfig(
  val length: Int = PasswordGeneratorEngine.DEFAULT_LENGTH,
  val includeUppercase: Boolean = true,
  val includeLowercase: Boolean = true,
  val includeDigits: Boolean = true,
  val includeSymbols: Boolean = true,
  val excludeAmbiguous: Boolean = false,
) {
  val activePoolsCount: Int
    get() =
      listOf(includeUppercase, includeLowercase, includeDigits, includeSymbols).count { it }

  fun sanitized(): PasswordGeneratorConfig {
    val clampedLength =
      length.coerceIn(PasswordGeneratorEngine.MIN_LENGTH, PasswordGeneratorEngine.MAX_LENGTH)
    return if (activePoolsCount == 0) {
      copy(length = clampedLength, includeLowercase = true)
    } else {
      copy(length = clampedLength)
    }
  }
}

object PasswordGeneratorEngine {
  const val MIN_LENGTH = 8
  const val MAX_LENGTH = 64
  const val DEFAULT_LENGTH = 18

  const val UPPERCASE_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
  const val LOWERCASE_CHARS = "abcdefghijklmnopqrstuvwxyz"
  const val DIGIT_CHARS = "0123456789"
  const val SYMBOL_CHARS = "!@#\$%^&*()-_=+[]{}?~"
  val AMBIGUOUS_CHARS = setOf('0', 'O', '1', 'l', 'I')

  private val secureRandom = SecureRandom()

  fun generate(config: PasswordGeneratorConfig = PasswordGeneratorConfig()): String {
    val clean = config.sanitized()
    val pools = buildPools(clean)
    val combined = pools.joinToString(separator = "")
    val result = CharArray(clean.length)

    var index = 0
    for (pool in pools) {
      if (index >= clean.length) break
      result[index] = pool[secureRandom.nextInt(pool.length)]
      index++
    }
    while (index < clean.length) {
      result[index] = combined[secureRandom.nextInt(combined.length)]
      index++
    }

    // Fisher-Yates shuffle using CSPRNG
    for (i in result.lastIndex downTo 1) {
      val j = secureRandom.nextInt(i + 1)
      val tmp = result[i]
      result[i] = result[j]
      result[j] = tmp
    }
    return String(result)
  }

  fun evaluateStrength(password: String): PasswordStrengthResult {
    if (password.isEmpty()) {
      return PasswordStrengthResult(
        level = PasswordStrengthLevel.WEAK,
        entropyBits = 0,
        progress = 0f,
      )
    }
    var hasLower = false
    var hasUpper = false
    var hasDigit = false
    var hasSymbol = false
    var hasOtherUnicode = false

    for (ch in password) {
      when {
        ch in 'a'..'z' -> hasLower = true
        ch in 'A'..'Z' -> hasUpper = true
        ch in '0'..'9' -> hasDigit = true
        ch.code in 33..126 -> hasSymbol = true
        else -> hasOtherUnicode = true
      }
    }

    var poolSize = 0
    if (hasLower) poolSize += 26
    if (hasUpper) poolSize += 26
    if (hasDigit) poolSize += 10
    if (hasSymbol) poolSize += SYMBOL_CHARS.length
    if (hasOtherUnicode) poolSize += 32
    val effectivePool = poolSize.coerceAtLeast(1)

    val entropyBits = (password.length * log2(effectivePool.toDouble())).roundToInt().coerceAtLeast(0)
    val level =
      when {
        password.length < 8 || entropyBits < 40 -> PasswordStrengthLevel.WEAK
        entropyBits < 64 -> PasswordStrengthLevel.FAIR
        entropyBits < 90 -> PasswordStrengthLevel.STRONG
        else -> PasswordStrengthLevel.VERY_STRONG
      }
    val progress =
      when (level) {
        PasswordStrengthLevel.WEAK -> 0.25f
        PasswordStrengthLevel.FAIR -> 0.52f
        PasswordStrengthLevel.STRONG -> 0.78f
        PasswordStrengthLevel.VERY_STRONG -> 1f
      }
    return PasswordStrengthResult(
      level = level,
      entropyBits = entropyBits,
      progress = progress,
    )
  }

  private fun buildPools(config: PasswordGeneratorConfig): List<String> {
    fun filterPool(raw: String): String =
      if (!config.excludeAmbiguous) raw
      else raw.filterNot { it in AMBIGUOUS_CHARS }

    val pools = mutableListOf<String>()
    if (config.includeUppercase) pools.add(filterPool(UPPERCASE_CHARS))
    if (config.includeLowercase) pools.add(filterPool(LOWERCASE_CHARS))
    if (config.includeDigits) pools.add(filterPool(DIGIT_CHARS))
    if (config.includeSymbols) pools.add(filterPool(SYMBOL_CHARS))
    return pools.filter { it.isNotEmpty() }.ifEmpty { listOf(filterPool(LOWERCASE_CHARS)) }
  }
}
