package com.scorebar.pro.data

import com.scorebar.pro.model.LiveMatchState
import com.scorebar.pro.model.MatchEventType
import com.scorebar.pro.model.TimelinePoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class LeagueSource(
    val slug: String,
    val nameAr: String
)

object EspnLiveApi {

    val leagues: List<LeagueSource> = listOf(
        LeagueSource("esp.1", "الدوري الإسباني"),
        LeagueSource("eng.1", "الدوري الإنجليزي"),
        LeagueSource("ita.1", "الدوري الإيطالي"),
        LeagueSource("uefa.champions", "دوري أبطال أوروبا"),
        LeagueSource("ger.1", "الدوري الألماني"),
        LeagueSource("fra.1", "الدوري الفرنسي"),
        LeagueSource("uefa.europa", "الدوري الأوروبي"),
        LeagueSource("egy.1", "الدوري المصري"),
        LeagueSource("ksa.1", "دوري روشن السعودي")
    )

    suspend fun fetchAllTodayMatches(): List<LiveMatchState> = coroutineScope {
        val deferreds = leagues.map { league ->
            async(Dispatchers.IO) { fetchLeague(league) }
        }
        val combined = deferreds.awaitAll().flatten()
        combined.distinctBy { it.id }
    }

    suspend fun fetchSingleLeague(slug: String): List<LiveMatchState> = withContext(Dispatchers.IO) {
        val league = leagues.firstOrNull { it.slug == slug } ?: LeagueSource(slug, slug)
        fetchLeague(league)
    }

    private fun fetchLeague(league: LeagueSource): List<LiveMatchState> {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL("https://site.api.espn.com/apis/site/v2/sports/soccer/${league.slug}/scoreboard")
            conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "ScoreBarPro/2.0")
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return emptyList()
            val jsonText = conn.inputStream.bufferedReader().use { it.readText() }
            parseScoreboardJson(jsonText, league)
        } catch (_: Throwable) {
            emptyList()
        } finally {
            conn?.disconnect()
        }
    }

    private fun parseScoreboardJson(jsonText: String, league: LeagueSource): List<LiveMatchState> {
        val result = mutableListOf<LiveMatchState>()
        val root = JSONObject(jsonText)
        val events = root.optJSONArray("events") ?: return emptyList()

        for (i in 0 until events.length()) {
            val event = events.optJSONObject(i) ?: continue
            val eventId = event.optString("id", "")
            val dateIso = event.optString("date", "")
            val competitions = event.optJSONArray("competitions") ?: continue
            val comp = competitions.optJSONObject(0) ?: continue
            val competitors = comp.optJSONArray("competitors") ?: continue
            if (competitors.length() < 2) continue

            var homeObj: JSONObject? = null
            var awayObj: JSONObject? = null
            for (c in 0 until competitors.length()) {
                val obj = competitors.optJSONObject(c) ?: continue
                if (obj.optString("homeAway") == "home") homeObj = obj else awayObj = obj
            }
            if (homeObj == null || awayObj == null) {
                homeObj = competitors.optJSONObject(0)
                awayObj = competitors.optJSONObject(1)
            }
            if (homeObj == null || awayObj == null) continue

            val homeTeamJson = homeObj.optJSONObject("team") ?: continue
            val awayTeamJson = awayObj.optJSONObject("team") ?: continue

            val homeNameRaw = homeTeamJson.optString("shortDisplayName").ifBlank { homeTeamJson.optString("displayName") }
            val awayNameRaw = awayTeamJson.optString("shortDisplayName").ifBlank { awayTeamJson.optString("displayName") }
            val homeTeamId = homeTeamJson.optString("id", "")
            val awayTeamId = awayTeamJson.optString("id", "")

            val homeDisplayAr = ClubDatabase.resolveArabicName(homeNameRaw)
            val awayDisplayAr = ClubDatabase.resolveArabicName(awayNameRaw)

            val homeCode = ClubDatabase.findClub(homeNameRaw)?.code
                ?: homeTeamJson.optString("abbreviation").ifBlank { ClubDatabase.resolveCode(homeNameRaw) }
            val awayCode = ClubDatabase.findClub(awayNameRaw)?.code
                ?: awayTeamJson.optString("abbreviation").ifBlank { ClubDatabase.resolveCode(awayNameRaw) }

            val homeLogo = ClubDatabase.resolveLogoUrl(homeNameRaw, homeTeamJson.optString("logo", ""))
            val awayLogo = ClubDatabase.resolveLogoUrl(awayNameRaw, awayTeamJson.optString("logo", ""))

            val homeColors = ClubDatabase.resolveColors(
                rawName = homeNameRaw,
                apiPrimaryHex = homeTeamJson.optString("color", ""),
                apiAltHex = homeTeamJson.optString("alternateColor", "")
            )
            val awayColors = ClubDatabase.resolveColors(
                rawName = awayNameRaw,
                apiPrimaryHex = awayTeamJson.optString("color", ""),
                apiAltHex = awayTeamJson.optString("alternateColor", "")
            )

            val homeScore = homeObj.optString("score", "0").toIntOrNull() ?: 0
            val awayScore = awayObj.optString("score", "0").toIntOrNull() ?: 0

            val status = comp.optJSONObject("status")
            val displayClock = status?.optString("displayClock", "").orEmpty()
            val statusType = status?.optJSONObject("type")
            val state = statusType?.optString("state", "pre").orEmpty() // pre | in | post
            val shortDetail = statusType?.optString("shortDetail", "").orEmpty()
            val desc = statusType?.optString("description", "").orEmpty()

            val isUpcoming = state == "pre"
            val isFullTime = state == "post" || shortDetail.equals("FT", ignoreCase = true)
            val isHalfTime = shortDetail.equals("HT", ignoreCase = true) || desc.contains("Halftime", ignoreCase = true)
            val isLive = state == "in"

            val (minute, stoppage) = parseClock(displayClock, isHalfTime, isFullTime)
            val clockLabel = when {
                isFullTime -> "FT"
                isHalfTime -> "HT"
                isUpcoming -> formatLocalKickoffTime(dateIso)
                displayClock.isNotBlank() -> displayClock
                else -> shortDetail
            }

            // Parse match events (Goals + Red Cards)
            val points = mutableListOf<TimelinePoint>()
            var lastBanner = if (isUpcoming) "تنطلق الساعة $clockLabel" else league.nameAr
            var lastScoringSide = 0

            val details = comp.optJSONArray("details")
            if (details != null) {
                for (d in 0 until details.length()) {
                    val det = details.optJSONObject(d) ?: continue
                    val isGoal = det.optBoolean("scoringPlay", false)
                    val isRed = det.optBoolean("redCard", false)
                    if (!isGoal && !isRed) continue

                    val detClock = det.optJSONObject("clock")?.optString("displayValue", "").orEmpty()
                    val (evMin, _) = parseClock(detClock, false, false)
                    val evTeamId = det.optJSONObject("team")?.optString("id", "").orEmpty()
                    val athletes = det.optJSONArray("athletesInvolved")
                    val playerName = athletes?.optJSONObject(0)?.optString("shortName")
                        ?.ifBlank { athletes.optJSONObject(0)?.optString("displayName").orEmpty() }
                        .orEmpty()

                    val isHomeEvent = evTeamId == homeTeamId
                    val ptColor = when {
                        isRed -> 0xFFFF1744.toInt()
                        isHomeEvent -> homeColors.first
                        else -> awayColors.first
                    }
                    val descText = when {
                        isRed -> "🟥 $playerName ($detClock)"
                        else -> "⚽ $playerName ($detClock)"
                    }
                    points.add(
                        TimelinePoint(
                            minute = evMin.coerceAtLeast(1),
                            type = if (isRed) MatchEventType.RED_CARD else MatchEventType.GOAL,
                            colorInt = ptColor,
                            description = descText
                        )
                    )
                    lastBanner = descText
                    if (isGoal) lastScoringSide = if (isHomeEvent) 1 else 2
                }
            }

            val matchId = "${homeCode}_${awayCode}".lowercase()
            val eventType = when {
                isFullTime -> MatchEventType.FULLTIME
                isHalfTime -> MatchEventType.HALFTIME
                isUpcoming -> MatchEventType.UPCOMING
                else -> MatchEventType.LIVE_UPDATE
            }

            result.add(
                LiveMatchState(
                    id = matchId,
                    espnEventId = eventId,
                    leagueSlug = league.slug,
                    sourcePackage = "com.scores365",
                    homeTeam = homeDisplayAr,
                    awayTeam = awayDisplayAr,
                    homeCode = homeCode,
                    awayCode = awayCode,
                    homeLogoUrl = homeLogo,
                    awayLogoUrl = awayLogo,
                    homeScore = homeScore,
                    awayScore = awayScore,
                    minute = minute,
                    stoppageMinute = stoppage,
                    clockLabel = clockLabel,
                    startTimeIso = dateIso,
                    isUpcoming = isUpcoming,
                    isLive = isLive,
                    isHalfTime = isHalfTime,
                    isFullTime = isFullTime,
                    isExtraTime = minute > 90 && !isFullTime,
                    lastEventType = eventType,
                    lastEventBanner = lastBanner,
                    leagueName = league.nameAr,
                    homePrimaryColor = homeColors.first,
                    homeSecondaryColor = homeColors.second,
                    awayPrimaryColor = awayColors.first,
                    awaySecondaryColor = awayColors.second,
                    lastScoringSide = lastScoringSide,
                    lastUpdatedMs = System.currentTimeMillis(),
                    timelinePoints = points
                )
            )
        }
        return result
    }

    private fun parseClock(clock: String, isHalfTime: Boolean, isFullTime: Boolean): Pair<Int, Int> {
        if (isFullTime) return 90 to 0
        if (isHalfTime) return 45 to 0
        val regex = Regex("(\\d{1,3})(?:\\s*\\+\\s*(\\d{1,2}))?")
        val m = regex.find(clock) ?: return 0 to 0
        val base = m.groupValues[1].toIntOrNull() ?: 0
        val extra = m.groupValues[2].toIntOrNull() ?: 0
        return base.coerceIn(0, 125) to extra
    }

    private fun formatLocalKickoffTime(iso: String): String {
        if (iso.isBlank()) return "اليوم"
        val patterns = listOf("yyyy-MM-dd'T'HH:mm'Z'", "yyyy-MM-dd'T'HH:mm:ss'Z'")
        for (p in patterns) {
            try {
                val parser = SimpleDateFormat(p, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val date = parser.parse(iso) ?: continue
                val out = SimpleDateFormat("h:mm a", Locale("ar")).apply {
                    timeZone = TimeZone.getDefault()
                }
                return out.format(date)
            } catch (_: Throwable) {
            }
        }
        return "اليوم"
    }
}
