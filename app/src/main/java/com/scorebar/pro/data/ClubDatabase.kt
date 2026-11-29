package com.scorebar.pro.data

import android.graphics.Bitmap
import android.graphics.Color
import com.scorebar.pro.model.ClubInfo
import kotlin.math.abs

object ClubDatabase {

    val clubs: List<ClubInfo> = listOf(
        // Spain - La Liga
        ClubInfo("FCB", "Barcelona", "برشلونة", 0xFFA50044.toInt(), 0xFF004D98.toInt(),
            listOf("barcelona", "barca", "barça", "fcb", "fc barcelona", "برشلونة", "برشلونه", "البارسا")),
        ClubInfo("RMA", "Real Madrid", "ريال مدريد", 0xFFFEBE10.toInt(), 0xFF00529F.toInt(),
            listOf("real madrid", "madrid", "rma", "ريال مدريد", "الريال")),
        ClubInfo("ATM", "Atletico Madrid", "أتلتيكو مدريد", 0xFFCB3524.toInt(), 0xFF272E61.toInt(),
            listOf("atletico", "atlético", "atletico madrid", "atm", "اتلتيكو", "أتلتيكو", "أتليتكو")),
        ClubInfo("SEV", "Sevilla", "إشبيلية", 0xFFD40026.toInt(), 0xFFFFFFFF.toInt(),
            listOf("sevilla", "إشبيلية", "اشبيلية", "اشبيليه")),
        ClubInfo("VAL", "Valencia", "فالنسيا", 0xFFFF6D00.toInt(), 0xFF1A1A1A.toInt(),
            listOf("valencia", "فالنسيا")),
        ClubInfo("VIL", "Villarreal", "فياريال", 0xFFFFE114.toInt(), 0xFF005187.toInt(),
            listOf("villarreal", "فياريال")),
        ClubInfo("BET", "Real Betis", "ريال بيتيس", 0xFF0BB363.toInt(), 0xFFFFFFFF.toInt(),
            listOf("betis", "real betis", "بيتيس", "ريال بيتيس")),
        ClubInfo("RSO", "Real Sociedad", "ريال سوسيداد", 0xFF0067B1.toInt(), 0xFFFFFFFF.toInt(),
            listOf("sociedad", "real sociedad", "سوسيداد")),
        ClubInfo("ATH", "Athletic Club", "أتلتيك بيلباو", 0xFFEE2523.toInt(), 0xFF111111.toInt(),
            listOf("athletic", "bilbao", "بيلباو", "بلباو")),
        ClubInfo("GIR", "Girona", "جيرونا", 0xFFCD2534.toInt(), 0xFFFFFFFF.toInt(),
            listOf("girona", "جيرونا")),
        ClubInfo("DEP", "Deportivo", "ديبورتيفو", 0xFF0055A4.toInt(), 0xFFFFFFFF.toInt(),
            listOf("deportivo", "dep", "alaves", "alavés", "ألافيس", "ديبورتيفو")),

        // Italy - Serie A
        ClubInfo("JUV", "Juventus", "يوفنتوس", 0xFFE6C200.toInt(), 0xFF1A1A1A.toInt(),
            listOf("juventus", "juve", "juv", "يوفنتوس", "يوفي", "اليوفي")),
        ClubInfo("INT", "Inter Milan", "إنتر ميلان", 0xFF010E80.toInt(), 0xFF111111.toInt(),
            listOf("inter", "inter milan", "internazionale", "إنتر", "انتر", "إنتر ميلان")),
        ClubInfo("ACM", "AC Milan", "ميلان", 0xFFFB090B.toInt(), 0xFF111111.toInt(),
            listOf("ac milan", "milan", "ميلان", "اي سي ميلان", "إيه سي ميلان")),
        ClubInfo("NAP", "Napoli", "نابولي", 0xFF008FD5.toInt(), 0xFF003C82.toInt(),
            listOf("napoli", "نابولي")),
        ClubInfo("ROM", "AS Roma", "روما", 0xFF8E1F2F.toInt(), 0xFFF0BC42.toInt(),
            listOf("roma", "as roma", "روما")),
        ClubInfo("LAZ", "Lazio", "لاتسيو", 0xFF87D8F7.toInt(), 0xFF153668.toInt(),
            listOf("lazio", "لاتسيو")),
        ClubInfo("ATA", "Atalanta", "أتالانتا", 0xFF1E71B8.toInt(), 0xFF111111.toInt(),
            listOf("atalanta", "أتالانتا", "اتالانتا")),

        // England - Premier League
        ClubInfo("ARS", "Arsenal", "أرسنال", 0xFFEF0107.toInt(), 0xFF063672.toInt(),
            listOf("arsenal", "ars", "أرسنال", "ارسنال", "آرسنال")),
        ClubInfo("LIV", "Liverpool", "ليفربول", 0xFFC8102E.toInt(), 0xFF00B2A9.toInt(),
            listOf("liverpool", "liv", "ليفربول")),
        ClubInfo("MCI", "Man City", "مانشستر سيتي", 0xFF6CABDD.toInt(), 0xFF1C2C5B.toInt(),
            listOf("man city", "manchester city", "mci", "مانشستر سيتي", "مان سيتي", "السيتي")),
        ClubInfo("MUN", "Man United", "مانشستر يونايتد", 0xFFDA291C.toInt(), 0xFFFBE122.toInt(),
            listOf("man utd", "man united", "manchester united", "mun", "مانشستر يونايتد", "يونايتد")),
        ClubInfo("CHE", "Chelsea", "تشيلسي", 0xFF034694.toInt(), 0xFFDBA111.toInt(),
            listOf("chelsea", "che", "تشيلسي")),
        ClubInfo("TOT", "Tottenham", "توتنهام", 0xFF132257.toInt(), 0xFFFFFFFF.toInt(),
            listOf("tottenham", "spurs", "tot", "توتنهام")),
        ClubInfo("NEW", "Newcastle", "نيوكاسل", 0xFF241F20.toInt(), 0xFF41B6E6.toInt(),
            listOf("newcastle", "نيوكاسل")),
        ClubInfo("AVL", "Aston Villa", "أستون فيلا", 0xFF670E36.toInt(), 0xFF95BFE5.toInt(),
            listOf("aston villa", "villa", "أستون فيلا", "استون فيلا")),

        // Germany - Bundesliga
        ClubInfo("BAY", "Bayern Munich", "بايرن ميونخ", 0xFFDC052D.toInt(), 0xFF0066B2.toInt(),
            listOf("bayern", "bayern munich", "bayern munchen", "بايرن", "بايرن ميونخ")),
        ClubInfo("BVB", "Dortmund", "بوروسيا دورتموند", 0xFFFDE100.toInt(), 0xFF111111.toInt(),
            listOf("dortmund", "borussia dortmund", "bvb", "دورتموند", "بوروسيا دورتموند")),
        ClubInfo("LEV", "Leverkusen", "باير ليفركوزن", 0xFFE32221.toInt(), 0xFF111111.toInt(),
            listOf("leverkusen", "bayer leverkusen", "ليفركوزن")),
        ClubInfo("RBL", "RB Leipzig", "لايبزيج", 0xFFDD0741.toInt(), 0xFF001F47.toInt(),
            listOf("leipzig", "rb leipzig", "لايبزيج", "لايبزيغ")),

        // France & Europe
        ClubInfo("PSG", "Paris SG", "باريس سان جيرمان", 0xFF004170.toInt(), 0xFFDA291C.toInt(),
            listOf("psg", "paris", "paris saint-germain", "paris sg", "باريس", "باريس سان جيرمان")),
        ClubInfo("MAR", "Marseille", "مارسيليا", 0xFF2FAEE0.toInt(), 0xFFFFFFFF.toInt(),
            listOf("marseille", "مارسيليا")),
        ClubInfo("BEN", "Benfica", "بنفيكا", 0xFFE01E26.toInt(), 0xFFFFFFFF.toInt(),
            listOf("benfica", "بنفيكا")),
        ClubInfo("POR", "FC Porto", "بورتو", 0xFF00428C.toInt(), 0xFFFFFFFF.toInt(),
            listOf("porto", "fc porto", "بورتو")),
        ClubInfo("AJA", "Ajax", "أياكس", 0xFFD2122E.toInt(), 0xFFFFFFFF.toInt(),
            listOf("ajax", "أياكس", "اياكس")),

        // Egypt & Arab Clubs
        ClubInfo("AHL", "Al Ahly", "الأهلي", 0xFFC8102E.toInt(), 0xFFD4AF37.toInt(),
            listOf("al ahly", "ahly", "الأهلي", "الاهلي", "الاهلى", "الأهلى")),
        ClubInfo("ZAM", "Zamalek", "الزمالك", 0xFFE30613.toInt(), 0xFFFFFFFF.toInt(),
            listOf("zamalek", "الزمالك", "زمالك")),
        ClubInfo("PYR", "Pyramids", "بيراميدز", 0xFF1E3A8A.toInt(), 0xFF38BDF8.toInt(),
            listOf("pyramids", "بيراميدز")),
        ClubInfo("HIL", "Al Hilal", "الهلال", 0xFF0047AB.toInt(), 0xFFFFFFFF.toInt(),
            listOf("al hilal", "hilal", "الهلال")),
        ClubInfo("NAS", "Al Nassr", "النصر", 0xFFFFD100.toInt(), 0xFF0033A0.toInt(),
            listOf("al nassr", "nassr", "النصر")),
        ClubInfo("ITT", "Al Ittihad", "الاتحاد", 0xFFFFCC00.toInt(), 0xFF111111.toInt(),
            listOf("al ittihad", "ittihad", "الاتحاد")),
        ClubInfo("MIA", "Inter Miami", "إنتر ميامي", 0xFFF7B5CD.toInt(), 0xFF231F20.toInt(),
            listOf("inter miami", "miami", "إنتر ميامي", "انتر ميامي")),

        // National Teams
        ClubInfo("EGY", "Egypt", "مصر", 0xFFCE1126.toInt(), 0xFF111111.toInt(),
            listOf("egypt", "مصر", "منتخب مصر")),
        ClubInfo("ARG", "Argentina", "الأرجنتين", 0xFF74ACDF.toInt(), 0xFFF6B40E.toInt(),
            listOf("argentina", "الأرجنتين", "الارجنتين")),
        ClubInfo("ESP", "Spain", "إسبانيا", 0xFFAA151B.toInt(), 0xFFF1BF00.toInt(),
            listOf("spain", "إسبانيا", "اسبانيا")),
        ClubInfo("BRA", "Brazil", "البرازيل", 0xFFFFDF00.toInt(), 0xFF009C3B.toInt(),
            listOf("brazil", "البرازيل")),
        ClubInfo("FRA", "France", "فرنسا", 0xFF002395.toInt(), 0xFFED2939.toInt(),
            listOf("france", "فرنسا")),
        ClubInfo("ENG", "England", "إنجلترا", 0xFFCF081F.toInt(), 0xFF00247D.toInt(),
            listOf("england", "إنجلترا", "انجلترا")),
        ClubInfo("PRT", "Portugal", "البرتغال", 0xFFDA291C.toInt(), 0xFF006600.toInt(),
            listOf("portugal", "البرتغال")),
        ClubInfo("GER", "Germany", "ألمانيا", 0xFFDD0000.toInt(), 0xFFFFCE00.toInt(),
            listOf("germany", "ألمانيا", "المانيا")),
        ClubInfo("ITA", "Italy", "إيطاليا", 0xFF0064AA.toInt(), 0xFF009246.toInt(),
            listOf("italy", "إيطاليا", "ايطاليا")),
        ClubInfo("MAR", "Morocco", "المغرب", 0xFFC1272D.toInt(), 0xFF006233.toInt(),
            listOf("morocco", "المغرب"))
    )

    fun findClub(rawName: String): ClubInfo? {
        val cleaned = normalize(rawName)
        if (cleaned.isEmpty()) return null
        return clubs.firstOrNull { club ->
            club.code.equals(cleaned, ignoreCase = true) ||
                club.aliases.any { alias ->
                    val normAlias = normalize(alias)
                    cleaned == normAlias || cleaned.contains(normAlias) || normAlias.contains(cleaned) && cleaned.length >= 3
                }
        }
    }

    fun findByCode(code: String): ClubInfo? {
        return clubs.firstOrNull { it.code.equals(code, ignoreCase = true) }
    }

    fun resolveCode(rawName: String): String {
        findClub(rawName)?.let { return it.code }
        val asciiLetters = rawName.filter { it in 'A'..'Z' || it in 'a'..'z' }
        if (asciiLetters.length >= 3) {
            return asciiLetters.take(3).uppercase()
        }
        val trimmed = rawName.trim()
        return if (trimmed.length <= 4) trimmed else trimmed.take(4)
    }

    fun resolveColors(rawName: String, fallbackIcon: Bitmap? = null): Pair<Int, Int> {
        findClub(rawName)?.let { return it.primaryColor to it.secondaryColor }
        fallbackIcon?.let { bmp ->
            val extracted = extractVibrantColor(bmp)
            if (extracted != null) {
                return extracted to shiftHue(extracted, 35f)
            }
        }
        val hash = abs(rawName.lowercase().hashCode())
        val hue = (hash % 360).toFloat()
        val primary = Color.HSVToColor(floatArrayOf(hue, 0.78f, 0.90f))
        val secondary = Color.HSVToColor(floatArrayOf((hue + 40f) % 360f, 0.65f, 0.75f))
        return primary to secondary
    }

    fun extractVibrantColor(bitmap: Bitmap): Int? {
        return try {
            val scaled = Bitmap.createScaledBitmap(bitmap, 24, 24, true)
            var bestColor: Int? = null
            var bestScore = 0f
            val hsv = FloatArray(3)
            for (x in 0 until scaled.width) {
                for (y in 0 until scaled.height) {
                    val pixel = scaled.getPixel(x, y)
                    val alpha = Color.alpha(pixel)
                    if (alpha < 180) continue
                    Color.colorToHSV(pixel, hsv)
                    val sat = hsv[1]
                    val value = hsv[2]
                    if (sat > 0.35f && value in 0.25f..0.95f) {
                        val score = sat * 2f + value
                        if (score > bestScore) {
                            bestScore = score
                            bestColor = Color.rgb(Color.red(pixel), Color.green(pixel), Color.blue(pixel))
                        }
                    }
                }
            }
            if (scaled != bitmap) scaled.recycle()
            bestColor
        } catch (_: Throwable) {
            null
        }
    }

    private fun shiftHue(color: Int, delta: Float): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(color, hsv)
        hsv[0] = (hsv[0] + delta) % 360f
        return Color.HSVToColor(hsv)
    }

    private fun normalize(text: String): String {
        return text.trim()
            .lowercase()
            .replace("أ", "ا")
            .replace("إ", "ا")
            .replace("آ", "ا")
            .replace("ة", "ه")
            .replace("ى", "ي")
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
