package com.scorebar.pro

import android.app.Application
import com.scorebar.pro.data.LogoCache
import com.scorebar.pro.data.MatchRepository
import com.scorebar.pro.data.SettingsRepository
import com.scorebar.pro.engine.LiveUpdateCompat

class ScoreBarApplication : Application() {

    lateinit var settingsRepository: SettingsRepository
        private set

    override fun onCreate() {
        super.onCreate()
        LogoCache.init(this)
        settingsRepository = SettingsRepository(this)
        LiveUpdateCompat.ensureChannels(this)
        MatchRepository.init(this, settingsRepository)
    }
}
