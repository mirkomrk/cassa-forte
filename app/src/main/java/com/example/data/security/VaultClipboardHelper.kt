package com.example.data.security

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PersistableBundle
import androidx.core.os.postDelayed
import java.security.MessageDigest

object VaultClipboardHelper {
  const val DEFAULT_AUTO_CLEAR_DELAY_MS = 30_000L

  private val mainHandler = Handler(Looper.getMainLooper())
  private val lock = Any()
  private var trackedDigest: ByteArray? = null
  private var pendingClearRunnable: Runnable? = null

  fun copyPlain(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cancelScheduledClear()
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
  }

  fun copySensitive(
    context: Context,
    label: String,
    text: String,
    autoClearEnabled: Boolean,
    clearDelayMs: Long = DEFAULT_AUTO_CLEAR_DELAY_MS,
  ) {
    val appContext = context.applicationContext
    val cm = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    val clip = ClipData.newPlainText(label, text)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      clip.description.extras =
        PersistableBundle().apply {
          putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
        }
    }
    cm.setPrimaryClip(clip)

    synchronized(lock) {
      pendingClearRunnable?.let { mainHandler.removeCallbacks(it) }
      if (!autoClearEnabled || text.isEmpty()) {
        trackedDigest = null
        pendingClearRunnable = null
        return
      }
      val expectedDigest = sha256(text)
      trackedDigest = expectedDigest
      val runnable = Runnable {
        clearClipboardIfMatches(appContext, expectedDigest)
      }
      pendingClearRunnable = runnable
      mainHandler.postDelayed(runnable, clearDelayMs)
    }
  }

  fun clearTrackedIfPresent(context: Context) {
    val appContext = context.applicationContext
    val digestToClear =
      synchronized(lock) {
        pendingClearRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingClearRunnable = null
        val d = trackedDigest
        trackedDigest = null
        d
      } ?: return
    clearClipboardIfMatches(appContext, digestToClear)
  }

  private fun clearClipboardIfMatches(context: Context, expectedDigest: ByteArray) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    val currentText =
      runCatching {
        val clip = cm.primaryClip
        if (clip != null && clip.itemCount > 0) clip.getItemAt(0).text?.toString() else null
      }.getOrNull()

    val matches = currentText != null && MessageDigest.isEqual(sha256(currentText), expectedDigest)
    synchronized(lock) {
      if (trackedDigest != null && MessageDigest.isEqual(trackedDigest, expectedDigest)) {
        trackedDigest = null
        pendingClearRunnable = null
      }
    }
    if (matches) {
      runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
          cm.clearPrimaryClip()
        } else {
          cm.setPrimaryClip(ClipData.newPlainText("", ""))
        }
      }
    }
  }

  private fun cancelScheduledClear() {
    synchronized(lock) {
      pendingClearRunnable?.let { mainHandler.removeCallbacks(it) }
      pendingClearRunnable = null
      trackedDigest = null
    }
  }

  private fun sha256(value: String): ByteArray =
    MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
}
