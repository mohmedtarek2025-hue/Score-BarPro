package com.scorebar.pro.service

import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.scorebar.pro.ScoreBarApplication
import com.scorebar.pro.data.MatchRepository
import com.scorebar.pro.engine.LiveUpdateCompat
import com.scorebar.pro.engine.StatusBarPillOverlay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class LiveMatchForegroundService : Service() {

    companion object {
        const val ACTION_UPDATE = "com.scorebar.pro.FGS_UPDATE"
        const val ACTION_STOP = "com.scorebar.pro.FGS_STOP"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var tickerJob: Job? = null
    private var isInForeground = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopAndClear()
            return START_NOT_STICKY
        }

        val activeMatch = MatchRepository.getActiveMatch()
        if (activeMatch == null) {
            stopAndClear()
            return START_NOT_STICKY
        }

        val app = application as ScoreBarApplication
        val settings = app.settingsRepository.settings.value

        StatusBarPillOverlay.update(this, activeMatch, settings)

        val notification = LiveUpdateCompat.buildNowBarNotification(
            context = this,
            match = activeMatch,
            settings = settings,
            totalActiveMatches = MatchRepository.pinnedMatches.value.size
        )

        if (!isInForeground) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    startForeground(
                        LiveUpdateCompat.LIVE_NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                    )
                } else {
                    startForeground(LiveUpdateCompat.LIVE_NOTIFICATION_ID, notification)
                }
                isInForeground = true
            } catch (_: Throwable) {
                val nm = getSystemService(NotificationManager::class.java)
                nm?.notify(LiveUpdateCompat.LIVE_NOTIFICATION_ID, notification)
            }
        } else {
            val nm = getSystemService(NotificationManager::class.java)
            nm?.notify(LiveUpdateCompat.LIVE_NOTIFICATION_ID, notification)
        }

        ensureTickerRunning()
        return START_STICKY
    }

    private fun ensureTickerRunning() {
        if (tickerJob?.isActive == true) return
        tickerJob = serviceScope.launch {
            var counter = 0
            while (isActive) {
                delay(2_000L)
                counter++
                MatchRepository.tickCelebrationExpiration()
                // Every 20 seconds, fetch live score/minute/goals from ESPN API automatically
                if (counter % 10 == 0) {
                    MatchRepository.pollPinnedMatchQuick()
                }
                if (MatchRepository.pinnedMatches.value.isEmpty()) {
                    stopAndClear()
                    break
                }
            }
        }
    }

    private fun stopAndClear() {
        tickerJob?.cancel()
        tickerJob = null
        StatusBarPillOverlay.hide(this)
        try {
            if (isInForeground) {
                stopForeground(STOP_FOREGROUND_REMOVE)
                isInForeground = false
            }
        } catch (_: Throwable) {
        }
        val nm = getSystemService(NotificationManager::class.java)
        nm?.cancel(LiveUpdateCompat.LIVE_NOTIFICATION_ID)
        stopSelf()
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        StatusBarPillOverlay.hide(this)
        serviceScope.cancel()
        super.onDestroy()
    }
}
