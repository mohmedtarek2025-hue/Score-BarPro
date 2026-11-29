package com.scorebar.pro.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

object LogoCache {

    private val memoryCache = LruCache<String, Bitmap>(120)
    private var cacheDir: File? = null

    fun init(context: Context) {
        val dir = File(context.cacheDir, "club_logos")
        if (!dir.exists()) dir.mkdirs()
        cacheDir = dir
    }

    fun getMemoryCached(url: String): Bitmap? {
        if (url.isBlank()) return null
        return memoryCache.get(url)
    }

    suspend fun loadLogo(url: String, code: String, primaryColor: Int, secondaryColor: Int): Bitmap {
        if (url.isNotBlank()) {
            memoryCache.get(url)?.let { return it }
            val loaded = withContext(Dispatchers.IO) {
                loadFromDisk(url) ?: downloadAndStore(url)
            }
            if (loaded != null) {
                memoryCache.put(url, loaded)
                return loaded
            }
        }
        val fallbackKey = "fallback_${code}_${primaryColor}"
        memoryCache.get(fallbackKey)?.let { return it }
        val badge = createShieldFallback(code, primaryColor, secondaryColor)
        memoryCache.put(fallbackKey, badge)
        return badge
    }

    fun getOrCreateSync(url: String, code: String, primaryColor: Int, secondaryColor: Int): Bitmap {
        if (url.isNotBlank()) {
            memoryCache.get(url)?.let { return it }
            loadFromDisk(url)?.let {
                memoryCache.put(url, it)
                return it
            }
        }
        val fallbackKey = "fallback_${code}_${primaryColor}"
        memoryCache.get(fallbackKey)?.let { return it }
        val badge = createShieldFallback(code, primaryColor, secondaryColor)
        memoryCache.put(fallbackKey, badge)
        return badge
    }

    private fun loadFromDisk(url: String): Bitmap? {
        val dir = cacheDir ?: return null
        val file = File(dir, hashKey(url) + ".png")
        if (!file.exists() || file.length() == 0L) return null
        return try {
            BitmapFactory.decodeFile(file.absolutePath)
        } catch (_: Throwable) {
            null
        }
    }

    private fun downloadAndStore(urlStr: String): Bitmap? {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL(urlStr)
            conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 7000
                readTimeout = 7000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "ScoreBarPro/2.0")
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
            val bytes = conn.inputStream.use { it.readBytes() }
            if (bytes.isEmpty()) return null
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val scaled = if (decoded.width > 160 || decoded.height > 160) {
                val ratio = 160f / maxOf(decoded.width, decoded.height)
                val w = (decoded.width * ratio).toInt().coerceAtLeast(32)
                val h = (decoded.height * ratio).toInt().coerceAtLeast(32)
                Bitmap.createScaledBitmap(decoded, w, h, true).also {
                    if (it != decoded) decoded.recycle()
                }
            } else {
                decoded
            }
            cacheDir?.let { dir ->
                val outFile = File(dir, hashKey(urlStr) + ".png")
                FileOutputStream(outFile).use { fos ->
                    scaled.compress(Bitmap.CompressFormat.PNG, 95, fos)
                }
            }
            scaled
        } catch (_: Throwable) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    fun createShieldFallback(code: String, primaryColor: Int, secondaryColor: Int): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val shield = Path().apply {
            moveTo(size * 0.5f, size * 0.08f)
            lineTo(size * 0.88f, size * 0.22f)
            lineTo(size * 0.82f, size * 0.64f)
            quadTo(size * 0.68f, size * 0.86f, size * 0.5f, size * 0.94f)
            quadTo(size * 0.32f, size * 0.86f, size * 0.18f, size * 0.64f)
            lineTo(size * 0.12f, size * 0.22f)
            close()
        }

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, size.toFloat(), size.toFloat(),
                primaryColor, secondaryColor, Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(shield, fillPaint)

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5f
            color = Color.WHITE
            alpha = 210
        }
        canvas.drawPath(shield, strokePaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = if (code.length <= 3) 34f else 26f
            isFakeBoldText = true
            setShadowLayer(4f, 0f, 2f, Color.BLACK)
        }
        val label = code.take(3).uppercase()
        val y = size * 0.54f - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(label, size * 0.5f, y, textPaint)
        return bmp
    }

    fun createDualMatchBadgeBitmap(
        homeLogo: Bitmap,
        awayLogo: Bitmap,
        homeColor: Int,
        awayColor: Int
    ): Bitmap {
        val w = 192
        val h = 192
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(homeColor, 0xFF10131F.toInt(), awayColor),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(0f, 0f, w.toFloat(), h.toFloat(), 44f, 44f, bgPaint)

        val iconSize = 84
        val homeScaled = Bitmap.createScaledBitmap(homeLogo, iconSize, iconSize, true)
        val awayScaled = Bitmap.createScaledBitmap(awayLogo, iconSize, iconSize, true)

        canvas.drawBitmap(homeScaled, 10f, (h - iconSize) / 2f, null)
        canvas.drawBitmap(awayScaled, w - iconSize - 10f, (h - iconSize) / 2f, null)

        val vsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = 22f
            isFakeBoldText = true
        }
        canvas.drawText("VS", w / 2f, h / 2f + 8f, vsPaint)

        if (homeScaled != homeLogo) homeScaled.recycle()
        if (awayScaled != awayLogo) awayScaled.recycle()
        return bmp
    }

    private fun hashKey(input: String): String {
        val md = MessageDigest.getInstance("MD5")
        return md.digest(input.toByteArray()).joinToString("") { "%02x".format(it) }
    }
}
