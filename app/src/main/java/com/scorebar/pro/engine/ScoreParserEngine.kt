package com.scorebar.pro.engine

import android.app.PendingIntent
import android.graphics.Bitmap
import com.scorebar.pro.data.ClubDatabase
import com.scorebar.pro.model.LiveMatchState
import com.scorebar.pro.model.MatchEventType
import com.scorebar.pro.model.TimelinePoint

data class ParsedMatchResult(
    val accepted: Boolean,
    val reason: String,
    val match: LiveMatchState? = null,
    val isUrgentGoal: Boolean = false,
    val isUrgentRedCard: Boolean = false
)

object ScoreParserEngine {

    private val scoreRegex = Regex("(?<!\\d)(\\d{1,2})\\s*[-:]\\s*(\\d{1,2})(?!\\d)")
    private val minuteRegex = Regex("(?:^|\\s|\\(|\\[)(\\d{1,3})(?:\\s*\\+\\s*(\\d{1,2}))?\\s*['’′](?:\\s|$|\\)|\\]|,|\\.)")
    private val arabicMinuteRegex = Regex("(?:الدقيقة|د)\\s*(\\d{1,3})(?:\\s*\\+\\s*(\\d{1,2}))?")
    private val preMatchCountdownRegex = Regex("(?:تبدأ بعد|تبدأ خلال|starts in|kick[- ]?off in)\\s*(\\d{1,3})", RegexOption.IGNORE_CASE)

    private val goalKeywords = listOf(
        "goal", "goooal", "gooal", "⚽", "هدف", "جووول", "جول", "قووول", "سجل", "أحرز", "احرز"
    )
    private val penaltyKeywords = listOf(
        "penalty", "pen.", "ركلة جزاء", "ضربة جزاء"
    )
    private val ownGoalKeywords = listOf(
        "own goal", "og", "هدف عكسي", "بالخطأ في مرماه", "في مرماه"
    )
    private val varCancelKeywords = listOf(
        "disallowed", "cancelled", "canceled", "no goal", "var", "إلغاء الهدف", "الغاء الهدف", "هدف ملغي"
    )
    private val redCardKeywords = listOf(
        "red card", "sent off", "🟥", "بطاقة حمراء", "طرد", "كارت أحمر", "كارت احمر"
    )
    private val kickoffKeywords = listOf(
        "kick-off", "kick off", "kickoff", "started", "بداية المباراة", "انطلاق المباراة", "بدأت المباراة", "بداية اللقاء"
    )
    private val halfTimeKeywords = listOf(
        "half time", "half-time", "halftime", "ht", "نهاية الشوط الأول", "نهاية الشوط الاول", "استراحة", "بين الشوطين"
    )
    private val secondHalfKeywords = listOf(
        "2nd half", "second half", "بداية الشوط الثاني", "انطلاق الشوط الثاني"
    )
    private val fullTimeKeywords = listOf(
        "full time", "full-time", "fulltime", "ft", "final", "نهاية المباراة", "انتهت المباراة", "نهاية اللقاء", "صافرة النهاية"
    )
    private val newsNoiseKeywords = listOf(
        "اجتماع", "إمكانية عودة", "امكانية عودة", "صفقة", "انتقالات", "تقرير", "رسمياً:", "عاجل:",
        "حسم ملف", "مفاوضات", "تصريح", "مؤتمر صحفي", "تدريبات", "تشكيل متوقع",
        "transfer", "rumor", "rumour", "official:", "breaking:", "report:", "interview", "injury update", "lineup predicted"
    )

    fun parseNotification(
        sourcePackage: String,
        rawTitle: String,
        rawText: String,
        rawSubText: String,
        bigText: String,
        existingMatch: LiveMatchState?,
        largeIcon: Bitmap?,
        contentIntent: PendingIntent?,
        smartNewsFilter: Boolean,
        celebrationSeconds: Int
    ): ParsedMatchResult {
        val title = rawTitle.trim()
        val body = (if (bigText.length > rawText.length) bigText else rawText).trim()
        val combined = listOf(title, body, rawSubText).filter { it.isNotBlank() }.joinToString(" | ")
        val lower = combined.lowercase()

        if (combined.isBlank()) {
            return ParsedMatchResult(false, "إشعار فارغ")
        }

        val scoreMatch = scoreRegex.find(title) ?: scoreRegex.find(body)
        val hasScore = scoreMatch != null
        val preMatchCountdown = preMatchCountdownRegex.find(combined)
        val isPreMatch = preMatchCountdown != null && !hasScore

        val eventType = if (isPreMatch) MatchEventType.UPCOMING else detectEventType(lower)
        val hasDashTeams = title.contains(" - ") || title.contains(" – ") || title.contains(" vs ") || title.contains(" ضد ")
        val hasMatchKeyword = eventType != MatchEventType.LIVE_UPDATE ||
            hasDashTeams ||
            minuteRegex.containsMatchIn(combined) ||
            arabicMinuteRegex.containsMatchIn(combined)

        if (smartNewsFilter && !hasScore && !isPreMatch) {
            val looksLikeNews = newsNoiseKeywords.any { lower.contains(it) }
            if (looksLikeNews || !hasMatchKeyword) {
                return ParsedMatchResult(false, "تمت الفلترة كخبر رياضي وليس مباراة")
            }
        }

        if (!hasScore && !hasMatchKeyword) {
            return ParsedMatchResult(false, "لا توجد نتيجة أو حدث مباراة")
        }

        val (parsedHomeScore, parsedAwayScore) = if (scoreMatch != null) {
            (scoreMatch.groupValues[1].toIntOrNull() ?: 0) to
                (scoreMatch.groupValues[2].toIntOrNull() ?: 0)
        } else {
            (existingMatch?.homeScore ?: 0) to (existingMatch?.awayScore ?: 0)
        }

        val (homeTeamRaw, awayTeamRaw) = extractTeams(title, body, scoreMatch, existingMatch)
        if (homeTeamRaw.isBlank() || awayTeamRaw.isBlank()) {
            return ParsedMatchResult(false, "تعذر تحديد أسماء الفريقين")
        }

        val homeNameAr = ClubDatabase.resolveArabicName(homeTeamRaw)
        val awayNameAr = ClubDatabase.resolveArabicName(awayTeamRaw)
        val homeCode = ClubDatabase.resolveCode(homeTeamRaw)
        val awayCode = ClubDatabase.resolveCode(awayTeamRaw)
        val homeLogo = ClubDatabase.resolveLogoUrl(homeTeamRaw, existingMatch?.homeLogoUrl.orEmpty())
        val awayLogo = ClubDatabase.resolveLogoUrl(awayTeamRaw, existingMatch?.awayLogoUrl.orEmpty())
        val homeColors = ClubDatabase.resolveColors(homeTeamRaw, fallbackIcon = largeIcon)
        val awayColors = ClubDatabase.resolveColors(awayTeamRaw)

        val minuteInfo = extractMinute(combined)
        val prevMinute = existingMatch?.minute ?: 0
        val minute = when {
            isPreMatch -> 0
            eventType == MatchEventType.KICKOFF -> 1
            eventType == MatchEventType.HALFTIME -> 45
            eventType == MatchEventType.SECOND_HALF -> 46
            eventType == MatchEventType.FULLTIME -> maxOf(90, prevMinute)
            minuteInfo != null -> minuteInfo.first.coerceIn(0, 125)
            prevMinute > 0 -> prevMinute
            else -> 1
        }
        val stoppage = minuteInfo?.second ?: if (eventType == MatchEventType.HALFTIME || eventType == MatchEventType.FULLTIME) 0 else (existingMatch?.stoppageMinute ?: 0)
        val matchId = "${homeCode}_${awayCode}".lowercase()

        val homeScored = existingMatch != null && !isPreMatch && parsedHomeScore > existingMatch.homeScore
        val awayScored = existingMatch != null && !isPreMatch && parsedAwayScore > existingMatch.awayScore
        val finalEvent = when {
            isPreMatch -> MatchEventType.UPCOMING
            eventType == MatchEventType.VAR_DISALLOWED -> MatchEventType.VAR_DISALLOWED
            eventType == MatchEventType.RED_CARD -> MatchEventType.RED_CARD
            eventType == MatchEventType.PENALTY_GOAL -> MatchEventType.PENALTY_GOAL
            eventType == MatchEventType.OWN_GOAL -> MatchEventType.OWN_GOAL
            eventType == MatchEventType.GOAL || homeScored || awayScored -> MatchEventType.GOAL
            else -> eventType
        }

        val isGoalEvent = finalEvent == MatchEventType.GOAL ||
            finalEvent == MatchEventType.PENALTY_GOAL ||
            finalEvent == MatchEventType.OWN_GOAL
        val isRedEvent = finalEvent == MatchEventType.RED_CARD

        val scoringSide = when {
            homeScored -> 1
            awayScored -> 2
            isGoalEvent -> inferSideFromText(body, homeTeamRaw, awayTeamRaw, homeCode, awayCode)
            else -> existingMatch?.lastScoringSide ?: 0
        }

        val now = System.currentTimeMillis()
        val celebrationUntil = if (isGoalEvent || isRedEvent) {
            now + (celebrationSeconds * 1000L)
        } else {
            existingMatch?.celebrationUntilMs ?: 0L
        }

        val points = (existingMatch?.timelinePoints ?: emptyList()).toMutableList()
        if (isGoalEvent) {
            val pointColor = when (scoringSide) {
                1 -> homeColors.first
                2 -> awayColors.first
                else -> 0xFFFFD700.toInt()
            }
            val alreadyExists = points.any {
                it.minute == minute && (it.type == MatchEventType.GOAL || it.type == MatchEventType.PENALTY_GOAL) &&
                    points.size >= (parsedHomeScore + parsedAwayScore)
            }
            if (!alreadyExists) {
                points.add(
                    TimelinePoint(
                        minute = minute.coerceAtLeast(1),
                        type = finalEvent,
                        colorInt = pointColor,
                        description = body.ifBlank { "⚽ $parsedHomeScore-$parsedAwayScore" }
                    )
                )
            }
        } else if (isRedEvent) {
            points.add(
                TimelinePoint(
                    minute = minute.coerceAtLeast(1),
                    type = MatchEventType.RED_CARD,
                    colorInt = 0xFFFF1744.toInt(),
                    description = body.ifBlank { "🟥 بطاقة حمراء" }
                )
            )
        }

        val clockLabel = when {
            isPreMatch -> {
                val mins = preMatchCountdown?.groupValues?.getOrNull(1)
                if (!mins.isNullOrBlank()) "بعد ${mins}د" else "قريباً"
            }
            finalEvent == MatchEventType.FULLTIME -> "FT"
            finalEvent == MatchEventType.HALFTIME -> "HT"
            else -> "${minute}'"
        }

        val matchState = LiveMatchState(
            id = matchId,
            espnEventId = existingMatch?.espnEventId.orEmpty(),
            leagueSlug = existingMatch?.leagueSlug.orEmpty(),
            sourcePackage = sourcePackage,
            homeTeam = homeNameAr,
            awayTeam = awayNameAr,
            homeCode = homeCode,
            awayCode = awayCode,
            homeLogoUrl = homeLogo,
            awayLogoUrl = awayLogo,
            homeScore = parsedHomeScore,
            awayScore = parsedAwayScore,
            minute = minute,
            stoppageMinute = stoppage,
            clockLabel = clockLabel,
            isUpcoming = isPreMatch,
            isLive = !isPreMatch && finalEvent != MatchEventType.FULLTIME,
            isHalfTime = finalEvent == MatchEventType.HALFTIME,
            isFullTime = finalEvent == MatchEventType.FULLTIME,
            isExtraTime = minute > 90 && finalEvent != MatchEventType.FULLTIME,
            lastEventType = finalEvent,
            lastEventBanner = body.ifBlank { title },
            leagueName = rawSubText.ifBlank { existingMatch?.leagueName ?: "365Scores" },
            homePrimaryColor = homeColors.first,
            homeSecondaryColor = homeColors.second,
            awayPrimaryColor = awayColors.first,
            awaySecondaryColor = awayColors.second,
            lastScoringSide = scoringSide,
            celebrationUntilMs = celebrationUntil,
            lastUpdatedMs = now,
            timelinePoints = points,
            contentIntent = contentIntent ?: existingMatch?.contentIntent,
            isDemo = false
        )

        return ParsedMatchResult(
            accepted = true,
            reason = if (isPreMatch) "مباراة قريبة ($clockLabel)" else "تم تحديث الماتش (${finalEvent.name})",
            match = matchState,
            isUrgentGoal = isGoalEvent,
            isUrgentRedCard = isRedEvent
        )
    }

    private fun detectEventType(lower: String): MatchEventType {
        return when {
            varCancelKeywords.any { lower.contains(it) } -> MatchEventType.VAR_DISALLOWED
            redCardKeywords.any { lower.contains(it) } -> MatchEventType.RED_CARD
            ownGoalKeywords.any { lower.contains(it) } -> MatchEventType.OWN_GOAL
            penaltyKeywords.any { lower.contains(it) } && goalKeywords.any { lower.contains(it) } -> MatchEventType.PENALTY_GOAL
            goalKeywords.any { lower.contains(it) } -> MatchEventType.GOAL
            fullTimeKeywords.any { containsTokenOrPhrase(lower, it) } -> MatchEventType.FULLTIME
            halfTimeKeywords.any { containsTokenOrPhrase(lower, it) } -> MatchEventType.HALFTIME
            secondHalfKeywords.any { lower.contains(it) } -> MatchEventType.SECOND_HALF
            kickoffKeywords.any { lower.contains(it) } -> MatchEventType.KICKOFF
            else -> MatchEventType.LIVE_UPDATE
        }
    }

    private fun containsTokenOrPhrase(text: String, keyword: String): Boolean {
        return if (keyword.length <= 2) {
            Regex("(^|\\s|\\(|\\[)${Regex.escape(keyword)}($|\\s|\\)|\\]|!)").containsMatchIn(text)
        } else {
            text.contains(keyword)
        }
    }

    private fun extractMinute(text: String): Pair<Int, Int>? {
        minuteRegex.find(text)?.let { m ->
            val base = m.groupValues[1].toIntOrNull() ?: return@let
            val extra = m.groupValues[2].toIntOrNull() ?: 0
            return base to extra
        }
        arabicMinuteRegex.find(text)?.let { m ->
            val base = m.groupValues[1].toIntOrNull() ?: return@let
            val extra = m.groupValues[2].toIntOrNull() ?: 0
            return base to extra
        }
        return null
    }

    private fun extractTeams(
        title: String,
        body: String,
        scoreMatch: MatchResult?,
        existing: LiveMatchState?
    ): Pair<String, String> {
        val candidateLine = if (scoreMatch != null && scoreRegex.containsMatchIn(title)) title else body
        val lineMatch = scoreRegex.find(candidateLine)
        if (lineMatch != null) {
            val left = cleanTeamName(candidateLine.substring(0, lineMatch.range.first))
            val right = cleanTeamName(candidateLine.substring(lineMatch.range.last + 1))
            if (left.isNotBlank() && right.isNotBlank()) {
                return left to right
            }
        }

        // Support "أرسنال - مانشستر سيتي", "Team A vs Team B", "Team A – Team B", "Team A ضد Team B"
        val sepRegex = Regex("\\s+(?:vs\\.?|v\\.?|ضد|×|\\-|–|—)\\s+", RegexOption.IGNORE_CASE)
        for (line in listOf(title, body)) {
            val parts = line.split(sepRegex)
            if (parts.size == 2) {
                val left = cleanTeamName(parts[0])
                val right = cleanTeamName(parts[1])
                if (left.isNotBlank() && right.isNotBlank()) {
                    return left to right
                }
            }
        }

        if (existing != null) {
            return existing.homeTeam to existing.awayTeam
        }

        return "" to ""
    }

    private fun cleanTeamName(raw: String): String {
        var cleaned = raw
            .replace(Regex("⚽|🟥|🟨|🔥|🏆|⏱|!|\\|"), " ")
            .replace(Regex("(?i)\\b(goal|goooal|gooal|ht|ft|live|kick-off|kick off|half time|full time|red card|var|penalty)\\b"), " ")
            .replace(Regex("(هدف|جووول|جول|بداية المباراة|نهاية المباراة|نهاية الشوط الأول|نهاية الشوط الثاني|بطاقة حمراء|ركلة جزاء)"), " ")
            .replace(minuteRegex, " ")
            .replace(arabicMinuteRegex, " ")
            .replace(Regex("\\([^)]*\\)"), " ")
            .replace(Regex("[:\\-–—•]+$"), " ")
            .replace(Regex("^[:\\-–—•]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (cleaned.length > 26) {
            cleaned = cleaned.split(",", ".", "|", "-").firstOrNull { it.trim().length >= 2 }?.trim() ?: cleaned.take(24)
        }
        return cleaned
    }

    private fun inferSideFromText(
        body: String,
        homeTeam: String,
        awayTeam: String,
        homeCode: String,
        awayCode: String
    ): Int {
        val lower = body.lowercase()
        return when {
            lower.contains(homeTeam.lowercase()) || lower.contains(homeCode.lowercase()) -> 1
            lower.contains(awayTeam.lowercase()) || lower.contains(awayCode.lowercase()) -> 2
            else -> 1
        }
    }
}
