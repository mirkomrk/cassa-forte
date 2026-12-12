package com.example

import com.example.data.InMemoryAppPreferencesRepository
import com.example.data.security.AuthUnlockResult
import com.example.data.security.InMemoryAuthStorage
import com.example.data.security.VaultAuthRepository
import com.example.data.security.VaultCryptoEngine
import com.example.data.security.VaultCryptoEngine.toHexString
import com.example.data.security.VaultGateState
import com.example.data.security.VaultSessionManager
import com.example.ui.viewmodel.AuthViewModel
import com.example.ui.viewmodel.SecurityAction
import com.example.ui.viewmodel.SecurityModalStage
import com.example.ui.viewmodel.SettingsViewModel
import com.example.ui.viewmodel.SetupStep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VaultAuthTest {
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
  fun `crypto engine wraps and unwraps master key and rejects wrong secret`() {
    val masterKey = VaultCryptoEngine.generateMasterKey()
    val salt = VaultCryptoEngine.generateSalt()
    val rightKek = VaultCryptoEngine.deriveKeyFromSecret("4829".toCharArray(), salt, iterations = 1_000)
    val wrongKek = VaultCryptoEngine.deriveKeyFromSecret("9999".toCharArray(), salt, iterations = 1_000)

    val wrapped = VaultCryptoEngine.wrapMasterKey(masterKey, rightKek)
    val unwrapped = VaultCryptoEngine.unwrapMasterKey(wrapped, rightKek)
    val failed = VaultCryptoEngine.unwrapMasterKey(wrapped, wrongKek)

    assertNotNull(unwrapped)
    assertArrayEquals(masterKey, unwrapped)
    assertNull(failed)
  }

  @Test
  fun `initial setup stores wrapped DEK never plaintext PIN and unlocks via PIN and pattern`() =
    runTest(testDispatcher) {
      val storage = InMemoryAuthStorage()
      val repo = VaultAuthRepository(storage = storage, pbkdf2Iterations = 1_000)

      assertFalse(repo.isConfigured.value)

      val pin = "2580"
      val pattern = listOf(0, 1, 2, 5, 8)
      val initialMasterKey = repo.setupInitialAuth(pin.toCharArray(), pattern)

      assertTrue(repo.isConfigured.value)
      assertTrue(repo.isPatternEnabled.value)

      // Ensure plaintext PIN and pattern do not appear anywhere in storage
      assertFalse(storage.getString("pin_wrapped_dek").orEmpty().contains(pin))
      assertFalse(storage.getString("pin_salt").orEmpty().contains(pin))
      assertFalse(storage.getString("pattern_wrapped_dek").orEmpty().contains("0-1-2-5-8"))

      val pinUnlock = repo.verifyPinAndUnwrap(pin.toCharArray())
      assertTrue(pinUnlock is AuthUnlockResult.Success)
      assertArrayEquals(initialMasterKey, (pinUnlock as AuthUnlockResult.Success).masterKey)

      val patternUnlock = repo.verifyPatternAndUnwrap(pattern)
      assertTrue(patternUnlock is AuthUnlockResult.Success)
      assertArrayEquals(initialMasterKey, (patternUnlock as AuthUnlockResult.Success).masterKey)
    }

  @Test
  fun `changing PIN invalidates old PIN and preserves exact same DEK`() =
    runTest(testDispatcher) {
      val storage = InMemoryAuthStorage()
      val repo = VaultAuthRepository(storage = storage, pbkdf2Iterations = 1_000)
      val originalKey = repo.setupInitialAuth("1234".toCharArray(), patternNodes = listOf(0, 4, 8, 7))
      val originalKeyHex = originalKey.toHexString()

      val changed = repo.changePin(originalKey, "7391".toCharArray())
      assertTrue(changed)

      assertTrue(repo.verifyPinAndUnwrap("1234".toCharArray()) is AuthUnlockResult.Failed)

      val newUnlock = repo.verifyPinAndUnwrap("7391".toCharArray())
      assertTrue(newUnlock is AuthUnlockResult.Success)
      assertEquals(originalKeyHex, (newUnlock as AuthUnlockResult.Success).masterKey.toHexString())

      // Pattern still unwraps the exact same DEK
      val patternUnlock = repo.verifyPatternAndUnwrap(listOf(0, 4, 8, 7))
      assertTrue(patternUnlock is AuthUnlockResult.Success)
      assertEquals(originalKeyHex, (patternUnlock as AuthUnlockResult.Success).masterKey.toHexString())
    }

  @Test
  fun `enabling updating and disabling pattern keeps PIN and DEK intact`() =
    runTest(testDispatcher) {
      val storage = InMemoryAuthStorage()
      val repo = VaultAuthRepository(storage = storage, pbkdf2Iterations = 1_000)
      val dek = repo.setupInitialAuth("4455".toCharArray(), patternNodes = null)

      assertFalse(repo.isPatternEnabled.value)

      assertTrue(repo.setOrChangePattern(dek, listOf(2, 4, 6, 7)))
      assertTrue(repo.isPatternEnabled.value)

      val patternRes = repo.verifyPatternAndUnwrap(listOf(2, 4, 6, 7))
      assertTrue(patternRes is AuthUnlockResult.Success)
      assertArrayEquals(dek, (patternRes as AuthUnlockResult.Success).masterKey)

      repo.disablePattern()
      assertFalse(repo.isPatternEnabled.value)
      assertTrue(repo.verifyPatternAndUnwrap(listOf(2, 4, 6, 7)) is AuthUnlockResult.Failed)

      // PIN still works
      val pinRes = repo.verifyPinAndUnwrap("4455".toCharArray())
      assertTrue(pinRes is AuthUnlockResult.Success)
      assertArrayEquals(dek, (pinRes as AuthUnlockResult.Success).masterKey)
    }

  @Test
  fun `progressive lockout delays escalate on failed attempts and reset on valid unlock`() =
    runTest(testDispatcher) {
      var nowMillis = 100_000L
      val storage = InMemoryAuthStorage()
      val repo =
        VaultAuthRepository(
          storage = storage,
          pbkdf2Iterations = 1_000,
          clock = { nowMillis },
        )
      repo.setupInitialAuth("9012".toCharArray())

      // Attempt 1 & 2: immediate failure (0s delay)
      val r1 = repo.verifyPinAndUnwrap("0000".toCharArray())
      assertTrue(r1 is AuthUnlockResult.Failed)
      assertEquals(1, (r1 as AuthUnlockResult.Failed).failedAttempts)

      val r2 = repo.verifyPinAndUnwrap("0000".toCharArray())
      assertTrue(r2 is AuthUnlockResult.Failed)
      assertEquals(2, (r2 as AuthUnlockResult.Failed).failedAttempts)

      // Attempt 3: 10s lockout
      val r3 = repo.verifyPinAndUnwrap("0000".toCharArray())
      assertTrue(r3 is AuthUnlockResult.LockedOut)
      assertEquals(10L, (r3 as AuthUnlockResult.LockedOut).remainingSeconds)

      // Even correct PIN is blocked during cooldown
      val blockedRightPin = repo.verifyPinAndUnwrap("9012".toCharArray())
      assertTrue(blockedRightPin is AuthUnlockResult.LockedOut)

      // Advance clock past 10s -> Attempt 4 wrong -> 30s lockout
      nowMillis += 10_500L
      val r4 = repo.verifyPinAndUnwrap("0000".toCharArray())
      assertTrue(r4 is AuthUnlockResult.LockedOut)
      assertEquals(30L, (r4 as AuthUnlockResult.LockedOut).remainingSeconds)

      // Advance clock past 30s -> valid PIN succeeds and resets failure count
      nowMillis += 31_000L
      val success = repo.verifyPinAndUnwrap("9012".toCharArray())
      assertTrue(success is AuthUnlockResult.Success)
      assertEquals(0, repo.failedAttempts.value)
      assertEquals(0L, repo.remainingLockoutSeconds())
    }

  @Test
  fun `session manager locks on inactivity timeout and background duration`() =
    runTest(testDispatcher) {
      var nowMillis = 1_000_000L
      val storage = InMemoryAuthStorage()
      val repo =
        VaultAuthRepository(
          storage = storage,
          pbkdf2Iterations = 1_000,
          clock = { nowMillis },
        )
      val session = VaultSessionManager(authRepository = repo, clock = { nowMillis })

      assertEquals(VaultGateState.NEEDS_SETUP, session.gateState.value)

      val key = repo.setupInitialAuth("1122".toCharArray())
      repo.setAutoLock(enabled = true, timeoutSeconds = 30)
      session.unlockWithKey(key)
      assertEquals(VaultGateState.UNLOCKED, session.gateState.value)

      // Activity at +20s resets inactivity timer
      nowMillis += 20_000L
      session.recordUserInteraction()
      session.checkInactivityTimeout()
      assertEquals(VaultGateState.UNLOCKED, session.gateState.value)

      // +25s more -> only 25s since interaction, still unlocked
      nowMillis += 25_000L
      session.checkInactivityTimeout()
      assertEquals(VaultGateState.UNLOCKED, session.gateState.value)

      // +6s more -> 31s since interaction -> auto-locked and master key wiped
      nowMillis += 6_000L
      session.checkInactivityTimeout()
      assertEquals(VaultGateState.LOCKED, session.gateState.value)
      assertNull(session.getMasterKeyCopy())

      // Unlock again and test backgrounding > timeout
      val reUnlocked = (repo.verifyPinAndUnwrap("1122".toCharArray()) as AuthUnlockResult.Success).masterKey
      session.unlockWithKey(reUnlocked)
      session.onAppBackgrounded()
      nowMillis += 35_000L
      session.onAppForegrounded()
      assertEquals(VaultGateState.LOCKED, session.gateState.value)
    }

  @Test
  fun `auth viewmodel mandatory setup validates confirmation and unlocks vault`() =
    runTest(testDispatcher) {
      val repo =
        VaultAuthRepository(
          storage = InMemoryAuthStorage(),
          pbkdf2Iterations = 1_000,
          cryptoDispatcher = testDispatcher,
        )
      val session = VaultSessionManager(repo)
      val authVm = AuthViewModel(repo, session)

      // Cannot advance with fewer than 4 digits
      "123".forEach { authVm.onSetupPinDigit(it) }
      authVm.onSetupPinConfirmStep()
      assertEquals(SetupStep.CREATE_PIN, authVm.setupState.value.step)
      assertNotNull(authVm.setupState.value.errorRes)

      // Valid 4-digit PIN -> Confirm step
      authVm.onSetupPinDigit('4')
      authVm.onSetupPinConfirmStep()
      assertEquals(SetupStep.CONFIRM_PIN, authVm.setupState.value.step)

      // Mismatch confirmation stays on CONFIRM_PIN with error
      "9999".forEach { authVm.onSetupPinDigit(it) }
      authVm.onSetupPinConfirmStep()
      assertEquals(SetupStep.CONFIRM_PIN, authVm.setupState.value.step)
      assertNotNull(authVm.setupState.value.errorRes)

      // Matching confirmation advances to optional methods
      "1234".forEach { authVm.onSetupPinDigit(it) }
      authVm.onSetupPinConfirmStep()
      assertEquals(SetupStep.OPTIONAL_METHODS, authVm.setupState.value.step)

      // Add optional pattern
      authVm.openSetupPatternDialog()
      authVm.onSetupPatternDrawn(listOf(0, 1, 4, 7))
      authVm.onSetupPatternDrawn(listOf(0, 1, 4, 7))
      assertTrue(authVm.setupState.value.isPatternConfigured)

      // Complete setup -> Vault unlocks and becomes configured
      authVm.completeSetup()
      assertTrue(repo.isConfigured.value)
      assertTrue(repo.isPatternEnabled.value)
      assertEquals(VaultGateState.UNLOCKED, session.gateState.value)
    }

  @Test
  fun `settings viewmodel requires prior authentication before changing PIN`() =
    runTest(testDispatcher) {
      val repo =
        VaultAuthRepository(
          storage = InMemoryAuthStorage(),
          pbkdf2Iterations = 1_000,
          cryptoDispatcher = testDispatcher,
        )
      val session = VaultSessionManager(repo)
      val key = repo.setupInitialAuth("1234".toCharArray())
      session.unlockWithKey(key)

      val settingsVm =
        SettingsViewModel(
          preferencesRepository = InMemoryAppPreferencesRepository(),
          authRepository = repo,
          sessionManager = session,
        )
      val collectJob = launch { settingsVm.uiState.collect() }

      settingsVm.openSecurityAction(SecurityAction.CHANGE_PIN)
      assertEquals(SecurityModalStage.VERIFY_IDENTITY, settingsVm.uiState.value.securityModal?.stage)

      // Wrong current PIN does NOT advance to ENTER_NEW_PIN
      "9999".forEach { settingsVm.onModalPinDigit(it) }
      settingsVm.onModalPinConfirm()
      assertEquals(SecurityModalStage.VERIFY_IDENTITY, settingsVm.uiState.value.securityModal?.stage)
      assertNotNull(settingsVm.uiState.value.securityModal?.errorRes)

      // Correct current PIN advances to ENTER_NEW_PIN
      "1234".forEach { settingsVm.onModalPinDigit(it) }
      settingsVm.onModalPinConfirm()
      assertEquals(SecurityModalStage.ENTER_NEW_PIN, settingsVm.uiState.value.securityModal?.stage)

      // Enter & confirm new PIN
      "5678".forEach { settingsVm.onModalPinDigit(it) }
      settingsVm.onModalPinConfirm()
      assertEquals(SecurityModalStage.CONFIRM_NEW_PIN, settingsVm.uiState.value.securityModal?.stage)

      "5678".forEach { settingsVm.onModalPinDigit(it) }
      settingsVm.onModalPinConfirm()

      assertNull(settingsVm.uiState.value.securityModal)
      assertTrue(repo.verifyPinAndUnwrap("5678".toCharArray()) is AuthUnlockResult.Success)
      assertTrue(repo.verifyPinAndUnwrap("1234".toCharArray()) is AuthUnlockResult.Failed)

      collectJob.cancel()
    }

  @Test
  fun `external picker grace prevents premature auto-lock while browsing gallery`() =
    runTest(testDispatcher) {
      var nowMillis = 2_000_000L
      val storage = InMemoryAuthStorage()
      val repo =
        VaultAuthRepository(
          storage = storage,
          pbkdf2Iterations = 1_000,
          clock = { nowMillis },
        )
      val session = VaultSessionManager(authRepository = repo, clock = { nowMillis })
      val key = repo.setupInitialAuth("1234".toCharArray())
      repo.setAutoLock(enabled = true, timeoutSeconds = 30)
      session.unlockWithKey(key)

      // Launch external gallery/photo picker
      session.beginExternalPicker()
      session.onAppBackgrounded()

      // Simulate user spending 2 minutes browsing gallery (> 30s auto-lock timeout)
      nowMillis += 120_000L
      session.checkInactivityTimeout()
      session.onAppForegrounded()

      assertEquals(VaultGateState.UNLOCKED, session.gateState.value)
      assertNotNull(session.getMasterKeyCopy())

      // Return picker result -> grace ends and fresh interaction window begins
      session.endExternalPicker()
      assertEquals(VaultGateState.UNLOCKED, session.gateState.value)

      // After picker closes, normal inactivity timeout applies again
      nowMillis += 31_000L
      session.checkInactivityTimeout()
      assertEquals(VaultGateState.LOCKED, session.gateState.value)
      assertNull(session.getMasterKeyCopy())

      // Also ensure exceeding 10-minute safety cap still locks
      val reUnlocked = (repo.verifyPinAndUnwrap("1234".toCharArray()) as AuthUnlockResult.Success).masterKey
      session.unlockWithKey(reUnlocked)
      session.beginExternalPicker()
      session.onAppBackgrounded()
      nowMillis += 11 * 60 * 1_000L
      session.onAppForegrounded()
      assertEquals(VaultGateState.LOCKED, session.gateState.value)
    }

  @Test
  fun `recovery code input flags unsupported chars 0 1 I O and avoids lockout penalty`() =
    runTest(testDispatcher) {
      val repo =
        VaultAuthRepository(
          storage = InMemoryAuthStorage(),
          pbkdf2Iterations = 1_000,
          cryptoDispatcher = testDispatcher,
        )
      val session = VaultSessionManager(repo)
      val masterKey = repo.setupInitialAuth("1234".toCharArray())
      val validCode = repo.generateAndSaveRecoveryCode(masterKey)
      val authVm = AuthViewModel(repo, session)

      authVm.openRecoveryModal()
      authVm.selectRecoveryStage(com.example.ui.viewmodel.KeyRecoveryStage.RECOVER_WITH_CODE)
      authVm.onRecoveryNewPinChange("5678")
      authVm.onRecoveryConfirmPinChange("5678")

      // Typing ambiguous chars (0, 1, I, O) surfaces explicit warning immediately
      authVm.onRecoveryCodeInputChange("ABCD-EFGH-01IO-QRST-UVWX-YZ23")
      val typedModal = authVm.lockState.value.recoveryModal
      assertEquals("0, 1, I, O", typedModal?.recoveryInvalidCharsWarning)

      // Submitting unsupported chars shows error without incrementing lockout counter
      authVm.submitRecoveryWithCode()
      assertEquals(
        R.string.recovery_error_unsupported_chars,
        authVm.lockState.value.recoveryModal?.errorRes,
      )
      assertEquals("0, 1, I, O", authVm.lockState.value.recoveryModal?.errorArgString)
      assertEquals(0, repo.failedAttempts.value)

      // Submitting incomplete valid code shows incomplete length error without incrementing lockout
      authVm.onRecoveryCodeInputChange("ABCD-EFGH")
      assertNull(authVm.lockState.value.recoveryModal?.recoveryInvalidCharsWarning)
      authVm.submitRecoveryWithCode()
      assertEquals(
        R.string.recovery_error_incomplete_code,
        authVm.lockState.value.recoveryModal?.errorRes,
      )
      assertEquals(8, authVm.lockState.value.recoveryModal?.errorArgInt)
      assertEquals(0, repo.failedAttempts.value)

      // Submitting the real 24-char generated code succeeds cleanly
      authVm.onRecoveryCodeInputChange(validCode.lowercase())
      authVm.submitRecoveryWithCode()
      assertEquals(VaultGateState.UNLOCKED, session.gateState.value)
    }
}
