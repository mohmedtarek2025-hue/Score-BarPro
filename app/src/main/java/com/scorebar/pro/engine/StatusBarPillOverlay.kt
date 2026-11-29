package com.scorebar.pro.engine

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import com.scorebar.pro.MainActivity
import com.scorebar.pro.data.LogoCache
import com.scorebar.pro.data.MatchRepository
import com.scorebar.pro.model.AppSettings
import com.scorebar.pro.model.LiveMatchState
import com.scorebar.pro.model.MatchEventType

object StatusBarPillOverlay {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var pillView: WideScorePillView? = null
    private var pillParams: WindowManager.LayoutParams? = null
    private var expandedCardView: ExpandedMatchCardView? = null

    fun update(context: Context, match: LiveMatchState?, settings: AppSettings) {
        val appCtx = context.applicationContext
        mainHandler.post {
            if (match == null || !settings.statusBarPillEnabled || !settings.bridgeEnabled || !Settings.canDrawOverlays(appCtx)) {
                hideImmediate(appCtx)
                return@post
            }

            val wm = appCtx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return@post
            val density = appCtx.resources.displayMetrics.density

            val homeBmp = LogoCache.getOrCreateSync(match.homeLogoUrl, match.homeCode, match.homePrimaryColor, match.homeSecondaryColor)
            val awayBmp = LogoCache.getOrCreateSync(match.awayLogoUrl, match.awayCode, match.awayPrimaryColor, match.awaySecondaryColor)
            val (c1, c2, accent) = LiveUpdateCompat.resolveDynamicColors(match, settings)

            val scale = settings.pillScale.coerceIn(0.8f, 1.3f)
            val pillW = (96f * density * scale).toInt()
            val pillH = (24f * density * scale).toInt()
            val xPx = (settings.pillOffsetXDp * density).toInt()
            val yPx = (settings.pillOffsetYDp * density).toInt()

            if (pillView == null) {
                val view = WideScorePillView(appCtx).apply {
                    setOnClickListener {
                        toggleExpandedCard(appCtx, match, settings, homeBmp, awayBmp, c1, c2)
                    }
                }
                val params = WindowManager.LayoutParams(
                    pillW,
                    pillH,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.END
                    x = xPx
                    y = yPx
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
                try {
                    wm.addView(view, params)
                    pillView = view
                    pillParams = params
                } catch (_: Throwable) {
                    return@post
                }
            } else {
                pillParams?.let { p ->
                    if (p.width != pillW || p.height != pillH || p.x != xPx || p.y != yPx) {
                        p.width = pillW
                        p.height = pillH
                        p.x = xPx
                        p.y = yPx
                        try {
                            wm.updateViewLayout(pillView, p)
                        } catch (_: Throwable) {
                        }
                    }
                }
                pillView?.setOnClickListener {
                    toggleExpandedCard(appCtx, match, settings, homeBmp, awayBmp, c1, c2)
                }
            }

            pillView?.bind(match, settings, homeBmp, awayBmp, c1, c2, accent)
            expandedCardView?.bind(match, homeBmp, awayBmp, c1, c2)
        }
    }

    fun hide(context: Context) {
        val appCtx = context.applicationContext
        mainHandler.post { hideImmediate(appCtx) }
    }

    private fun hideImmediate(context: Context) {
        dismissExpandedCard(context)
        pillView?.let { v ->
            try {
                val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                wm?.removeViewImmediate(v)
            } catch (_: Throwable) {
            }
        }
        pillView = null
        pillParams = null
    }

    private fun toggleExpandedCard(
        context: Context,
        match: LiveMatchState,
        settings: AppSettings,
        homeBmp: Bitmap,
        awayBmp: Bitmap,
        c1: Int,
        c2: Int
    ) {
        if (expandedCardView != null) {
            dismissExpandedCard(context)
            return
        }
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        val density = context.resources.displayMetrics.density
        val screenW = context.resources.displayMetrics.widthPixels

        val card = ExpandedMatchCardView(
            context = context,
            onDismiss = { dismissExpandedCard(context) },
            onOpen365 = {
                dismissExpandedCard(context)
                openMatchApp(context, match)
            },
            onRefresh = {
                MatchRepository.refreshLiveFromInternet(silent = true)
            },
            onCloseMatch = {
                dismissExpandedCard(context)
                MatchRepository.dismissActiveMatch()
            }
        ).apply {
            bind(match, homeBmp, awayBmp, c1, c2)
        }

        val params = WindowManager.LayoutParams(
            (screenW - 28 * density).toInt(),
            (184 * density).toInt(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = (40 * density).toInt()
        }

        try {
            wm.addView(card, params)
            expandedCardView = card
        } catch (_: Throwable) {
        }
    }

    private fun dismissExpandedCard(context: Context) {
        expandedCardView?.let { v ->
            try {
                val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                wm?.removeViewImmediate(v)
            } catch (_: Throwable) {
            }
        }
        expandedCardView = null
    }

    private fun openMatchApp(context: Context, match: LiveMatchState) {
        try {
            if (match.contentIntent != null) {
                match.contentIntent.send()
                return
            }
        } catch (_: Throwable) {
        }
        val intent = context.packageManager.getLaunchIntentForPackage(match.sourcePackage)
            ?: Intent(context, MainActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: Throwable) {
        }
    }

    private class WideScorePillView(context: Context) : View(context) {

        private var match: LiveMatchState? = null
        private var settings: AppSettings? = null
        private var homeBmp: Bitmap? = null
        private var awayBmp: Bitmap? = null
        private var color1: Int = 0xFF1A73E8.toInt()
        private var color2: Int = 0xFF0D47A1.toInt()
        private var accentColor: Int = 0xFF1A73E8.toInt()

        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0x55FFFFFF
        }
        private val scorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
        private val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val rect = RectF()
        private val logoDst = RectF()

        fun bind(
            m: LiveMatchState,
            s: AppSettings,
            h: Bitmap,
            a: Bitmap,
            c1: Int,
            c2: Int,
            accent: Int
        ) {
            match = m
            settings = s
            homeBmp = h
            awayBmp = a
            color1 = c1
            color2 = c2
            accentColor = accent
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val m = match ?: return
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            val radius = h / 2f
            rect.set(1f, 1f, w - 1f, h - 1f)

            val gradStart = if (m.isCelebratingGoal) 0xFFFFB300.toInt() else color1
            val gradEnd = if (m.isCelebratingGoal) color1 else color2
            bgPaint.shader = LinearGradient(0f, 0f, w, 0f, gradStart, gradEnd, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(rect, radius, radius, bgPaint)

            borderPaint.strokeWidth = (h * 0.055f).coerceAtLeast(1.2f)
            borderPaint.color = if (m.isCelebratingGoal) 0xFFFFEA00.toInt() else 0x55FFFFFF
            canvas.drawRoundRect(rect, radius, radius, borderPaint)

            val pad = h * 0.14f
            val logoSize = h - pad * 2f

            // Home real logo on left
            homeBmp?.let { bmp ->
                logoDst.set(pad + 2f, pad, pad + 2f + logoSize, pad + logoSize)
                canvas.drawBitmap(bmp, null, logoDst, logoPaint)
            }

            // Away real logo on right
            awayBmp?.let { bmp ->
                logoDst.set(w - pad - 2f - logoSize, pad, w - pad - 2f, pad + logoSize)
                canvas.drawBitmap(bmp, null, logoDst, logoPaint)
            }

            // Center score text (strictly LTR format so "2-1" never flips!)
            val centerText = when {
                m.isCelebratingGoal -> "⚽ ${m.homeScore}-${m.awayScore}"
                m.isRedCardFlash -> "🟥 ${m.homeScore}-${m.awayScore}"
                m.isUpcoming -> m.clockLabel.take(5)
                else -> "${m.homeScore}-${m.awayScore}"
            }
            scorePaint.textSize = h * 0.56f
            val textY = (h / 2f) - (scorePaint.descent() + scorePaint.ascent()) / 2f
            canvas.drawText(centerText, w / 2f, textY, scorePaint)
        }
    }

    private class ExpandedMatchCardView(
        context: Context,
        private val onDismiss: () -> Unit,
        private val onOpen365: () -> Unit,
        private val onRefresh: () -> Unit,
        private val onCloseMatch: () -> Unit
    ) : View(context) {

        private var match: LiveMatchState? = null
        private var homeBmp: Bitmap? = null
        private var awayBmp: Bitmap? = null
        private var c1: Int = 0xFFA50044.toInt()
        private var c2: Int = 0xFF004D98.toInt()

        private val d = context.resources.displayMetrics.density
        private val cardRect = RectF()
        private val btnOpenRect = RectF()
        private val btnRefreshRect = RectF()
        private val btnCloseRect = RectF()

        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xF5121520.toInt() }
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.6f * d
        }
        private val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
        private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFB0B8CC.toInt()
            textAlign = Paint.Align.CENTER
        }
        private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF262B3D.toInt() }
        private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val btnBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1E2335.toInt() }
        private val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        fun bind(m: LiveMatchState, h: Bitmap, a: Bitmap, col1: Int, col2: Int) {
            match = m
            homeBmp = h
            awayBmp = a
            c1 = col1
            c2 = col2
            invalidate()
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.action == MotionEvent.ACTION_OUTSIDE) {
                onDismiss()
                return true
            }
            if (event.action == MotionEvent.ACTION_UP) {
                val x = event.x
                val y = event.y
                when {
                    btnOpenRect.contains(x, y) -> onOpen365()
                    btnRefreshRect.contains(x, y) -> onRefresh()
                    btnCloseRect.contains(x, y) -> onCloseMatch()
                    else -> onDismiss()
                }
                return true
            }
            return true
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val m = match ?: return
            val w = width.toFloat()
            val h = height.toFloat()

            cardRect.set(2 * d, 2 * d, w - 2 * d, h - 2 * d)
            canvas.drawRoundRect(cardRect, 24 * d, 24 * d, bgPaint)

            strokePaint.shader = LinearGradient(0f, 0f, w, 0f, c1, c2, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(cardRect, 24 * d, 24 * d, strokePaint)

            // League header
            subPaint.textSize = 11.5f * d
            canvas.drawText(m.leagueName.ifBlank { "ScoreBar Pro" }, w / 2f, 22 * d, subPaint)

            // Logos + Team Names + Big Score
            val logoSize = 44 * d
            val logoY = 34 * d
            homeBmp?.let {
                canvas.drawBitmap(it, null, RectF(26 * d, logoY, 26 * d + logoSize, logoY + logoSize), logoPaint)
            }
            awayBmp?.let {
                canvas.drawBitmap(it, null, RectF(w - 26 * d - logoSize, logoY, w - 26 * d, logoY + logoSize), logoPaint)
            }

            whiteBold.textSize = 12f * d
            canvas.drawText(m.homeTeam.take(12), 26 * d + logoSize / 2f, logoY + logoSize + 15 * d, whiteBold)
            canvas.drawText(m.awayTeam.take(12), w - 26 * d - logoSize / 2f, logoY + logoSize + 15 * d, whiteBold)

            // Big Score in middle
            whiteBold.textSize = 27f * d
            val scoreStr = if (m.isUpcoming) m.clockLabel else "${m.homeScore}  -  ${m.awayScore}"
            canvas.drawText(scoreStr, w / 2f, logoY + 28 * d, whiteBold)

            // Live minute pill text
            barPaint.color = if (m.isLive) 0xFF00E676.toInt() else 0xFFB0B8CC.toInt()
            barPaint.textAlign = Paint.Align.CENTER
            barPaint.textSize = 12f * d
            barPaint.isFakeBoldText = true
            val statusStr = if (m.isUpcoming) "لم تبدأ بعد" else m.minuteDisplay
            canvas.drawText(statusStr, w / 2f, logoY + 46 * d, barPaint)

            // Progress track with goal points
            val barLeft = 22 * d
            val barRight = w - 22 * d
            val barTop = 112 * d
            val barH = 6 * d
            val barW = barRight - barLeft
            canvas.drawRoundRect(RectF(barLeft, barTop, barRight, barTop + barH), barH, barH, trackPaint)

            val frac = (m.minute.toFloat() / m.maxProgressMinute.toFloat()).coerceIn(0f, 1f)
            if (frac > 0f) {
                barPaint.shader = LinearGradient(barLeft, barTop, barLeft + barW * frac, barTop, c1, c2, Shader.TileMode.CLAMP)
                canvas.drawRoundRect(RectF(barLeft, barTop, barLeft + barW * frac, barTop + barH), barH, barH, barPaint)
                barPaint.shader = null
            }

            for (pt in m.timelinePoints) {
                val px = barLeft + barW * (pt.minute.toFloat() / m.maxProgressMinute.toFloat()).coerceIn(0.03f, 0.97f)
                barPaint.color = Color.WHITE
                canvas.drawCircle(px, barTop + barH / 2f, 4.5f * d, barPaint)
                barPaint.color = if (pt.type == MatchEventType.RED_CARD) 0xFFFF1744.toInt() else pt.colorInt
                canvas.drawCircle(px, barTop + barH / 2f, 3f * d, barPaint)
            }

            // Bottom quick action buttons
            val btnTop = 134 * d
            val btnBot = 166 * d
            val gap = 8 * d
            val btnW = (w - 44 * d - 2 * gap) / 3f

            btnOpenRect.set(22 * d, btnTop, 22 * d + btnW, btnBot)
            btnRefreshRect.set(btnOpenRect.right + gap, btnTop, btnOpenRect.right + gap + btnW, btnBot)
            btnCloseRect.set(btnRefreshRect.right + gap, btnTop, w - 22 * d, btnBot)

            drawBtn(canvas, btnOpenRect, "فتح 365")
            drawBtn(canvas, btnRefreshRect, "تحديث")
            drawBtn(canvas, btnCloseRect, "إغلاق")
        }

        private fun drawBtn(canvas: Canvas, r: RectF, label: String) {
            canvas.drawRoundRect(r, 14 * d, 14 * d, btnBgPaint)
            whiteBold.textSize = 11.5f * d
            val ty = r.centerY() - (whiteBold.descent() + whiteBold.ascent()) / 2f
            canvas.drawText(label, r.centerX(), ty, whiteBold)
        }
    }
}
