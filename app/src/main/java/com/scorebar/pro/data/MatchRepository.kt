package com.scorebar.pro.data

import android.content.Context
import android.content.Intent
import com.scorebar.pro.engine.GoalCelebrationEffects
import com.scorebar.pro.engine.LiveUpdateCompat
import com.scorebar.pro.engine.StatusBarPillOverlay
import com.scorebar.pro.model.DiagnosticLogEntry
import com.scorebar.pro.model.LiveMatchState
import com.scorebar.pro.model.MatchEventType
import com.scorebar.pro.model.TimelinePoint
import com.scorebar.pro.service.LiveMatchForegroundService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

object MatchRepository {

    private lateinit var appContext: Context
    private lateinit var settingsRepo: SettingsRepository
    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // All real today's matches fetched from ESPN API
    private val _todayMatches = MutableStateFlow<List<LiveMatchState>>(emptyList())
    val todayMatches: StateFlow<List<LiveMatchState>> = _todayMatches.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _lastSyncError = MutableStateFlow<String?>(null)
    val lastSyncError: StateFlow<String?> = _lastSyncError.asStateFlow()

    // Currently pinned match(es) actively displayed in Now Bar & Status Bar Pill
    private val _pinnedMatches = MutableStateFlow<List<LiveMatchState>>(emptyList())
    val pinnedMatches: StateFlow<List<LiveMatchState>> = _pinnedMatches.asStateFlow()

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
        _logs.value = if (current.size > 40) current.take(40) else current
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }

    fun getActiveMatch(): LiveMatchState? {
        val list = _pinnedMatches.value
        if (list.isEmpty()) return null
        val selected = _activeMatchId.value
        return list.firstOrNull { it.id == selected } ?: list.first()
    }

    fun findMatchByTeamHint(title: String, body: String): LiveMatchState? {
        val combined = "$title $body".lowercase()
        val all = _pinnedMatches.value + _todayMatches.value
        return all.firstOrNull { m ->
            combined.contains(m.homeTeam.lowercase()) ||
                combined.contains(m.awayTeam.lowercase()) ||
                combined.contains(m.homeCode.lowercase()) ||
                combined.contains(m.awayCode.lowercase())
        }
    }

    fun refreshLiveFromInternet(silent: Boolean = false) {
        if (!::appContext.isInitialized) return
        if (!silent) _isRefreshing.value = true
        _lastSyncError.value = null

        repoScope.launch {
            try {
                val fetched = EspnLiveApi.fetchAllTodayMatches()
                val settings = settingsRepo.settings.value
                val favCode = settings.favoriteClubCode

                // Sort: Live first -> Favorite club -> Upcoming -> Finished
                val sorted = fetched.sortedWith(
                    compareByDescending<LiveMatchState> { it.isLive }
                        .thenByDescending {
                            it.homeCode.equals(favCode, ignoreCase = true) ||
                                it.awayCode.equals(favCode, ignoreCase = true)
                        }
                        .thenByDescending { it.isUpcoming }
                )

                _todayMatches.value = sorted

                // Pre-download real PNG logos for top matches so Now Bar & Pill show real crests immediately!
                sorted.take(18).forEach { m ->
                    launch {
                        LogoCache.loadLogo(m.homeLogoUrl, m.homeCode, m.homePrimaryColor, m.homeSecondaryColor)
                        LogoCache.loadLogo(m.awayLogoUrl, m.awayCode, m.awayPrimaryColor, m.awaySecondaryColor)
                    }
                }

                // Auto-pin favorite club if currently live and nothing pinned yet
                if (settings.autoPinFavorite && settings.bridgeEnabled && _pinnedMatches.value.isEmpty()) {
                    val liveFav = sorted.firstOrNull {
                        it.isLive && (it.homeCode.equals(favCode, ignoreCase = true) ||
                            it.awayCode.equals(favCode, ignoreCase = true))
                    }
                    if (liveFav != null) {
                        pinMatch(liveFav)
                    }
                }

                // Update any currently pinned match with fresh live score/clock/goals!
                syncPinnedWithFetched(sorted)
            } catch (_: Throwable) {
                _lastSyncError.value = "تأكد من اتصالك بالإنترنت ثم أعد المحاولة"
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun pollPinnedMatchQuick() {
        val active = getActiveMatch() ?: return
        if (active.isDemo || active.leagueSlug.isBlank()) return
        repoScope.launch {
            val freshLeague = EspnLiveApi.fetchSingleLeague(active.leagueSlug)
            if (freshLeague.isNotEmpty()) {
                syncPinnedWithFetched(freshLeague)
            }
        }
    }

    private suspend fun syncPinnedWithFetched(fetched: List<LiveMatchState>) {
        val currentPinned = _pinnedMatches.value
        if (currentPinned.isEmpty()) return
        val settings = settingsRepo.settings.value

        var anyGoal = false
        var goalMatch: LiveMatchState? = null
        var changed = false

        val updated = currentPinned.map { old ->
            val fresh = fetched.firstOrNull {
                (old.espnEventId.isNotBlank() && it.espnEventId == old.espnEventId) || it.id == old.id
            } ?: return@map old

            // Ensure logos are loaded before pushing notification
            LogoCache.loadLogo(fresh.homeLogoUrl, fresh.homeCode, fresh.homePrimaryColor, fresh.homeSecondaryColor)
            LogoCache.loadLogo(fresh.awayLogoUrl, fresh.awayCode, fresh.awayPrimaryColor, fresh.awaySecondaryColor)

            val homeScored = fresh.homeScore > old.homeScore
            val awayScored = fresh.awayScore > old.awayScore
            val scored = (homeScored || awayScored) && !old.isUpcoming

            val merged = fresh.copy(
                contentIntent = old.contentIntent ?: fresh.contentIntent,
                lastEventType = if (scored) MatchEventType.GOAL else fresh.lastEventType,
                lastScoringSide = when {
                    homeScored -> 1
                    awayScored -> 2
                    else -> fresh.lastScoringSide
                },
                celebrationUntilMs = if (scored) {
                    System.currentTimeMillis() + (settings.celebrationSeconds * 1000L)
                } else {
                    old.celebrationUntilMs
                }
            )
            if (scored) {
                anyGoal = true
                goalMatch = merged
            }
            if (merged.homeScore != old.homeScore || merged.awayScore != old.awayScore ||
                merged.minute != old.minute || merged.clockLabel != old.clockLabel ||
                merged.isHalfTime != old.isHalfTime || merged.isFullTime != old.isFullTime
            ) {
                changed = true
            }
            merged
        }

        if (changed || anyGoal) {
            _pinnedMatches.value = updated
            if (anyGoal && goalMatch != null) {
                fireCelebration(goalMatch!!, isRed = false)
            }
            pushUpdatesToSystem()
        }
    }

    fun pinMatch(match: LiveMatchState) {
        repoScope.launch {
            // Load real PNG logos first so the pill & Now Bar immediately have crisp crests!
            LogoCache.loadLogo(match.homeLogoUrl, match.homeCode, match.homePrimaryColor, match.homeSecondaryColor)
            LogoCache.loadLogo(match.awayLogoUrl, match.awayCode, match.awayPrimaryColor, match.awaySecondaryColor)

            val list = _pinnedMatches.value.toMutableList()
            val idx = list.indexOfFirst { it.id == match.id }
            if (idx >= 0) list[idx] = match else list.add(0, match)
            _pinnedMatches.value = list
            _activeMatchId.value = match.id
            pushUpdatesToSystem()
        }
    }

    fun upsertFromNotification(
        match: LiveMatchState,
        triggerGoalEffects: Boolean = false,
        triggerRedEffects: Boolean = false
    ) {
        repoScope.launch {
            LogoCache.loadLogo(match.homeLogoUrl, match.homeCode, match.homePrimaryColor, match.homeSecondaryColor)
            LogoCache.loadLogo(match.awayLogoUrl, match.awayCode, match.awayPrimaryColor, match.awaySecondaryColor)

            val list = _pinnedMatches.value.toMutableList()
            val idx = list.indexOfFirst { it.id == match.id }
            if (idx >= 0) list[idx] = match else list.add(0, match)
            _pinnedMatches.value = list
            _activeMatchId.value = match.id

            if (triggerGoalEffects || triggerRedEffects) {
                fireCelebration(match, isRed = triggerRedEffects)
            }
            pushUpdatesToSystem()
        }
    }

    private fun fireCelebration(match: LiveMatchState, isRed: Boolean) {
        val settings = settingsRepo.settings.value
        val (c1, c2, _) = LiveUpdateCompat.resolveDynamicColors(match, settings)
        val banner = if (isRed) {
            "🟥 بطاقة حمراء • ${match.homeCode} ${match.homeScore}-${match.awayScore} ${match.awayCode}"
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
            isRedCard = isRed
        )
    }

    fun tickCelebrationExpiration() {
        val now = System.currentTimeMillis()
        val list = _pinnedMatches.value
        if (list.isEmpty()) return
        var changed = false
        val updated = list.map { m ->
            if (m.celebrationUntilMs in 1..now) {
                changed = true
                m.copy(celebrationUntilMs = 0L)
            } else m
        }
        if (changed) {
            _pinnedMatches.value = updated
            pushUpdatesToSystem()
        }
    }

    fun cycleNextMatch() {
        val list = _pinnedMatches.value
        if (list.size <= 1) return
        val idx = list.indexOfFirst { it.id == _activeMatchId.value }
        val nextIdx = if (idx < 0) 0 else (idx + 1) % list.size
        _activeMatchId.value = list[nextIdx].id
        pushUpdatesToSystem()
    }

    fun dismissActiveMatch() {
        val active = getActiveMatch() ?: run {
            stopAllOutputs()
            return
        }
        val remaining = _pinnedMatches.value.filterNot { it.id == active.id }
        _pinnedMatches.value = remaining
        if (remaining.isEmpty()) {
            _activeMatchId.value = null
            stopAllOutputs()
        } else {
            _activeMatchId.value = remaining.first().id
            pushUpdatesToSystem()
        }
    }

    fun clearAllMatches() {
        _pinnedMatches.value = emptyList()
        _activeMatchId.value = null
        stopAllOutputs()
    }

    fun refreshNowBarAndPill() {
        val active = getActiveMatch()
        if (active != null) {
            pushUpdatesToSystem()
        } else {
            StatusBarPillOverlay.hide(appContext)
        }
    }

    fun triggerQuickGoalTest() {
        val existing = getActiveMatch()
        if (existing != null) {
            val settings = settingsRepo.settings.value
            val newMin = (existing.minute.coerceAtLeast(15) + 5).coerceAtMost(90)
            val updated = existing.copy(
                homeScore = existing.homeScore + 1,
                minute = newMin,
                isUpcoming = false,
                isLive = true,
                lastEventType = MatchEventType.GOAL,
                lastEventBanner = "⚽ هدف تجريبي رائع (${newMin}')",
                lastScoringSide = 1,
                celebrationUntilMs = System.currentTimeMillis() + (settings.celebrationSeconds * 1000L),
                timelinePoints = existing.timelinePoints + TimelinePoint(
                    minute = newMin,
                    type = MatchEventType.GOAL,
                    colorInt = existing.homePrimaryColor,
                    description = "⚽ هدف تجريبي"
                )
            )
            upsertFromNotification(updated, triggerGoalEffects = true)
        } else {
            // Start a real-logo Barcelona vs Real Madrid test match with a goal!
            val fcb = ClubDatabase.findByCode("FCB")!!
            val rma = ClubDatabase.findByCode("RMA")!!
            val settings = settingsRepo.settings.value
            val demo = LiveMatchState(
                id = "demo_fcb_rma",
                homeTeam = fcb.displayNameAr,
                awayTeam = rma.displayNameAr,
                homeCode = fcb.code,
                awayCode = rma.code,
                homeLogoUrl = fcb.logoUrl,
                awayLogoUrl = rma.logoUrl,
                homeScore = 2,
                awayScore = 1,
                minute = 67,
                clockLabel = "67'",
                isLive = true,
                leagueName = "الدوري الإسباني • تجربة حية",
                lastEventType = MatchEventType.GOAL,
                lastEventBanner = "⚽ لامين يامال (67')",
                homePrimaryColor = fcb.primaryColor,
                homeSecondaryColor = fcb.secondaryColor,
                awayPrimaryColor = rma.primaryColor,
                awaySecondaryColor = rma.secondaryColor,
                lastScoringSide = 1,
                celebrationUntilMs = System.currentTimeMillis() + (settings.celebrationSeconds * 1000L),
                timelinePoints = listOf(
                    TimelinePoint(23, MatchEventType.GOAL, fcb.primaryColor, "⚽ ليفاندوفسكي"),
                    TimelinePoint(51, MatchEventType.GOAL, rma.primaryColor, "⚽ مبابي"),
                    TimelinePoint(67, MatchEventType.GOAL, fcb.primaryColor, "⚽ لامين يامال")
                ),
                isDemo = true
            )
            upsertFromNotification(demo, triggerGoalEffects = true)
        }
    }

    private fun pushUpdatesToSystem() {
        if (!::appContext.isInitialized) return
        val active = getActiveMatch()
        val settings = settingsRepo.settings.value

        StatusBarPillOverlay.update(appContext, active, settings)

        if (active == null || !settings.bridgeEnabled) {
            stopAllOutputs()
            return
        }

        try {
            val intent = Intent(appContext, LiveMatchForegroundService::class.java).apply {
                action = LiveMatchForegroundService.ACTION_UPDATE
            }
            appContext.startForegroundService(intent)
        } catch (_: Throwable) {
            val notif = LiveUpdateCompat.buildNowBarNotification(
                context = appContext,
                match = active,
                settings = settings,
                totalActiveMatches = _pinnedMatches.value.size
            )
            val nm = appContext.getSystemService(android.app.NotificationManager::class.java)
            nm?.notify(LiveUpdateCompat.LIVE_NOTIFICATION_ID, notif)
        }
    }

    private fun stopAllOutputs() {
        if (!::appContext.isInitialized) return
        StatusBarPillOverlay.hide(appContext)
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
