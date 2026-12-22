package com.example.system

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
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

private const val TAG = "FloatingOrbOverlay"

/**
 * Minimal QLED floating red/cyan status orb shown ONLY over other apps when
 * SYSTEM_ALERT_WINDOW is explicitly approved by the user.
 * Tap once to force-listen; double-tap or swipe up to open the full Red Helmet HUD.
 */
class FloatingOrbOverlay(
    private val context: Context,
    private val onTapListen: () -> Unit,
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private var orbView: OrbCanvasView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var activeState: OrbVisualState = OrbVisualState.STANDBY

    enum class OrbVisualState { STANDBY, LISTENING, THINKING, SPEAKING }

    fun showIfPermitted() {
        if (!Settings.canDrawOverlays(context)) return
        mainHandler.post {
            if (orbView != null) return@post
            try {
                val density = context.resources.displayMetrics.density
                val sizePx = (48 * density).toInt()
                val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    @Suppress("DEPRECATION")
                    WindowManager.LayoutParams.TYPE_PHONE
                }
                val params = WindowManager.LayoutParams(
                    sizePx,
                    sizePx,
                    type,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT,
                ).apply {
                    gravity = Gravity.TOP or Gravity.END
                    x = (14 * density).toInt()
                    y = (160 * density).toInt()
                }
                val view = OrbCanvasView(context).apply {
                    setOnOrbInteraction(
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
                orbView = view
                layoutParams = params
            } catch (e: Exception) {
                Log.w(TAG, "Unable to attach floating orb overlay", e)
            }
        }
    }

    fun updateState(state: OrbVisualState) {
        activeState = state
        mainHandler.post {
            orbView?.updateVisual(state)
        }
    }

    fun hide() {
        mainHandler.post {
            orbView?.let { v ->
                runCatching { windowManager?.removeView(v) }
            }
            orbView = null
        }
    }

    @SuppressLint("ViewConstructor")
    private class OrbCanvasView(context: Context) : View(context) {
        private var state: OrbVisualState = OrbVisualState.STANDBY
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = Paint.Style.FILL
        }
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF1744")
            style = Paint.Style.STROKE
            strokeWidth = 5f
        }
        private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00F6FF")
            style = Paint.Style.FILL
        }

        fun updateVisual(next: OrbVisualState) {
            state = next
            when (next) {
                OrbVisualState.STANDBY -> {
                    ringPaint.color = Color.parseColor("#FF1744")
                    corePaint.color = Color.parseColor("#00F6FF")
                }
                OrbVisualState.LISTENING -> {
                    ringPaint.color = Color.parseColor("#00F6FF")
                    corePaint.color = Color.WHITE
                }
                OrbVisualState.THINKING -> {
                    ringPaint.color = Color.parseColor("#FFC400")
                    corePaint.color = Color.parseColor("#FF1744")
                }
                OrbVisualState.SPEAKING -> {
                    ringPaint.color = Color.parseColor("#00FFA3")
                    corePaint.color = Color.parseColor("#00F6FF")
                }
            }
            invalidate()
        }

        @SuppressLint("ClickableViewAccessibility")
        fun setOnOrbInteraction(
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
                        val dx = (touchX - event.rawX).toInt()
                        val dy = (event.rawY - touchY).toInt()
                        if (abs(dx) > 10 || abs(dy) > 10) moved = true
                        if (moved) {
                            params.x = initialX + dx
                            params.y = initialY + dy
                            runCatching { wm?.updateViewLayout(this, params) }
                        }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!moved) {
                            val held = System.currentTimeMillis() - downTime
                            if (held > 550L) {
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
            val cx = width / 2f
            val cy = height / 2f
            val r = minOf(width, height) / 2f - 4f
            canvas.drawCircle(cx, cy, r, bgPaint)
            canvas.drawCircle(cx, cy, r - 2f, ringPaint)
            canvas.drawCircle(cx, cy, r * 0.34f, corePaint)
        }
    }
}
