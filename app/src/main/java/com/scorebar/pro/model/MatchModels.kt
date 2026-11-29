package com.scorebar.pro.model

import android.app.PendingIntent

enum class MatchEventType {
    KICKOFF,
    LIVE_UPDATE,
    GOAL,
    PENALTY_GOAL,
    OWN_GOAL,
    RED_CARD,
    VAR_DISALLOWED,
    HALFTIME,
    SECOND_HALF,
    EXTRA_TIME,
    PENALTIES,
    FULLTIME
}

enum class PillFormat(val key: String, val labelAr: String, val preview: String) {
    CODE_SCORE("code_score", "اختصار + نتيجة", "FCB 2-1"),
    SCORE_MINUTE("score_min", "نتيجة + دقيقة", "2-1 • 67'"),
    FULL_COMPACT("full_compact", "مختصر شامل", "FCB 2-1 67'"),
    ARABIC_NAME("arabic_name", "الاسم بالعربي", "برشلونة 2-1")
}

enum class ColorThemeMode(val key: String, val labelAr: String) {
    CLUB_DYNAMIC("club_dynamic", "ديناميكي بلون الناديين"),
    SCORER_BURST("scorer_burst", "لون الفريق المسجّل"),
    FAVORITE_CLUB("favorite_club", "ألوان ناديك المفضل"),
    STEALTH_MONO("stealth_mono", "أحادي أنيق (AMOLED)")
}

enum class VibrationStyle(val key: String, val labelAr: String) {
    OFF("off", "إيقاف"),
    SUBTLE("subtle", "خفيف"),
    GOAL_PULSE("goal_pulse", "نبضة هدف"),
    STADIUM_HYPE("stadium_hype", "احتفال ملعب (قوي)")
}

data class TimelinePoint(
    val minute: Int,
    val type: MatchEventType,
    val colorInt: Int,
    val description: String
)

data class ClubInfo(
    val code: String,
    val displayNameEn: String,
    val displayNameAr: String,
    val primaryColor: Int,
    val secondaryColor: Int,
    val aliases: List<String>
)

data class LiveMatchState(
    val id: String,
    val sourcePackage: String,
    val homeTeam: String,
    val awayTeam: String,
    val homeCode: String,
    val awayCode: String,
    val homeScore: Int,
    val awayScore: Int,
    val minute: Int,
    val stoppageMinute: Int = 0,
    val isHalfTime: Boolean = false,
    val isFullTime: Boolean = false,
    val isPaused: Boolean = false,
    val isExtraTime: Boolean = false,
    val lastEventType: MatchEventType = MatchEventType.LIVE_UPDATE,
    val lastEventBanner: String = "",
    val leagueName: String = "",
    val homePrimaryColor: Int,
    val homeSecondaryColor: Int,
    val awayPrimaryColor: Int,
    val awaySecondaryColor: Int,
    val lastScoringSide: Int = 0, // 0=none, 1=home, 2=away
    val celebrationUntilMs: Long = 0L,
    val lastUpdatedMs: Long = System.currentTimeMillis(),
    val timelinePoints: List<TimelinePoint> = emptyList(),
    val contentIntent: PendingIntent? = null,
    val isDemo: Boolean = false
) {
    val isCelebratingGoal: Boolean
        get() = System.currentTimeMillis() < celebrationUntilMs &&
            (lastEventType == MatchEventType.GOAL ||
                lastEventType == MatchEventType.PENALTY_GOAL ||
                lastEventType == MatchEventType.OWN_GOAL)

    val isRedCardFlash: Boolean
        get() = System.currentTimeMillis() < celebrationUntilMs &&
            lastEventType == MatchEventType.RED_CARD

    val minuteDisplay: String
        get() = when {
            isFullTime -> "FT"
            isHalfTime -> "HT"
            stoppageMinute > 0 -> "${minute}+${stoppageMinute}'"
            minute > 0 -> "${minute}'"
            else -> "LIVE"
        }

    val maxProgressMinute: Int
        get() = if (isExtraTime || minute > 90) 120 else 90
}

data class DiagnosticLogEntry(
    val timestampMs: Long,
    val sourcePackage: String,
    val title: String,
    val text: String,
    val accepted: Boolean,
    val reason: String
)

data class AppSettings(
    val bridgeEnabled: Boolean = true,
    val pillFormat: PillFormat = PillFormat.CODE_SCORE,
    val colorThemeMode: ColorThemeMode = ColorThemeMode.CLUB_DYNAMIC,
    val vibrationStyle: VibrationStyle = VibrationStyle.STADIUM_HYPE,
    val celebrationSeconds: Int = 8,
    val arabicGoalBanner: Boolean = false,
    val edgeGlowEnabled: Boolean = true,
    val edgeGlowThicknessDp: Int = 10,
    val smartNewsFilter: Boolean = true,
    val autoMinuteTicker: Boolean = true,
    val autoDismissMinutes: Int = 10,
    val favoriteClubCode: String = "FCB",
    val listen365Scores: Boolean = true,
    val listenFotMob: Boolean = false,
    val listenSofascore: Boolean = false
)
