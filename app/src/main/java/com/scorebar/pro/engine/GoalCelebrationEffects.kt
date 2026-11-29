package com.scorebar.pro.engine

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.VibratorManager
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import com.scorebar.pro.model.AppSettings
import com.scorebar.pro.model.VibrationStyle

object GoalCelebrationEffects {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeOverlayView: View? = null
    private var activeAnimator: ValueAnimator? = null
    private var removeRunnable: Runnable? = null

    fun triggerGoalFeedback(
        context: Context,
        settings: AppSettings,
        primaryColor: Int,
        secondaryColor: Int,
        bannerText: String,
        isRedCard: Boolean = false
    ) {
        triggerHaptics(context, settings.vibrationStyle, isRedCard)
        if (settings.edgeGlowEnabled && Settings.canDrawOverlays(context)) {
            showEdgeGlowOverlay(
                context = context.applicationContext,
                primaryColor = if (isRedCard) 0xFFFF1744.toInt() else primaryColor,
                secondaryColor = if (isRedCard) 0xFF880E4F.toInt() else secondaryColor,
                bannerText = bannerText,
                thicknessDp = settings.edgeGlowThicknessDp
            )
        }
    }

    private fun triggerHaptics(context: Context, style: VibrationStyle, isRedCard: Boolean) {
        if (style == VibrationStyle.OFF) return
        try {
            val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager ?: return
            val vibrator = vibratorManager.defaultVibrator
            if (!vibrator.hasVibrator()) return

            val effect = if (isRedCard) {
                VibrationEffect.createWaveform(longArrayOf(0, 180, 90, 260), intArrayOf(0, 220, 0, 255), -1)
            } else {
                when (style) {
                    VibrationStyle.OFF -> return
                    VibrationStyle.SUBTLE -> VibrationEffect.createOneShot(90, 140)
                    VibrationStyle.GOAL_PULSE -> VibrationEffect.createWaveform(
                        longArrayOf(0, 100, 70, 140, 70, 220),
                        intArrayOf(0, 180, 0, 220, 0, 255),
                        -1
                    )
                    VibrationStyle.STADIUM_HYPE -> VibrationEffect.createWaveform(
                        longArrayOf(0, 80, 50, 80, 50, 150, 90, 260, 80, 180),
                        intArrayOf(0, 180, 0, 200, 0, 240, 0, 255, 0, 210),
                        -1
                    )
                }
            }
            vibrator.vibrate(effect)
        } catch (_: Throwable) {
            // Safe fallback
        }
    }

    private fun showEdgeGlowOverlay(
        context: Context,
        primaryColor: Int,
        secondaryColor: Int,
        bannerText: String,
        thicknessDp: Int
    ) {
        mainHandler.post {
            clearOverlayImmediate(context)
            try {
                val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return@post
                val density = context.resources.displayMetrics.density
                val glowView = EdgeGlowView(
                    context = context,
                    primaryColor = primaryColor,
                    secondaryColor = secondaryColor,
                    bannerText = bannerText,
                    strokePx = thicknessDp * density,
                    density = density
                )

                val params = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                }

                wm.addView(glowView, params)
                activeOverlayView = glowView

                val animator = ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = 3600L
                    interpolator = AccelerateDecelerateInterpolator()
                    addUpdateListener { anim ->
                        glowView.progress = anim.animatedValue as Float
                        glowView.invalidate()
                    }
                    start()
                }
                activeAnimator = animator

                val cleanup = Runnable { clearOverlayImmediate(context) }
                removeRunnable = cleanup
                mainHandler.postDelayed(cleanup, 3700L)
            } catch (_: Throwable) {
                clearOverlayImmediate(context)
            }
        }
    }

    private fun clearOverlayImmediate(context: Context) {
        removeRunnable?.let { mainHandler.removeCallbacks(it) }
        removeRunnable = null
        activeAnimator?.cancel()
        activeAnimator = null
        activeOverlayView?.let { view ->
            try {
                val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                wm?.removeViewImmediate(view)
            } catch (_: Throwable) {
            }
        }
        activeOverlayView = null
    }

    private class EdgeGlowView(
        context: Context,
        private val primaryColor: Int,
        private val secondaryColor: Int,
        private val bannerText: String,
        private val strokePx: Float,
        private val density: Float
    ) : View(context) {

        var progress: Float = 0f

        private val outerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }
        private val pillBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = 0xEE0A0A10.toInt()
        }
        private val pillStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f * density
        }
        private val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = 15f * density
            isFakeBoldText = true
        }
        private val rect = RectF()
        private val pillRect = RectF()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            // Smooth fade-in (0..0.15), pulse (0.15..0.80), fade-out (0.80..1.0)
            val alphaEnvelope = when {
                progress < 0.15f -> progress / 0.15f
                progress > 0.80f -> ((1f - progress) / 0.20f).coerceAtLeast(0f)
                else -> 0.78f + 0.22f * kotlin.math.sin((progress * 18f).toDouble()).toFloat()
            }.coerceIn(0f, 1f)

            val shift = progress * h * 0.75f
            val gradient = LinearGradient(
                0f, -shift, w, h - shift,
                intArrayOf(primaryColor, secondaryColor, 0xFFFFD700.toInt(), primaryColor),
                floatArrayOf(0f, 0.35f, 0.65f, 1f),
                Shader.TileMode.MIRROR
            )
            outerPaint.shader = gradient
            pillStrokePaint.shader = gradient

            val corner = 34f * density

            // Layered soft glow strokes (hardware-accelerated without BlurMaskFilter artifacts)
            for (layer in 3 downTo 1) {
                val widthMul = layer * 1.15f
                val layerAlpha = (alphaEnvelope * (255f / (layer * 1.45f))).toInt().coerceIn(0, 255)
                outerPaint.strokeWidth = strokePx * widthMul
                outerPaint.alpha = layerAlpha
                val inset = outerPaint.strokeWidth / 2f
                rect.set(inset, inset, w - inset, h - inset)
                canvas.drawRoundRect(rect, corner, corner, outerPaint)
            }

            // Floating sleek goal pill near top cutout
            if (bannerText.isNotBlank()) {
                val pillAlpha = (alphaEnvelope * 255f).toInt().coerceIn(0, 255)
                val pillWidth = (pillTextPaint.measureText(bannerText) + 46f * density).coerceIn(160f * density, w * 0.82f)
                val pillHeight = 42f * density
                val topY = 56f * density
                val leftX = (w - pillWidth) / 2f
                pillRect.set(leftX, topY, leftX + pillWidth, topY + pillHeight)

                pillBgPaint.alpha = (pillAlpha * 0.92f).toInt()
                pillStrokePaint.alpha = pillAlpha
                pillTextPaint.alpha = pillAlpha

                canvas.drawRoundRect(pillRect, pillHeight / 2f, pillHeight / 2f, pillBgPaint)
                canvas.drawRoundRect(pillRect, pillHeight / 2f, pillHeight / 2f, pillStrokePaint)
                val textY = pillRect.centerY() - (pillTextPaint.descent() + pillTextPaint.ascent()) / 2f
                canvas.drawText(bannerText, pillRect.centerX(), textY, pillTextPaint)
            }
        }
    }
}
