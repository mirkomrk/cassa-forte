package com.example.data.documents

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.model.VaultDocument
import java.util.Calendar

interface DocumentExpiryNotificationScheduler {
  fun syncForDocument(document: VaultDocument)
  fun cancelForDocument(documentId: String)
  fun syncAll(documents: List<VaultDocument>)
  fun cancelAll()
}

object NoOpDocumentExpiryNotificationScheduler : DocumentExpiryNotificationScheduler {
  override fun syncForDocument(document: VaultDocument) = Unit
  override fun cancelForDocument(documentId: String) = Unit
  override fun syncAll(documents: List<VaultDocument>) = Unit
  override fun cancelAll() = Unit
}

object DocumentExpiryNotificationConstants {
  const val PREFS_NAME = "doc_expiry_alarms"
  const val KEY_ACTIVE_DOC_IDS = "active_doc_ids"
  const val KEY_FIRED_TOKENS = "fired_tokens"
  const val ACTION_DOCUMENT_EXPIRY_REMINDER = "com.example.action.DOCUMENT_EXPIRY_REMINDER"
  const val EXTRA_DOC_TOKEN = "extra_doc_token"
  const val CHANNEL_ID = "document_expiry_reminders"
}

object DocumentExpiryReminderCalculator {
  const val THIRTY_DAYS_MILLIS = 30L * 86_400_000L
  const val PROMPT_DELAY_MILLIS = 15_000L

  fun buildToken(documentId: String, expiryDateMillis: Long): String =
    "$documentId:$expiryDateMillis"

  fun extractDocumentId(token: String): String =
    token.substringBeforeLast(':', missingDelimiterValue = "")

  fun requestCodeFor(documentId: String): Int =
    (documentId.hashCode() and 0x7FFFFFFF) + 10_000

  /**
   * Computes when the 1-month-before reminder should trigger.
   * Returns null if disabled, already notified, missing expiry date, or already expired.
   */
  fun computeTriggerAtMillis(
    expiryDateMillis: Long?,
    notifyEnabled: Boolean,
    alreadyNotified: Boolean,
    nowMillis: Long,
  ): Long? {
    if (!notifyEnabled || expiryDateMillis == null || alreadyNotified) return null
    if (expiryDateMillis <= nowMillis) return null

    val thirtyDaysBefore = expiryDateMillis - THIRTY_DAYS_MILLIS
    val calendar =
      Calendar.getInstance().apply {
        timeInMillis = thirtyDaysBefore
        set(Calendar.HOUR_OF_DAY, 9)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
      }
    val scheduled = calendar.timeInMillis
    return if (scheduled <= nowMillis || scheduled > expiryDateMillis) {
      nowMillis + PROMPT_DELAY_MILLIS
    } else {
      scheduled
    }
  }
}

class AndroidDocumentExpiryNotificationScheduler(
  context: Context,
  private val nowProvider: () -> Long = { System.currentTimeMillis() },
) : DocumentExpiryNotificationScheduler {
  private val appContext = context.applicationContext
  private val alarmManager: AlarmManager? =
    appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
  private val prefs: SharedPreferences =
    appContext.getSharedPreferences(DocumentExpiryNotificationConstants.PREFS_NAME, Context.MODE_PRIVATE)

  override fun syncForDocument(document: VaultDocument) {
    if (!document.notifyOneMonthBefore || document.expiryDateMillis == null) {
      cancelForDocument(document.id)
      return
    }

    val token = DocumentExpiryReminderCalculator.buildToken(document.id, document.expiryDateMillis)
    // Remove stale fired tokens for this document ID when expiry changed.
    pruneStaleFiredTokens(document.id, keepToken = token)

    val firedTokens = prefs.getStringSet(DocumentExpiryNotificationConstants.KEY_FIRED_TOKENS, emptySet()).orEmpty()
    val alreadyNotified = token in firedTokens

    val triggerAt =
      DocumentExpiryReminderCalculator.computeTriggerAtMillis(
        expiryDateMillis = document.expiryDateMillis,
        notifyEnabled = document.notifyOneMonthBefore,
        alreadyNotified = alreadyNotified,
        nowMillis = nowProvider(),
      )

    if (triggerAt == null) {
      cancelAlarmOnly(document.id)
      return
    }

    val pendingIntent = buildPendingIntent(document.id, token, create = true) ?: return
    runCatching {
      alarmManager?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
    }
    val activeIds =
      prefs.getStringSet(DocumentExpiryNotificationConstants.KEY_ACTIVE_DOC_IDS, emptySet())
        .orEmpty()
        .toMutableSet()
    activeIds.add(document.id)
    prefs.edit().putStringSet(DocumentExpiryNotificationConstants.KEY_ACTIVE_DOC_IDS, activeIds).apply()
  }

  override fun cancelForDocument(documentId: String) {
    cancelAlarmOnly(documentId)
    pruneStaleFiredTokens(documentId, keepToken = null)
  }

  override fun syncAll(documents: List<VaultDocument>) {
    val activeNow = documents.map { it.id }.toSet()
    val tracked =
      prefs.getStringSet(DocumentExpiryNotificationConstants.KEY_ACTIVE_DOC_IDS, emptySet())
        .orEmpty()
        .toList()
    tracked.filter { it !in activeNow }.forEach { orphanId ->
      cancelForDocument(orphanId)
    }
    documents.forEach { doc ->
      syncForDocument(doc)
    }
  }

  override fun cancelAll() {
    val tracked =
      prefs.getStringSet(DocumentExpiryNotificationConstants.KEY_ACTIVE_DOC_IDS, emptySet())
        .orEmpty()
        .toList()
    tracked.forEach { docId -> cancelAlarmOnly(docId) }
    prefs.edit()
      .remove(DocumentExpiryNotificationConstants.KEY_ACTIVE_DOC_IDS)
      .remove(DocumentExpiryNotificationConstants.KEY_FIRED_TOKENS)
      .apply()
  }

  private fun cancelAlarmOnly(documentId: String) {
    val pendingIntent = buildPendingIntent(documentId, token = null, create = false)
    if (pendingIntent != null) {
      runCatching { alarmManager?.cancel(pendingIntent) }
      pendingIntent.cancel()
    }
    val activeIds =
      prefs.getStringSet(DocumentExpiryNotificationConstants.KEY_ACTIVE_DOC_IDS, emptySet())
        .orEmpty()
        .toMutableSet()
    if (activeIds.remove(documentId)) {
      prefs.edit().putStringSet(DocumentExpiryNotificationConstants.KEY_ACTIVE_DOC_IDS, activeIds).apply()
    }
  }

  private fun pruneStaleFiredTokens(documentId: String, keepToken: String?) {
    val prefix = "$documentId:"
    val current =
      prefs.getStringSet(DocumentExpiryNotificationConstants.KEY_FIRED_TOKENS, emptySet())
        .orEmpty()
    val filtered =
      current.filterNot { token ->
        token.startsWith(prefix) && token != keepToken
      }.toSet()
    if (filtered.size != current.size) {
      prefs.edit().putStringSet(DocumentExpiryNotificationConstants.KEY_FIRED_TOKENS, filtered).apply()
    }
  }

  private fun buildPendingIntent(
    documentId: String,
    token: String?,
    create: Boolean,
  ): PendingIntent? {
    val intent =
      Intent(appContext, DocumentExpiryAlarmReceiver::class.java).apply {
        action = DocumentExpiryNotificationConstants.ACTION_DOCUMENT_EXPIRY_REMINDER
        if (token != null) {
          putExtra(DocumentExpiryNotificationConstants.EXTRA_DOC_TOKEN, token)
        }
      }
    val flags =
      if (create) {
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      } else {
        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
      }
    return PendingIntent.getBroadcast(
      appContext,
      DocumentExpiryReminderCalculator.requestCodeFor(documentId),
      intent,
      flags,
    )
  }
}

class DocumentExpiryAlarmReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    if (intent?.action != DocumentExpiryNotificationConstants.ACTION_DOCUMENT_EXPIRY_REMINDER) {
      return
    }
    val token = intent.getStringExtra(DocumentExpiryNotificationConstants.EXTRA_DOC_TOKEN).orEmpty()
    val docId = DocumentExpiryReminderCalculator.extractDocumentId(token)

    if (token.isNotBlank()) {
      val prefs =
        context.applicationContext.getSharedPreferences(
          DocumentExpiryNotificationConstants.PREFS_NAME,
          Context.MODE_PRIVATE,
        )
      val fired =
        prefs.getStringSet(DocumentExpiryNotificationConstants.KEY_FIRED_TOKENS, emptySet())
          .orEmpty()
          .toMutableSet()
      fired.add(token)
      val active =
        prefs.getStringSet(DocumentExpiryNotificationConstants.KEY_ACTIVE_DOC_IDS, emptySet())
          .orEmpty()
          .toMutableSet()
      if (docId.isNotBlank()) {
        active.remove(docId)
      }
      prefs.edit()
        .putStringSet(DocumentExpiryNotificationConstants.KEY_FIRED_TOKENS, fired)
        .putStringSet(DocumentExpiryNotificationConstants.KEY_ACTIVE_DOC_IDS, active)
        .apply()
    }

    postPrivacySafeReminderNotification(
      context = context.applicationContext,
      notificationId =
        if (docId.isNotBlank()) DocumentExpiryReminderCalculator.requestCodeFor(docId)
        else 10_001,
    )
  }

  @SuppressLint("MissingPermission")
  private fun postPrivacySafeReminderNotification(context: Context, notificationId: Int) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      if (!granted) return
    }

    ensureNotificationChannel(context)

    val launchIntent =
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
    val contentIntent =
      PendingIntent.getActivity(
        context,
        notificationId,
        launchIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    // Privacy rule: strictly generic copy — never include document names, numbers, or holders.
    val notification =
      NotificationCompat.Builder(context, DocumentExpiryNotificationConstants.CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_launcher_monochrome)
        .setContentTitle(context.getString(R.string.doc_notify_notification_title))
        .setContentText(context.getString(R.string.doc_notify_notification_body))
        .setStyle(
          NotificationCompat.BigTextStyle()
            .bigText(context.getString(R.string.doc_notify_notification_body))
        )
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .setCategory(NotificationCompat.CATEGORY_REMINDER)
        .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
        .setAutoCancel(true)
        .setContentIntent(contentIntent)
        .build()

    runCatching {
      NotificationManagerCompat.from(context).notify(notificationId, notification)
    }
  }

  private fun ensureNotificationChannel(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
    if (manager.getNotificationChannel(DocumentExpiryNotificationConstants.CHANNEL_ID) != null) return
    val channel =
      NotificationChannel(
        DocumentExpiryNotificationConstants.CHANNEL_ID,
        context.getString(R.string.doc_notify_channel_name),
        NotificationManager.IMPORTANCE_DEFAULT,
      ).apply {
        description = context.getString(R.string.doc_notify_channel_desc)
        lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
      }
    manager.createNotificationChannel(channel)
  }
}
