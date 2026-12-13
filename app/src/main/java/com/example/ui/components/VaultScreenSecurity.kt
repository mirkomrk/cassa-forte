package com.example.ui.components

import androidx.compose.ui.window.SecureFlagPolicy
import com.example.BuildConfig

object VaultScreenSecurity {
  val isCaptureAllowed: Boolean
    get() = BuildConfig.ALLOW_SCREENSHOTS

  val dialogSecurePolicy: SecureFlagPolicy
    get() = if (BuildConfig.ALLOW_SCREENSHOTS) SecureFlagPolicy.Inherit else SecureFlagPolicy.SecureOn
}
