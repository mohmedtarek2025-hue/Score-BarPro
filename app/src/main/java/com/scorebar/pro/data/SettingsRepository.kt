package com.scorebar.pro.data

import android.content.Context
import android.content.SharedPreferences
import com.scorebar.pro.model.AppSettings
import com.scorebar.pro.model.ColorThemeMode
import com.scorebar.pro.model.PillFormat
import com.scorebar.pro.model.VibrationStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("scorebar_pro_prefs", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun load(): AppSettings {
        val pillKey = prefs.getString("pill_format", PillFormat.CODE_SCORE.key)
        val colorKey = prefs.getString("color_theme", ColorThemeMode.CLUB_DYNAMIC.key)
        val vibKey = prefs.getString("vibration_style", VibrationStyle.STADIUM_HYPE.key)
        return AppSettings(
            bridgeEnabled = prefs.getBoolean("bridge_enabled", true),
            pillFormat = PillFormat.entries.firstOrNull { it.key == pillKey } ?: PillFormat.CODE_SCORE,
            colorThemeMode = ColorThemeMode.entries.firstOrNull { it.key == colorKey } ?: ColorThemeMode.CLUB_DYNAMIC,
            vibrationStyle = VibrationStyle.entries.firstOrNull { it.key == vibKey } ?: VibrationStyle.STADIUM_HYPE,
            celebrationSeconds = prefs.getInt("celebration_sec", 8).coerceIn(4, 15),
            arabicGoalBanner = prefs.getBoolean("arabic_goal_banner", false),
            edgeGlowEnabled = prefs.getBoolean("edge_glow_enabled", true),
            edgeGlowThicknessDp = prefs.getInt("edge_glow_dp", 10).coerceIn(5, 18),
            smartNewsFilter = prefs.getBoolean("smart_news_filter", true),
            autoMinuteTicker = prefs.getBoolean("auto_minute_ticker", true),
            autoDismissMinutes = prefs.getInt("auto_dismiss_min", 10),
            favoriteClubCode = prefs.getString("favorite_club", "FCB") ?: "FCB",
            listen365Scores = prefs.getBoolean("listen_365", true),
            listenFotMob = prefs.getBoolean("listen_fotmob", false),
            listenSofascore = prefs.getBoolean("listen_sofascore", false)
        )
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_settings.value)
        _settings.value = updated
        prefs.edit()
            .putBoolean("bridge_enabled", updated.bridgeEnabled)
            .putString("pill_format", updated.pillFormat.key)
            .putString("color_theme", updated.colorThemeMode.key)
            .putString("vibration_style", updated.vibrationStyle.key)
            .putInt("celebration_sec", updated.celebrationSeconds)
            .putBoolean("arabic_goal_banner", updated.arabicGoalBanner)
            .putBoolean("edge_glow_enabled", updated.edgeGlowEnabled)
            .putInt("edge_glow_dp", updated.edgeGlowThicknessDp)
            .putBoolean("smart_news_filter", updated.smartNewsFilter)
            .putBoolean("auto_minute_ticker", updated.autoMinuteTicker)
            .putInt("auto_dismiss_min", updated.autoDismissMinutes)
            .putString("favorite_club", updated.favoriteClubCode)
            .putBoolean("listen_365", updated.listen365Scores)
            .putBoolean("listen_fotmob", updated.listenFotMob)
            .putBoolean("listen_sofascore", updated.listenSofascore)
            .apply()
    }
}
