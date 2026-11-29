package com.scorebar.pro.data

import android.content.Context
import android.content.Intent
import com.scorebar.pro.engine.GoalCelebrationEffects
import com.scorebar.pro.engine.LiveUpdateCompat
import com.scorebar.pro.model.DiagnosticLogEntry
import com.scorebar.pro.model.LiveMatchState
import com.scorebar.pro.model.MatchEventType
import com.scorebar.pro.model.TimelinePoint
import com.scorebar.pro.service.LiveMatchForegroundService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object MatchRepository {

    private lateinit var appContext: Context
    private lateinit var settingsRepo: SettingsRepository

    private val _matches = MutableStateFlow<List<LiveMatchState>>(emptyList())
    val matches: StateFlow<List<LiveMatchState>> = _matches.asStateFlow()

    private val _activeMatchId = MutableStateFlow<String?>(null)
    val activeMatchId: StateFlow<String?> = _activeMatchId.asStateFlow()

    private val _logs = MutableStateFlow<List<DiagnosticLogEntry>>(emptyList())
    val logs: StateFlow<List<DiagnosticLogEntry>> = _logs.asStateFlow()

    private val _listenerConnected = MutableStateFlow(false)
    val listenerConnected: StateFlow<Boolean> = _listenerConnected.asStateFlow()

    fun init(context: Context, settingsRepository: SettingsRepository) {
        appContext = context.applicationContext
        settingsRepo = settingsRepository
    }

    fun setListenerConnected(connected: Boolean) {
        _listenerConnected.value = connected
    }

    fun addLog(entry: DiagnosticLogEntry) {
        val current = _logs.value.toMutableList()
        current.add(0, entry)
        if (current.size > 40) {
            _logs.value = current.take(40)
        } else {
            _logs.value = current
        }
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }

    fun getActiveMatch(): LiveMatchState? {
        val list = _matches.value
        if (list.isEmpty()) return null
        val selected = _activeMatchId.value
        return list.firstOrNull { it.id == selected } ?: list.first()
    }

    fun findMatchByTeamHint(title: String, body: String): LiveMatchState? {
        val combined = "$title $body".lowercase()
        return _matches.value.firstOrNull { m ->
            combined.contains(m.homeTeam.lowercase()) ||
                combined.contains(m.awayTeam.lowercase()) ||
                combined.contains(m.homeCode.lowercase()) ||
                combined.contains(m.awayCode.lowercase())
        }
    }

    fun upsertMatch(
        match: LiveMatchState,
        triggerGoalEffects: Boolean = false,
        triggerRedEffects: Boolean = false
    ) {
        val settings = settingsRepo.settings.value
        val list = _matches.value.toMutableList()
        val idx = list.indexOfFirst { it.id == match.id }
        if (idx >= 0) {
            list[idx] = match
        } else {
            list.add(0, match)
        }

        // Priority sort: Favorite club match stays at top
        val favCode = settings.favoriteClubCode
        list.sortByDescending { m ->
            val isFav = m.homeCode.equals(favCode, ignoreCase = true) ||
                m.awayCode.equals(favCode, ignoreCase = true)
            (if (isFav) 1_000_000_000L else 0L) + m.lastUpdatedMs
        }

        _matches.value = list

        val currentActive = _activeMatchId.value
        val isFavMatch = match.homeCode.equals(favCode, ignoreCase = true) ||
            match.awayCode.equals(favCode, ignoreCase = true)
        if (currentActive == null || triggerGoalEffects || triggerRedEffects || isFavMatch || list.none { it.id == currentActive }) {
            _activeMatchId.value = match.id
        }

        if (triggerGoalEffects || triggerRedEffects) {
            val (c1, c2, _) = LiveUpdateCompat.resolveDynamicColors(match, settings)
            val banner = if (triggerRedEffects) {
                "🟥 RED CARD • ${match.homeCode} ${match.homeScore}-${match.awayScore} ${match.awayCode}"
            } else {
                val word = if (settings.arabicGoalBanner) "⚽ جوووول!" else "⚽ GOAL!"
                "$word  ${match.homeCode} ${match.homeScore}-${match.awayScore} ${match.awayCode}"
            }
            GoalCelebrationEffects.triggerGoalFeedback(
                context = appContext,
                settings = settings,
                primaryColor = c1,
                secondaryColor = c2,
                bannerText = banner,
                isRedCard = triggerRedEffects
            )
        }

        startOrRefreshLiveService()
    }

    fun tickLiveClocks() {
        val settings = settingsRepo.settings.value
        val now = System.currentTimeMillis()
        val currentList = _matches.value
        if (currentList.isEmpty()) return

        var changed = false
        val updated = currentList.mapNotNull { match ->
            // Auto-dismiss finished matches after configured minutes
            if (match.isFullTime && settings.autoDismissMinutes > 0) {
                val elapsedMin = (now - match.lastUpdatedMs) / 60_000L
                if (elapsedMin >= settings.autoDismissMinutes) {
                    changed = true
                    return@mapNotNull null
                }
            }

            // Refresh UI/Notification right after celebration timer expires
            if (match.celebrationUntilMs in 1..now) {
                changed = true
                return@mapNotNull match.copy(celebrationUntilMs = 0L)
            }

            // Auto-advance minute once per 60 seconds when match is actively playing
            if (settings.autoMinuteTicker && !match.isPaused && !match.isHalfTime && !match.isFullTime) {
                val elapsedSec = (now - match.lastUpdatedMs) / 1000L
                if (elapsedSec >= 60L) {
                    changed = true
                    var nextMin = match.minute + 1
                    var nextStoppage = match.stoppageMinute
                    if (match.minute == 45 && nextStoppage < 8) {
                        nextMin = 45
                        nextStoppage += 1
                    } else if (match.minute == 90 && !match.isExtraTime && nextStoppage < 10) {
                        nextMin = 90
                        nextStoppage += 1
                    }
                    return@mapNotNull match.copy(
                        minute = nextMin.coerceAtMost(120),
                        stoppageMinute = nextStoppage,
                        lastUpdatedMs = now
                    )
                }
            }
            match
        }

        if (changed) {
            _matches.value = updated
            if (updated.isEmpty()) {
                _activeMatchId.value = null
                stopLiveService()
            } else {
                if (updated.none { it.id == _activeMatchId.value }) {
                    _activeMatchId.value = updated.first().id
                }
                startOrRefreshLiveService()
            }
        }
    }

    fun bumpActiveMinute(delta: Int = 1) {
        val active = getActiveMatch() ?: return
        val next = (active.minute + delta).coerceIn(1, 120)
        upsertMatch(
            active.copy(
                minute = next,
                isHalfTime = false,
                isFullTime = false,
                isPaused = false,
                lastUpdatedMs = System.currentTimeMillis()
            )
        )
    }

    fun togglePauseActiveMatch() {
        val active = getActiveMatch() ?: return
        upsertMatch(
            active.copy(
                isPaused = !active.isPaused,
                lastUpdatedMs = System.currentTimeMillis()
            )
        )
    }

    fun cycleNextMatch() {
        val list = _matches.value
        if (list.size <= 1) return
        val idx = list.indexOfFirst { it.id == _activeMatchId.value }
        val nextIdx = if (idx < 0) 0 else (idx + 1) % list.size
        _activeMatchId.value = list[nextIdx].id
        startOrRefreshLiveService()
    }

    fun dismissActiveMatch() {
        val active = getActiveMatch() ?: run {
            stopLiveService()
            return
        }
        val remaining = _matches.value.filterNot { it.id == active.id }
        _matches.value = remaining
        if (remaining.isEmpty()) {
            _activeMatchId.value = null
            stopLiveService()
        } else {
            _activeMatchId.value = remaining.first().id
            startOrRefreshLiveService()
        }
    }

    fun clearAllMatches() {
        _matches.value = emptyList()
        _activeMatchId.value = null
        stopLiveService()
    }

    fun refreshNowBar() {
        if (_matches.value.isNotEmpty()) {
            startOrRefreshLiveService()
        }
    }

    // --- Built-in Match Lab / Simulator ---

    fun startDemoMatch(homeCode: String = "FCB", awayCode: String = "RMA") {
        val home = ClubDatabase.findByCode(homeCode) ?: ClubDatabase.clubs.first()
        val away = ClubDatabase.findByCode(awayCode) ?: ClubDatabase.clubs[1]
        val demo = LiveMatchState(
            id = "demo_${home.code}_${away.code}".lowercase(),
            sourcePackage = "com.scores365",
            homeTeam = home.displayNameAr,
            awayTeam = away.displayNameAr,
            homeCode = home.code,
            awayCode = away.code,
            homeScore = 0,
            awayScore = 0,
            minute = 12,
            leagueName = "لا ليغا • 365Scores",
            lastEventType = MatchEventType.KICKOFF,
            lastEventBanner = "انطلاق المباراة • محاكاة حية",
            homePrimaryColor = home.primaryColor,
            homeSecondaryColor = home.secondaryColor,
            awayPrimaryColor = away.primaryColor,
            awaySecondaryColor = away.secondaryColor,
            isDemo = true
        )
        upsertMatch(demo)
    }

    fun triggerDemoGoal(homeSide: Boolean) {
        val active = getActiveMatch() ?: run {
            startDemoMatch()
            getActiveMatch() ?: return
        }
        val settings = settingsRepo.settings.value
        val newHome = if (homeSide) active.homeScore + 1 else active.homeScore
        val newAway = if (!homeSide) active.awayScore + 1 else active.awayScore
        val newMin = (active.minute + 7).coerceAtMost(90)
        val scorerClub = if (homeSide) active.homeTeam else active.awayTeam
        val ptColor = if (homeSide) active.homePrimaryColor else active.awayPrimaryColor
        val updatedPoints = active.timelinePoints + TimelinePoint(
            minute = newMin,
            type = MatchEventType.GOAL,
            colorInt = ptColor,
            description = "هدف $scorerClub ($newMin')"
        )
        val updated = active.copy(
            homeScore = newHome,
            awayScore = newAway,
            minute = newMin,
            isHalfTime = false,
            isFullTime = false,
            isPaused = false,
            lastEventType = MatchEventType.GOAL,
            lastEventBanner = "هدف لصالح $scorerClub في الدقيقة $newMin'",
            lastScoringSide = if (homeSide) 1 else 2,
            celebrationUntilMs = System.currentTimeMillis() + (settings.celebrationSeconds * 1000L),
            lastUpdatedMs = System.currentTimeMillis(),
            timelinePoints = updatedPoints
        )
        upsertMatch(updated, triggerGoalEffects = true)
    }

    fun triggerDemoRedCard() {
        val active = getActiveMatch() ?: return
        val settings = settingsRepo.settings.value
        val newMin = (active.minute + 4).coerceAtMost(90)
        val updatedPoints = active.timelinePoints + TimelinePoint(
            minute = newMin,
            type = MatchEventType.RED_CARD,
            colorInt = 0xFFFF1744.toInt(),
            description = "بطاقة حمراء ($newMin')"
        )
        val updated = active.copy(
            minute = newMin,
            lastEventType = MatchEventType.RED_CARD,
            lastEventBanner = "بطاقة حمراء مباشرة في الدقيقة $newMin'",
            celebrationUntilMs = System.currentTimeMillis() + (settings.celebrationSeconds * 1000L),
            lastUpdatedMs = System.currentTimeMillis(),
            timelinePoints = updatedPoints
        )
        upsertMatch(updated, triggerRedEffects = true)
    }

    fun triggerDemoHalfTime() {
        val active = getActiveMatch() ?: return
        upsertMatch(
            active.copy(
                minute = 45,
                stoppageMinute = 0,
                isHalfTime = true,
                isPaused = true,
                lastEventType = MatchEventType.HALFTIME,
                lastEventBanner = "نهاية الشوط الأول",
                celebrationUntilMs = 0L,
                lastUpdatedMs = System.currentTimeMillis()
            )
        )
    }

    fun triggerDemoFullTime() {
        val active = getActiveMatch() ?: return
        upsertMatch(
            active.copy(
                minute = 90,
                stoppageMinute = 0,
                isHalfTime = false,
                isFullTime = true,
                isPaused = true,
                lastEventType = MatchEventType.FULLTIME,
                lastEventBanner = "صافرة النهاية",
                celebrationUntilMs = 0L,
                lastUpdatedMs = System.currentTimeMillis()
            )
        )
    }

    private fun startOrRefreshLiveService() {
        if (!::appContext.isInitialized) return
        try {
            val intent = Intent(appContext, LiveMatchForegroundService::class.java).apply {
                action = LiveMatchForegroundService.ACTION_UPDATE
            }
            appContext.startForegroundService(intent)
        } catch (_: Throwable) {
            // Fallback: post directly if FGS start was blocked in background edge case
            val match = getActiveMatch() ?: return
            val notif = LiveUpdateCompat.buildNowBarNotification(
                context = appContext,
                match = match,
                settings = settingsRepo.settings.value,
                totalActiveMatches = _matches.value.size
            )
            val nm = appContext.getSystemService(android.app.NotificationManager::class.java)
            nm?.notify(LiveUpdateCompat.LIVE_NOTIFICATION_ID, notif)
        }
    }

    private fun stopLiveService() {
        if (!::appContext.isInitialized) return
        try {
            val intent = Intent(appContext, LiveMatchForegroundService::class.java).apply {
                action = LiveMatchForegroundService.ACTION_STOP
            }
            appContext.startService(intent)
        } catch (_: Throwable) {
        }
        val nm = appContext.getSystemService(android.app.NotificationManager::class.java)
        nm?.cancel(LiveUpdateCompat.LIVE_NOTIFICATION_ID)
    }
}
