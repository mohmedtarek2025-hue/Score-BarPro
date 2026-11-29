package com.scorebar.pro.model

import android.app.PendingIntent

enum class MatchEventType {
    UPCOMING,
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
    SCORE_MINUTE("score_min", "نتيجة + دقيقة", "2-1 67'"),
    CODE_SCORE("code_score", "اختصار + نتيجة", "FCB 2-1"),
    SCORE_ONLY("score_only", "النتيجة فقط", "2 - 1")
}

enum class ColorThemeMode(val key: String, val labelAr: String) {
    CLUB_DYNAMIC("club_dynamic", "تدرّج ألوان الناديين"),
    GOOGLE_BLUE("google_blue", "أزرق جوجل الكلاسيكي"),
    SCORER_BURST("scorer_burst", "لون الفريق المتقدّم"),
    STEALTH_MONO("stealth_mono", "داكن زجاجي (AMOLED)")
}

enum class VibrationStyle(val key: String, val labelAr: String) {
    OFF("off", "إيقاف"),
    SUBTLE("subtle", "خفيف"),
    GOAL_PULSE("goal_pulse", "نبضة هدف"),
    STADIUM_HYPE("stadium_hype", "احتفال ملعب")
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
    val logoUrl: String,
    val aliases: List<String>
)

data class LiveMatchState(
    val id: String,
    val espnEventId: String = "",
    val leagueSlug: String = "",
    val sourcePackage: String = "com.scores365",
    val homeTeam: String,
    val awayTeam: String,
    val homeCode: String,
    val awayCode: String,
    val homeLogoUrl: String = "",
    val awayLogoUrl: String = "",
    val homeScore: Int = 0,
    val awayScore: Int = 0,
    val minute: Int = 0,
    val stoppageMinute: Int = 0,
    val clockLabel: String = "",
    val startTimeIso: String = "",
    val isUpcoming: Boolean = false,
    val isLive: Boolean = false,
    val isHalfTime: Boolean = false,
    val isFullTime: Boolean = false,
    val isExtraTime: Boolean = false,
    val lastEventType: MatchEventType = MatchEventType.LIVE_UPDATE,
    val lastEventBanner: String = "",
    val leagueName: String = "",
    val homePrimaryColor: Int,
    val homeSecondaryColor: Int,
    val awayPrimaryColor: Int,
    val awaySecondaryColor: Int,
    val lastScoringSide: Int = 0,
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
            isUpcoming -> clockLabel.ifBlank { "قريباً" }
            stoppageMinute > 0 -> "${minute}+${stoppageMinute}'"
            minute > 0 -> "${minute}'"
            clockLabel.isNotBlank() -> clockLabel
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
    val statusBarPillEnabled: Boolean = true,
    val pillOffsetXDp: Int = 62,
    val pillOffsetYDp: Int = 3,
    val pillScale: Float = 1.0f,
    val pillFormat: PillFormat = PillFormat.SCORE_MINUTE,
    val colorThemeMode: ColorThemeMode = ColorThemeMode.CLUB_DYNAMIC,
    val vibrationStyle: VibrationStyle = VibrationStyle.STADIUM_HYPE,
    val celebrationSeconds: Int = 8,
    val arabicGoalBanner: Boolean = false,
    val edgeGlowEnabled: Boolean = true,
    val edgeGlowThicknessDp: Int = 10,
    val smartNewsFilter: Boolean = true,
    val autoPinFavorite: Boolean = true,
    val favoriteClubCode: String = "FCB",
    val listen365Scores: Boolean = true,
    val listenFotMob: Boolean = false,
    val listenSofascore: Boolean = false
)
