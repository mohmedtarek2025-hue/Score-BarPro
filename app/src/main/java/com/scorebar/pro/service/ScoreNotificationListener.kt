package com.scorebar.pro.service

import android.app.Notification
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Icon
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.scorebar.pro.ScoreBarApplication
import com.scorebar.pro.data.MatchRepository
import com.scorebar.pro.engine.ScoreParserEngine
import com.scorebar.pro.model.DiagnosticLogEntry

class ScoreNotificationListener : NotificationListenerService() {

    companion object {
        const val PKG_365SCORES = "com.scores365"
        const val PKG_FOTMOB = "com.mobilefootie.wc2010"
        const val PKG_SOFASCORE = "com.sofascore.results"
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        MatchRepository.setListenerConnected(true)
        // Scan any ALREADY-OPEN live match notification from 365Scores right away!
        try {
            activeNotifications?.forEach { sbn ->
                processStatusBarNotification(sbn, isInitialScan = true)
            }
        } catch (_: Throwable) {
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        MatchRepository.setListenerConnected(false)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn != null) {
            processStatusBarNotification(sbn, isInitialScan = false)
        }
    }

    private fun processStatusBarNotification(sbn: StatusBarNotification, isInitialScan: Boolean) {
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return

        val app = application as? ScoreBarApplication ?: return
        val settings = app.settingsRepository.settings.value
        if (!settings.bridgeEnabled) return

        val allowed = (pkg == PKG_365SCORES && settings.listen365Scores) ||
            (pkg == PKG_FOTMOB && settings.listenFotMob) ||
            (pkg == PKG_SOFASCORE && settings.listenSofascore)

        if (!allowed) return

        val notif = sbn.notification ?: return
        val extras = notif.extras ?: return

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()

        // Ignore empty group summary notifications cleanly
        if (title.isBlank() && text.isBlank() && bigText.isBlank()) return

        val existing = MatchRepository.findMatchByTeamHint(title, if (bigText.isNotBlank()) bigText else text)
        val iconBitmap = extractLargeIconBitmap(notif)

        val result = ScoreParserEngine.parseNotification(
            sourcePackage = pkg,
            rawTitle = title,
            rawText = text,
            rawSubText = subText,
            bigText = bigText,
            existingMatch = existing,
            largeIcon = iconBitmap,
            contentIntent = notif.contentIntent,
            smartNewsFilter = settings.smartNewsFilter,
            celebrationSeconds = settings.celebrationSeconds
        )

        MatchRepository.addLog(
            DiagnosticLogEntry(
                timestampMs = System.currentTimeMillis(),
                sourcePackage = pkg,
                title = title.ifBlank { "(بدون عنوان)" },
                text = (if (bigText.isNotBlank()) bigText else text).ifBlank { "(بدون نص)" },
                accepted = result.accepted,
                reason = result.reason
            )
        )

        val parsedMatch = result.match ?: return
        MatchRepository.upsertFromNotification(
            match = parsedMatch,
            triggerGoalEffects = !isInitialScan && result.isUrgentGoal,
            triggerRedEffects = !isInitialScan && result.isUrgentRedCard
        )
    }

    private fun extractLargeIconBitmap(notification: Notification): Bitmap? {
        return try {
            val icon: Icon = notification.getLargeIcon() ?: return null
            val drawable = icon.loadDrawable(this) ?: return null
            if (drawable is BitmapDrawable && drawable.bitmap != null) {
                drawable.bitmap
            } else {
                val w = drawable.intrinsicWidth.coerceAtLeast(48)
                val h = drawable.intrinsicHeight.coerceAtLeast(48)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                drawable.setBounds(0, 0, w, h)
                drawable.draw(canvas)
                bmp
            }
        } catch (_: Throwable) {
            null
        }
    }
}
