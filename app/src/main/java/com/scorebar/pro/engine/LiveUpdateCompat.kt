package com.scorebar.pro.engine

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.Icon
import android.os.Build
import com.scorebar.pro.MainActivity
import com.scorebar.pro.R
import com.scorebar.pro.data.ClubDatabase
import com.scorebar.pro.data.LogoCache
import com.scorebar.pro.model.AppSettings
import com.scorebar.pro.model.ColorThemeMode
import com.scorebar.pro.model.LiveMatchState
import com.scorebar.pro.model.MatchEventType
import com.scorebar.pro.model.PillFormat
import com.scorebar.pro.service.MatchActionReceiver

object LiveUpdateCompat {

    const val LIVE_CHANNEL_ID = "scorebar_live_updates_v2"
    const val LIVE_NOTIFICATION_ID = 36502

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            LIVE_CHANNEL_ID,
            "المباريات المباشرة (Now Bar)",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "إشعارات النتائج المباشرة وشريط التقدم لـ Samsung Now Bar"
            setSound(null, null)
            enableVibration(false)
            enableLights(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    fun canPostPromotedNotifications(context: Context): Boolean? {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return null
        return if (Build.VERSION.SDK_INT >= 36) {
            try {
                manager.canPostPromotedNotifications()
            } catch (_: Throwable) {
                null
            }
        } else {
            null
        }
    }

    fun buildNowBarNotification(
        context: Context,
        match: LiveMatchState,
        settings: AppSettings,
        totalActiveMatches: Int
    ): Notification {
        ensureChannels(context)

        val (seg1Color, seg2Color, accentColor) = resolveDynamicColors(match, settings)
        val shortChipText = formatShortChipText(match, settings)
        val title = formatNotificationTitle(match, settings)
        val body = formatNotificationBody(match)

        val tapIntent = match.contentIntent ?: buildFallbackLaunchIntent(context, match.sourcePackage)

        val smallIconRes = when {
            match.isCelebratingGoal -> R.drawable.ic_stat_goal
            match.isRedCardFlash -> R.drawable.ic_stat_redcard
            else -> R.drawable.ic_stat_ball
        }

        // Build REAL dual club logo composite badge for the Notification / Now Bar Card!
        val homeLogoBmp = LogoCache.getOrCreateSync(match.homeLogoUrl, match.homeCode, match.homePrimaryColor, match.homeSecondaryColor)
        val awayLogoBmp = LogoCache.getOrCreateSync(match.awayLogoUrl, match.awayCode, match.awayPrimaryColor, match.awaySecondaryColor)
        val dualCrestBmp = LogoCache.createDualMatchBadgeBitmap(homeLogoBmp, awayLogoBmp, match.homePrimaryColor, match.awayPrimaryColor)

        val builder = Notification.Builder(context, LIVE_CHANNEL_ID)
            .setSmallIcon(smallIconRes)
            .setLargeIcon(dualCrestBmp)
            .setContentTitle(title)
            .setContentText(body)
            .setSubText(buildSubText(match, totalActiveMatches))
            .setContentIntent(tapIntent)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setColor(accentColor)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setShowWhen(false)

        if (Build.VERSION.SDK_INT >= 36) {
            // DIRECT Android 16 / 17 Live Updates APIs — compile-time verified!
            builder.setRequestPromotedOngoing(true)
            builder.setShortCriticalText(shortChipText)

            val progressStyle = Notification.ProgressStyle()
                .setProgress(match.minute.coerceIn(0, match.maxProgressMinute))
                .setStyledByProgress(true)

            val trackerBmp = createTrackerBadgeBitmap(
                accentColor = accentColor,
                isGoal = match.isCelebratingGoal,
                isRedCard = match.isRedCardFlash
            )
            progressStyle.setProgressTrackerIcon(Icon.createWithBitmap(trackerBmp))

            val seg1 = Notification.ProgressStyle.Segment(45).setColor(seg1Color)
            val seg2 = Notification.ProgressStyle.Segment(45).setColor(seg2Color)
            progressStyle.addProgressSegment(seg1)
            progressStyle.addProgressSegment(seg2)

            if (match.maxProgressMinute > 90) {
                progressStyle.addProgressSegment(
                    Notification.ProgressStyle.Segment(30).setColor(0xFFFFD700.toInt())
                )
            }

            val uniquePositions = HashSet<Int>()
            for (pt in match.timelinePoints) {
                val pos = pt.minute.coerceIn(1, match.maxProgressMinute - 1)
                if (uniquePositions.add(pos)) {
                    val ptColor = if (pt.type == MatchEventType.RED_CARD) 0xFFFF1744.toInt() else pt.colorInt
                    progressStyle.addProgressPoint(
                        Notification.ProgressStyle.Point(pos).setColor(ptColor)
                    )
                }
            }

            builder.setStyle(progressStyle)
        } else {
            builder.setStyle(
                Notification.BigTextStyle()
                    .setBigContentTitle(title)
                    .bigText(body)
            )
            builder.setProgress(match.maxProgressMinute, match.minute.coerceIn(0, match.maxProgressMinute), false)
        }

        if (totalActiveMatches > 1) {
            builder.addAction(
                Notification.Action.Builder(
                    null,
                    "التالي ($totalActiveMatches)",
                    actionPendingIntent(context, MatchActionReceiver.ACTION_NEXT_MATCH, 201)
                ).build()
            )
        }

        builder.addAction(
            Notification.Action.Builder(
                null,
                "تحديث الآن",
                actionPendingIntent(context, MatchActionReceiver.ACTION_REFRESH_NOW, 202)
            ).build()
        )

        builder.addAction(
            Notification.Action.Builder(
                null,
                "إغلاق",
                actionPendingIntent(context, MatchActionReceiver.ACTION_DISMISS_MATCH, 203)
            ).build()
        )

        val built = builder.build()
        if (Build.VERSION.SDK_INT >= 36) {
            DeviceInspector.lastPromotableCheck = try {
                built.hasPromotableCharacteristics()
            } catch (_: Throwable) {
                null
            }
        }
        return built
    }

    fun formatShortChipText(match: LiveMatchState, settings: AppSettings): String {
        // Android 16 recommends <= 7 characters for Status Bar Live Update chip!
        if (match.isCelebratingGoal) {
            return if (settings.arabicGoalBanner) "جول ${match.homeScore}-${match.awayScore}" else "⚽ ${match.homeScore}-${match.awayScore}"
        }
        if (match.isRedCardFlash) {
            return "🟥 ${match.homeScore}-${match.awayScore}"
        }
        if (match.isUpcoming) {
            return match.clockLabel.take(7)
        }
        if (match.isFullTime) {
            return "FT ${match.homeScore}-${match.awayScore}"
        }
        if (match.isHalfTime) {
            return "HT ${match.homeScore}-${match.awayScore}"
        }

        val focusCode = if (match.awayCode.equals(settings.favoriteClubCode, ignoreCase = true)) {
            match.awayCode
        } else {
            match.homeCode
        }

        return when (settings.pillFormat) {
            PillFormat.SCORE_MINUTE -> "${match.homeScore}-${match.awayScore} ${match.minuteDisplay}"
            PillFormat.CODE_SCORE -> "$focusCode ${match.homeScore}-${match.awayScore}"
            PillFormat.SCORE_ONLY -> "${match.homeScore} - ${match.awayScore}"
        }.take(7)
    }

    fun formatNotificationTitle(match: LiveMatchState, settings: AppSettings): String {
        val scorePart = if (match.isUpcoming) {
            "${match.homeTeam}  vs  ${match.awayTeam}"
        } else {
            "${match.homeTeam}  ${match.homeScore} - ${match.awayScore}  ${match.awayTeam}"
        }
        return when {
            match.isCelebratingGoal -> {
                val prefix = if (settings.arabicGoalBanner) "⚽ جوووول!" else "⚽ GOAL!"
                "$prefix  $scorePart"
            }
            match.isRedCardFlash -> "🟥 بطاقة حمراء  •  $scorePart"
            match.isUpcoming -> "⏰ ${match.clockLabel}  •  $scorePart"
            match.isFullTime -> "🏁 انتهت  •  $scorePart"
            match.isHalfTime -> "⏸ استراحة  •  $scorePart"
            else -> scorePart
        }
    }

    private fun formatNotificationBody(match: LiveMatchState): String {
        val timePart = when {
            match.isUpcoming -> "المباراة القادمة • ${match.clockLabel}"
            match.isFullTime -> "نهاية المباراة (FT)"
            match.isHalfTime -> "نهاية الشوط الأول (HT)"
            else -> "مباشر الآن • ${match.minuteDisplay}"
        }
        val extra = match.lastEventBanner.takeIf { it.isNotBlank() && it != match.leagueName }?.take(60)
        return if (extra != null) "$timePart  •  $extra" else timePart
    }

    private fun buildSubText(match: LiveMatchState, totalMatches: Int): String {
        val base = match.leagueName.ifBlank { "ScoreBar Pro" }
        return if (totalMatches > 1) "$base (+${totalMatches - 1})" else base
    }

    fun resolveDynamicColors(match: LiveMatchState, settings: AppSettings): Triple<Int, Int, Int> {
        if (match.isRedCardFlash) {
            return Triple(0xFFFF1744.toInt(), 0xFFB71C1C.toInt(), 0xFFFF1744.toInt())
        }
        if (match.isCelebratingGoal) {
            val scorerPrimary = if (match.lastScoringSide == 2) match.awayPrimaryColor else match.homePrimaryColor
            return Triple(scorerPrimary, 0xFFFFD700.toInt(), scorerPrimary)
        }

        return when (settings.colorThemeMode) {
            ColorThemeMode.CLUB_DYNAMIC -> {
                Triple(match.homePrimaryColor, match.awayPrimaryColor, match.homePrimaryColor)
            }
            ColorThemeMode.GOOGLE_BLUE -> {
                Triple(0xFF1A73E8.toInt(), 0xFF0D47A1.toInt(), 0xFF1A73E8.toInt())
            }
            ColorThemeMode.SCORER_BURST -> {
                when {
                    match.homeScore > match.awayScore -> Triple(match.homePrimaryColor, match.homeSecondaryColor, match.homePrimaryColor)
                    match.awayScore > match.homeScore -> Triple(match.awayPrimaryColor, match.awaySecondaryColor, match.awayPrimaryColor)
                    else -> Triple(match.homePrimaryColor, match.awayPrimaryColor, match.homePrimaryColor)
                }
            }
            ColorThemeMode.STEALTH_MONO -> {
                Triple(0xFF00E676.toInt(), 0xFF2B3142.toInt(), 0xFF141824.toInt())
            }
        }
    }

    private fun createTrackerBadgeBitmap(accentColor: Int, isGoal: Boolean, isRedCard: Boolean): Bitmap {
        val size = 64
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = size / 2f
        val cy = size / 2f

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = when {
                isRedCard -> 0xFFFF1744.toInt()
                isGoal -> 0xFFFFD700.toInt()
                else -> accentColor
            }
        }
        canvas.drawCircle(cx, cy, size * 0.45f, bgPaint)

        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        canvas.drawCircle(cx, cy, size * 0.41f, ringPaint)

        val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isGoal) Color.BLACK else Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = 26f
            isFakeBoldText = true
        }
        val symbol = when {
            isRedCard -> "!"
            isGoal -> "★"
            else -> "●"
        }
        val textY = cy - (innerPaint.descent() + innerPaint.ascent()) / 2f
        canvas.drawText(symbol, cx, textY, innerPaint)
        return bmp
    }

    private fun buildFallbackLaunchIntent(context: Context, sourcePackage: String): PendingIntent {
        val launch = context.packageManager.getLaunchIntentForPackage(sourcePackage)
            ?: Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
        return PendingIntent.getActivity(
            context,
            365,
            launch,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun actionPendingIntent(context: Context, action: String, reqCode: Int): PendingIntent {
        val intent = Intent(context, MatchActionReceiver::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
