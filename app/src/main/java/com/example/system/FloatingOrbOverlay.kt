package com.example.system

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import com.example.MainActivity
import kotlin.math.abs
import kotlin.math.sin

private const val TAG = "DynamicIslandOverlay"

/**
 * iPhone-Style Dynamic Island Notch Pill + SkyDive Holographic Pointer & Visual Box Highlighter:
 *  - Anchors smoothly around the top camera notch when Jarvis/Friday operates across external apps.
 *  - Shows live SkyDive autonomous agent steps (e.g., "SKYDIVE 2/8 • Tapping Search").
 *  - Renders glowing cyan-and-red Iron Man targeting crosshair + element highlight bounding frame
 *    whenever SkyDive clicks, types, or highlights UI nodes on screen.
 */
class FloatingOrbOverlay(
    private val context: Context,
    private val onTapListen: () -> Unit,
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private var islandView: DynamicIslandView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var activeState: OrbVisualState = OrbVisualState.STANDBY
    private var activePersona: String = "JARVIS"
    private var activeCaption: String = ""

    private var pointerView: TouchPointerView? = null
    private var highlightView: TargetHighlightView? = null
    private val removePointerRunnable = Runnable { hideTouchPointerInternal() }
    private val removeHighlightRunnable = Runnable { hideHighlightInternal() }

    enum class OrbVisualState { STANDBY, LISTENING, THINKING, SPEAKING, SKYDIVE }

    fun showIfPermitted() {
        if (!Settings.canDrawOverlays(context)) return
        mainHandler.post {
            if (islandView != null) return@post
            try {
                val density = context.resources.displayMetrics.density
                val expanded = activeState != OrbVisualState.STANDBY
                val widthPx = ((if (expanded) 322 else 168) * density).toInt()
                val heightPx = ((if (expanded) 64 else 34) * density).toInt()
                val params = WindowManager.LayoutParams(
                    widthPx,
                    heightPx,
                    overlayWindowType(),
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT,
                ).apply {
                    gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                    x = 0
                    y = (8 * density).toInt()
                }
                val view = DynamicIslandView(context).apply {
                    updateIsland(activeState, activePersona, activeCaption)
                    setOnIslandInteraction(
                        params = params,
                        wm = windowManager,
                        onTap = onTapListen,
                        onLongPress = {
                            val launch = Intent(context, MainActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            }
                            runCatching { context.startActivity(launch) }
                        },
                    )
                }
                windowManager?.addView(view, params)
                islandView = view
                layoutParams = params
            } catch (e: Exception) {
                Log.w(TAG, "Unable to attach Dynamic Island notch overlay", e)
            }
        }
    }

    fun updateStatus(state: OrbVisualState, personaName: String, caption: String) {
        val prevExpanded = activeState != OrbVisualState.STANDBY
        val nextExpanded = state != OrbVisualState.STANDBY || caption.isNotBlank()
        activeState = state
        activePersona = personaName.ifBlank { "JARVIS" }
        activeCaption = caption.take(46)
        mainHandler.post {
            val view = islandView ?: return@post
            val params = layoutParams
            if (params != null && prevExpanded != nextExpanded) {
                val density = context.resources.displayMetrics.density
                params.width = ((if (nextExpanded) 322 else 168) * density).toInt()
                params.height = ((if (nextExpanded) 64 else 34) * density).toInt()
                runCatching { windowManager?.updateViewLayout(view, params) }
            }
            view.updateIsland(activeState, activePersona, activeCaption)
        }
    }

    fun showTouchPointerRipple(xPx: Float, yPx: Float, label: String = "") {
        if (!Settings.canDrawOverlays(context)) return
        mainHandler.post {
            mainHandler.removeCallbacks(removePointerRunnable)
            hideTouchPointerInternal()
            try {
                val density = context.resources.displayMetrics.density
                val boxPx = (108 * density).toInt()
                val params = WindowManager.LayoutParams(
                    boxPx,
                    boxPx,
                    overlayWindowType(),
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT,
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                    x = (xPx - boxPx / 2f).toInt()
                    y = (yPx - boxPx / 2f).toInt()
                }
                val view = TouchPointerView(context, label)
                windowManager?.addView(view, params)
                pointerView = view
                mainHandler.postDelayed(removePointerRunnable, 1050L)
            } catch (e: Exception) {
                Log.w(TAG, "Unable to draw touch pointer ripple", e)
            }
        }
    }

    fun showTargetHighlight(leftPx: Int, topPx: Int, rightPx: Int, bottomPx: Int, label: String = "") {
        if (!Settings.canDrawOverlays(context)) return
        val w = (rightPx - leftPx).coerceAtLeast(36)
        val h = (bottomPx - topPx).coerceAtLeast(36)
        mainHandler.post {
            mainHandler.removeCallbacks(removeHighlightRunnable)
            hideHighlightInternal()
            try {
                val pad = 10
                val params = WindowManager.LayoutParams(
                    w + pad * 2,
                    h + pad * 2,
                    overlayWindowType(),
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT,
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                    x = (leftPx - pad).coerceAtLeast(0)
                    y = (topPx - pad).coerceAtLeast(0)
                }
                val view = TargetHighlightView(context, label)
                windowManager?.addView(view, params)
                highlightView = view
                mainHandler.postDelayed(removeHighlightRunnable, 1150L)
            } catch (e: Exception) {
                Log.w(TAG, "Unable to draw SkyDive highlight box", e)
            }
        }
    }

    private fun hideTouchPointerInternal() {
        pointerView?.let { v -> runCatching { windowManager?.removeView(v) } }
        pointerView = null
    }

    private fun hideHighlightInternal() {
        highlightView?.let { v -> runCatching { windowManager?.removeView(v) } }
        highlightView = null
    }

    fun hide() {
        mainHandler.post {
            mainHandler.removeCallbacks(removePointerRunnable)
            mainHandler.removeCallbacks(removeHighlightRunnable)
            hideTouchPointerInternal()
            hideHighlightInternal()
            islandView?.let { v ->
                v.stopAnimating()
                runCatching { windowManager?.removeView(v) }
            }
            islandView = null
            layoutParams = null
        }
    }

    private fun overlayWindowType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    @SuppressLint("ViewConstructor")
    private class TargetHighlightView(context: Context, private val label: String) : View(context) {
        private val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00E5FF")
            style = Paint.Style.STROKE
            strokeWidth = 5f
        }
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2400E5FF")
            style = Paint.Style.FILL
        }
        private val cornerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF1744")
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00FFA3")
            textSize = 22f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            val r = RectF(6f, 6f, w - 6f, h - 6f)
            canvas.drawRoundRect(r, 12f, 12f, fillPaint)
            canvas.drawRoundRect(r, 12f, 12f, boxPaint)
            val bracket = minOf(w, h) * 0.25f
            canvas.drawLine(6f, 6f, 6f + bracket, 6f, cornerPaint)
            canvas.drawLine(6f, 6f, 6f, 6f + bracket, cornerPaint)
            canvas.drawLine(w - 6f - bracket, h - 6f, w - 6f, h - 6f, cornerPaint)
            canvas.drawLine(w - 6f, h - 6f - bracket, w - 6f, h - 6f, cornerPaint)
            if (label.isNotBlank()) {
                canvas.drawText(label.take(18).uppercase(), 14f, 28f, labelPaint)
            }
        }
    }

    @SuppressLint("ViewConstructor")
    private class TouchPointerView(context: Context, private val label: String) : View(context) {
        private val cyanRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00E5FF")
            style = Paint.Style.STROKE
            strokeWidth = 5f
        }
        private val redRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF1744")
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        private val coreDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00E5FF")
            textSize = 24f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.MONOSPACE
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val r = minOf(width, height) * 0.36f
            canvas.drawCircle(cx, cy, r, cyanRing)
            canvas.drawCircle(cx, cy, r * 0.58f, redRing)
            canvas.drawLine(cx - r * 1.15f, cy, cx - r * 0.35f, cy, cyanRing)
            canvas.drawLine(cx + r * 0.35f, cy, cx + r * 1.15f, cy, cyanRing)
            canvas.drawLine(cx, cy - r * 1.15f, cx, cy - r * 0.35f, redRing)
            canvas.drawLine(cx, cy + r * 0.35f, cx, cy + r * 1.15f, redRing)
            canvas.drawCircle(cx, cy, 8f, coreDot)
            if (label.isNotBlank()) {
                canvas.drawText(label.take(14).uppercase(), cx, height - 6f, textPaint)
            }
        }
    }

    @SuppressLint("ViewConstructor")
    private class DynamicIslandView(context: Context) : View(context) {
        private var state: OrbVisualState = OrbVisualState.STANDBY
        private var persona: String = "JARVIS"
        private var caption: String = ""
        private var phase: Float = 0f
        private val animHandler = Handler(Looper.getMainLooper())
        private val pillRect = RectF()

        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F2000000")
            style = Paint.Style.FILL
        }
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00E5FF")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        private val redPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF1744")
            style = Paint.Style.STROKE
            strokeWidth = 3.2f
        }
        private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00E5FF")
            style = Paint.Style.FILL
        }
        private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = 28f
        }
        private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#81E6FF")
            typeface = Typeface.MONOSPACE
            textSize = 23f
        }
        private val eqPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00E5FF")
            style = Paint.Style.FILL
        }

        private val tickRunnable = object : Runnable {
            override fun run() {
                phase += 0.24f
                invalidate()
                animHandler.postDelayed(this, 33L)
            }
        }

        init {
            animHandler.post(tickRunnable)
        }

        fun stopAnimating() {
            animHandler.removeCallbacks(tickRunnable)
        }

        fun updateIsland(nextState: OrbVisualState, personaName: String, liveCaption: String) {
            state = nextState
            persona = personaName
            caption = liveCaption
            when (nextState) {
                OrbVisualState.STANDBY -> {
                    borderPaint.color = Color.parseColor("#29B6F6")
                    corePaint.color = Color.parseColor("#00E5FF")
                    eqPaint.color = Color.parseColor("#29B6F6")
                }
                OrbVisualState.LISTENING -> {
                    borderPaint.color = Color.parseColor("#00E5FF")
                    corePaint.color = Color.parseColor("#FF1744")
                    eqPaint.color = Color.parseColor("#00E5FF")
                }
                OrbVisualState.THINKING -> {
                    borderPaint.color = Color.parseColor("#FFC400")
                    corePaint.color = Color.parseColor("#FF1744")
                    eqPaint.color = Color.parseColor("#FFC400")
                }
                OrbVisualState.SPEAKING -> {
                    borderPaint.color = Color.parseColor("#00FFA3")
                    corePaint.color = Color.parseColor("#00E5FF")
                    eqPaint.color = Color.parseColor("#00FFA3")
                }
                OrbVisualState.SKYDIVE -> {
                    borderPaint.color = Color.parseColor("#FF1744")
                    corePaint.color = Color.parseColor("#00FFA3")
                    eqPaint.color = Color.parseColor("#FF1744")
                }
            }
            invalidate()
        }

        @SuppressLint("ClickableViewAccessibility")
        fun setOnIslandInteraction(
            params: WindowManager.LayoutParams,
            wm: WindowManager?,
            onTap: () -> Unit,
            onLongPress: () -> Unit,
        ) {
            var initialX = 0
            var initialY = 0
            var touchX = 0f
            var touchY = 0f
            var moved = false
            var downTime = 0L

            setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = params.x
                        initialY = params.y
                        touchX = event.rawX
                        touchY = event.rawY
                        moved = false
                        downTime = System.currentTimeMillis()
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (event.rawX - touchX).toInt()
                        val dy = (event.rawY - touchY).toInt()
                        if (abs(dx) > 12 || abs(dy) > 12) moved = true
                        if (moved) {
                            params.x = initialX + dx
                            params.y = (initialY + dy).coerceAtLeast(0)
                            runCatching { wm?.updateViewLayout(this, params) }
                        }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!moved) {
                            val held = System.currentTimeMillis() - downTime
                            if (held > 520L) {
                                onLongPress()
                            } else {
                                onTap()
                            }
                        }
                        true
                    }
                    else -> false
                }
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            val pad = 3f
            val corner = h / 2f
            pillRect.set(pad, pad, w - pad, h - pad)

            canvas.drawRoundRect(pillRect, corner, corner, bgPaint)
            canvas.drawRoundRect(pillRect, corner, corner, borderPaint)

            val reactorX = h * 0.52f
            val reactorY = h * 0.5f
            val orbR = h * 0.25f
            canvas.drawCircle(reactorX, reactorY, orbR + 4f, redPaint)
            canvas.drawCircle(reactorX, reactorY, orbR * (0.68f + 0.14f * sin(phase)), corePaint)

            val isExpanded = h > 110f
            val labelX = reactorX + orbR + 18f
            if (isExpanded) {
                val stateLabel = when (state) {
                    OrbVisualState.LISTENING -> "$persona • LISTENING"
                    OrbVisualState.THINKING -> "$persona • THINKING"
                    OrbVisualState.SPEAKING -> "$persona • SPEAKING"
                    OrbVisualState.SKYDIVE -> "$persona • SKYDIVE LIVE"
                    OrbVisualState.STANDBY -> "$persona • ACTIVE"
                }
                titlePaint.textSize = (h * 0.21f).coerceIn(22f, 30f)
                subPaint.textSize = (h * 0.17f).coerceIn(18f, 24f)
                canvas.drawText(stateLabel, labelX, h * 0.42f, titlePaint)
                val sub = caption.ifBlank { "Tap pill to speak/stop • Hold for HUD" }
                canvas.drawText(sub.take(32), labelX, h * 0.72f, subPaint)
            } else {
                titlePaint.textSize = (h * 0.34f).coerceIn(20f, 28f)
                canvas.drawText(persona.take(8), labelX, h * 0.62f, titlePaint)
            }

            val barCount = 5
            val barStartX = w - (barCount * 11f) - 24f
            for (i in 0 until barCount) {
                val energy = if (state == OrbVisualState.STANDBY) 0.25f else 0.85f
                val mod = 0.3f + 0.7f * abs(sin(phase * 1.4f + i * 0.9f))
                val barH = (h * 0.46f) * (0.22f + energy * mod)
                val bx = barStartX + i * 11f
                canvas.drawRoundRect(
                    bx,
                    reactorY - barH / 2f,
                    bx + 5.5f,
                    reactorY + barH / 2f,
                    3f,
                    3f,
                    eqPaint,
                )
            }
        }
    }
}
