package com.example

import com.example.data.InMemoryCredentialRepository
import com.example.data.security.PasswordGeneratorConfig
import com.example.data.security.PasswordGeneratorEngine
import com.example.data.security.PasswordStrengthLevel
import com.example.ui.viewmodel.AddCredentialViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PasswordGeneratorTest {
  private val testDispatcher = UnconfinedTestDispatcher()

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun `generate respects length bounds and guarantees selected character pools`() {
    val tooShort = PasswordGeneratorEngine.generate(PasswordGeneratorConfig(length = 2))
    assertEquals(PasswordGeneratorEngine.MIN_LENGTH, tooShort.length)

    val tooLong = PasswordGeneratorEngine.generate(PasswordGeneratorConfig(length = 128))
    assertEquals(PasswordGeneratorEngine.MAX_LENGTH, tooLong.length)

    val fullConfig =
      PasswordGeneratorConfig(
        length = 20,
        includeUppercase = true,
        includeLowercase = true,
        includeDigits = true,
        includeSymbols = true,
      )
    val generated = PasswordGeneratorEngine.generate(fullConfig)
    assertEquals(20, generated.length)
    assertTrue(generated.any { it in PasswordGeneratorEngine.UPPERCASE_CHARS })
    assertTrue(generated.any { it in PasswordGeneratorEngine.LOWERCASE_CHARS })
    assertTrue(generated.any { it in PasswordGeneratorEngine.DIGIT_CHARS })
    assertTrue(generated.any { it in PasswordGeneratorEngine.SYMBOL_CHARS })
  }

  @Test
  fun `generate excludes ambiguous characters when configured and falls back cleanly if all pools disabled`() {
    val noAmbiguousConfig =
      PasswordGeneratorConfig(
        length = 48,
        includeUppercase = true,
        includeLowercase = true,
        includeDigits = true,
        includeSymbols = true,
        excludeAmbiguous = true,
      )
    repeat(10) {
      val pw = PasswordGeneratorEngine.generate(noAmbiguousConfig)
      assertFalse(pw.any { it in PasswordGeneratorEngine.AMBIGUOUS_CHARS })
    }

    val emptyPoolsConfig =
      PasswordGeneratorConfig(
        length = 14,
        includeUppercase = false,
        includeLowercase = false,
        includeDigits = false,
        includeSymbols = false,
      )
    val fallback = PasswordGeneratorEngine.generate(emptyPoolsConfig)
    assertEquals(14, fallback.length)
    assertTrue(fallback.all { it in PasswordGeneratorEngine.LOWERCASE_CHARS })

    val sampleA = PasswordGeneratorEngine.generate()
    val sampleB = PasswordGeneratorEngine.generate()
    assertNotEquals(sampleA, sampleB)
  }

  @Test
  fun `evaluateStrength classifies empty weak fair strong and very strong passwords`() {
    val empty = PasswordGeneratorEngine.evaluateStrength("")
    assertEquals(PasswordStrengthLevel.WEAK, empty.level)
    assertEquals(0, empty.entropyBits)

    val weak = PasswordGeneratorEngine.evaluateStrength("abc12")
    assertEquals(PasswordStrengthLevel.WEAK, weak.level)

    val fair = PasswordGeneratorEngine.evaluateStrength("abcdefghij")
    assertEquals(PasswordStrengthLevel.FAIR, fair.level)

    val strong = PasswordGeneratorEngine.evaluateStrength("Abc123!xyz45")
    assertTrue(
      strong.level == PasswordStrengthLevel.STRONG ||
        strong.level == PasswordStrengthLevel.VERY_STRONG
    )

    val veryStrong = PasswordGeneratorEngine.evaluateStrength(PasswordGeneratorEngine.generate(PasswordGeneratorConfig(length = 24)))
    assertEquals(PasswordStrengthLevel.VERY_STRONG, veryStrong.level)
    assertTrue(veryStrong.entropyBits >= 90)
  }

  @Test
  fun `AddCredentialViewModel applyGeneratedPassword sets password and reveals field`() =
    runTest(testDispatcher) {
      val repository = InMemoryCredentialRepository(emptyList())
      val addVm = AddCredentialViewModel(repository)

      val generated = PasswordGeneratorEngine.generate()
      addVm.applyGeneratedPassword(generated)

      assertEquals(generated, addVm.uiState.value.password)
      assertTrue(addVm.uiState.value.isPasswordVisible)
      assertFalse(addVm.uiState.value.showValidationError)
    }
}
