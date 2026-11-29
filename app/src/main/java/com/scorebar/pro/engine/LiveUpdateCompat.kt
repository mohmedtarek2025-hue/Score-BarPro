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
import android.os.Bundle
import com.scorebar.pro.MainActivity
import com.scorebar.pro.R
import com.scorebar.pro.data.ClubDatabase
import com.scorebar.pro.model.AppSettings
import com.scorebar.pro.model.ColorThemeMode
import com.scorebar.pro.model.LiveMatchState
import com.scorebar.pro.model.MatchEventType
import com.scorebar.pro.model.PillFormat
import com.scorebar.pro.service.MatchActionReceiver

object LiveUpdateCompat {

    const val LIVE_CHANNEL_ID = "scorebar_now_bar_live_v1"
    const val LIVE_NOTIFICATION_ID = 36501

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        // CRITICAL for Android 16/17 Now Bar promotion:
        // Importance MUST be IMPORTANCE_DEFAULT (or higher). IMPORTANCE_LOW gets demoted!
        // We disable sound & vibration on the channel so minute ticks are completely silent,
        // while GoalCelebrationEffects handles custom haptics ONLY on goals/red cards.
        val channel = NotificationChannel(
            LIVE_CHANNEL_ID,
            "365Scores Live Now Bar",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Live match scores, progress bar, and goal effects for Samsung Now Bar"
            setSound(null, null)
            enableVibration(false)
            enableLights(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    fun canPostPromotedNotifications(context: Context): Boolean? {
        return try {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return null
            val method = NotificationManager::class.java.getMethod("canPostPromotedNotifications")
            method.invoke(manager) as? Boolean
        } catch (_: Throwable) {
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

        val builder = Notification.Builder(context, LIVE_CHANNEL_ID)
            .setSmallIcon(smallIconRes)
            .setContentTitle(title)
            .setContentText(body)
            .setSubText(buildSubText(match, totalActiveMatches))
            .setContentIntent(tapIntent)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setColor(accentColor)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_PROGRESS)
            .setShowWhen(false)
            .setSortKey("00_scorebar_live")

        // Set Promotion Flags via BOTH official extras and reflection methods (Android 16 / 17 / One UI 8+)
        val extras = Bundle().apply {
            putBoolean("android.requestPromotedOngoing", true)
            putCharSequence("android.shortCriticalText", shortChipText)
        }
        builder.addExtras(extras)
        invokeIfExists(builder, "setRequestPromotedOngoing", arrayOf(Boolean::class.javaPrimitiveType!!), arrayOf(true))
        invokeIfExists(builder, "setShortCriticalText", arrayOf(CharSequence::class.java), arrayOf(shortChipText))

        // Build native Android 16/17 Notification.ProgressStyle with dynamic club colors + goal points
        val appliedProgressStyle = tryApplyProgressStyle(
            builder = builder,
            match = match,
            seg1Color = seg1Color,
            seg2Color = seg2Color,
            accentColor = accentColor
        )
        if (!appliedProgressStyle) {
            builder.setStyle(
                Notification.BigTextStyle()
                    .setBigContentTitle(title)
                    .bigText(body)
            )
            builder.setProgress(match.maxProgressMinute, match.minute.coerceIn(0, match.maxProgressMinute), false)
        }

        // Quick action buttons on expanded Now Bar card
        if (totalActiveMatches > 1) {
            builder.addAction(
                Notification.Action.Builder(
                    null,
                    "الماتش التالي ($totalActiveMatches)",
                    actionPendingIntent(context, MatchActionReceiver.ACTION_NEXT_MATCH, 201)
                ).build()
            )
        }

        if (!match.isFullTime) {
            val pauseLabel = if (match.isPaused) "استئناف الوقت" else "+1' تحديث"
            val actionName = if (match.isPaused) MatchActionReceiver.ACTION_TOGGLE_PAUSE else MatchActionReceiver.ACTION_SYNC_MINUTE
            builder.addAction(
                Notification.Action.Builder(
                    null,
                    pauseLabel,
                    actionPendingIntent(context, actionName, 202)
                ).build()
            )
        }

        builder.addAction(
            Notification.Action.Builder(
                null,
                "إغلاق",
                actionPendingIntent(context, MatchActionReceiver.ACTION_DISMISS_MATCH, 203)
            ).build()
        )

        return builder.build()
    }

    private fun tryApplyProgressStyle(
        builder: Notification.Builder,
        match: LiveMatchState,
        seg1Color: Int,
        seg2Color: Int,
        accentColor: Int
    ): Boolean {
        return try {
            val progressStyleClass = Class.forName("android.app.Notification\$ProgressStyle")
            val segmentClass = Class.forName("android.app.Notification\$ProgressStyle\$Segment")
            val pointClass = Class.forName("android.app.Notification\$ProgressStyle\$Point")

            val styleInstance = progressStyleClass.getDeclaredConstructor().newInstance()

            val clampedProgress = match.minute.coerceIn(0, match.maxProgressMinute)
            invokeIfExists(styleInstance, "setProgress", arrayOf(Int::class.javaPrimitiveType!!), arrayOf(clampedProgress))
            invokeIfExists(styleInstance, "setStyledByProgress", arrayOf(Boolean::class.javaPrimitiveType!!), arrayOf(true))

            // Dynamic Tracker Icon (Soccer ball / Golden goal star / Red card)
            val trackerBitmap = createTrackerBadgeBitmap(
                accentColor = accentColor,
                isGoal = match.isCelebratingGoal,
                isRedCard = match.isRedCardFlash
            )
            val trackerIcon = Icon.createWithBitmap(trackerBitmap)
            invokeIfExists(styleInstance, "setProgressTrackerIcon", arrayOf(Icon::class.java), arrayOf(trackerIcon))

            // Segments: 1st Half (45), 2nd Half (45), optional Extra Time (30)
            val segCtor = segmentClass.getDeclaredConstructor(Int::class.javaPrimitiveType!!)
            val seg1 = segCtor.newInstance(45)
            invokeIfExists(seg1, "setColor", arrayOf(Int::class.javaPrimitiveType!!), arrayOf(seg1Color))
            invokeIfExists(styleInstance, "addProgressSegment", arrayOf(segmentClass), arrayOf(seg1))

            val seg2 = segCtor.newInstance(45)
            invokeIfExists(seg2, "setColor", arrayOf(Int::class.javaPrimitiveType!!), arrayOf(seg2Color))
            invokeIfExists(styleInstance, "addProgressSegment", arrayOf(segmentClass), arrayOf(seg2))

            if (match.maxProgressMinute > 90) {
                val segEt = segCtor.newInstance(30)
                invokeIfExists(segEt, "setColor", arrayOf(Int::class.javaPrimitiveType!!), arrayOf(0xFFFFD700.toInt()))
                invokeIfExists(styleInstance, "addProgressSegment", arrayOf(segmentClass), arrayOf(segEt))
            }

            // Timeline Event Points (Goals + Red Cards directly plotted on the Now Bar progress track!)
            val pointCtor = pointClass.getDeclaredConstructor(Int::class.javaPrimitiveType!!)
            val uniquePositions = HashSet<Int>()
            for (pt in match.timelinePoints) {
                val pos = pt.minute.coerceIn(1, match.maxProgressMinute - 1)
                if (uniquePositions.add(pos)) {
                    val pointObj = pointCtor.newInstance(pos)
                    val ptColor = if (pt.type == MatchEventType.RED_CARD) 0xFFFF1744.toInt() else pt.colorInt
                    invokeIfExists(pointObj, "setColor", arrayOf(Int::class.javaPrimitiveType!!), arrayOf(ptColor))
                    invokeIfExists(styleInstance, "addProgressPoint", arrayOf(pointClass), arrayOf(pointObj))
                }
            }

            val setStyleMethod = Notification.Builder::class.java.getMethod("setStyle", Notification.Style::class.java)
            setStyleMethod.invoke(builder, styleInstance)
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun formatShortChipText(match: LiveMatchState, settings: AppSettings): String {
        if (match.isCelebratingGoal) {
            val tag = if (settings.arabicGoalBanner) "⚽ جوول" else "⚽ GOAL"
            return "$tag ${match.homeScore}-${match.awayScore}"
        }
        if (match.isRedCardFlash) {
            return "🟥 ${match.homeScore}-${match.awayScore}"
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
        val focusArabic = ClubDatabase.findByCode(focusCode)?.displayNameAr ?: match.homeTeam.take(7)

        return when (settings.pillFormat) {
            PillFormat.CODE_SCORE -> "$focusCode ${match.homeScore}-${match.awayScore}"
            PillFormat.SCORE_MINUTE -> "${match.homeScore}-${match.awayScore} • ${match.minuteDisplay}"
            PillFormat.FULL_COMPACT -> "$focusCode ${match.homeScore}-${match.awayScore} ${match.minuteDisplay}"
            PillFormat.ARABIC_NAME -> "$focusArabic ${match.homeScore}-${match.awayScore}"
        }
    }

    fun formatNotificationTitle(match: LiveMatchState, settings: AppSettings): String {
        val scorePart = "${match.homeTeam}  ${match.homeScore} - ${match.awayScore}  ${match.awayTeam}"
        return when {
            match.isCelebratingGoal -> {
                val prefix = if (settings.arabicGoalBanner) "⚽ جوووول!" else "⚽ GOAL!"
                "$prefix  $scorePart"
            }
            match.isRedCardFlash -> "🟥 بطاقة حمراء  •  $scorePart"
            match.isFullTime -> "🏁 نهاية المباراة  •  $scorePart"
            match.isHalfTime -> "⏸ استراحة الشوطين  •  $scorePart"
            else -> scorePart
        }
    }

    private fun formatNotificationBody(match: LiveMatchState): String {
        val timePart = when {
            match.isFullTime -> "انتهت المباراة (${match.minuteDisplay})"
            match.isHalfTime -> "نهاية الشوط الأول (HT)"
            match.isPaused -> "متوقف مؤقتاً • ${match.minuteDisplay}"
            else -> "مباشر الآن • الدقيقة ${match.minuteDisplay}"
        }
        val extra = match.lastEventBanner.takeIf { it.isNotBlank() }?.take(64)
        return if (extra != null) "$timePart  •  $extra" else timePart
    }

    private fun buildSubText(match: LiveMatchState, totalMatches: Int): String {
        val base = match.leagueName.ifBlank { "365Scores Live" }
        return if (totalMatches > 1) "$base (+${totalMatches - 1})" else base
    }

    fun resolveDynamicColors(match: LiveMatchState, settings: AppSettings): Triple<Int, Int, Int> {
        if (match.isRedCardFlash) {
            return Triple(0xFFFF1744.toInt(), 0xFFB71C1C.toInt(), 0xFFFF1744.toInt())
        }
        if (match.isCelebratingGoal) {
            val scorerPrimary = when (match.lastScoringSide) {
                2 -> match.awayPrimaryColor
                else -> match.homePrimaryColor
            }
            val scorerSecondary = when (match.lastScoringSide) {
                2 -> match.awaySecondaryColor
                else -> match.homeSecondaryColor
            }
            return Triple(scorerPrimary, 0xFFFFD700.toInt(), scorerSecondary)
        }

        return when (settings.colorThemeMode) {
            ColorThemeMode.CLUB_DYNAMIC -> {
                Triple(match.homePrimaryColor, match.awayPrimaryColor, match.homePrimaryColor)
            }
            ColorThemeMode.SCORER_BURST -> {
                when {
                    match.homeScore > match.awayScore -> Triple(match.homePrimaryColor, match.homeSecondaryColor, match.homePrimaryColor)
                    match.awayScore > match.homeScore -> Triple(match.awayPrimaryColor, match.awaySecondaryColor, match.awayPrimaryColor)
                    else -> Triple(match.homePrimaryColor, match.awayPrimaryColor, match.homePrimaryColor)
                }
            }
            ColorThemeMode.FAVORITE_CLUB -> {
                val fav = ClubDatabase.findByCode(settings.favoriteClubCode)
                val p = fav?.primaryColor ?: 0xFFA50044.toInt()
                val s = fav?.secondaryColor ?: 0xFF004D98.toInt()
                Triple(p, s, p)
            }
            ColorThemeMode.STEALTH_MONO -> {
                Triple(0xFF00E676.toInt(), 0xFF424242.toInt(), 0xFF00E676.toInt())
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
            textSize = 28f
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

    private fun invokeIfExists(
        target: Any,
        methodName: String,
        paramTypes: Array<Class<*>>,
        args: Array<Any>
    ) {
        try {
            val method = target.javaClass.getMethod(methodName, *paramTypes)
            method.invoke(target, *args)
        } catch (_: Throwable) {
            // Gracefully ignored on older API levels
        }
    }
}
