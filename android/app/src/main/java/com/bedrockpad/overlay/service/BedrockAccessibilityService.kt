package com.bedrockpad.overlay.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent

class BedrockAccessibilityService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile
    private var lastTapDispatchMs = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // No-op: used purely as an active gesture/back fallback dispatcher
    }

    override fun onInterrupt() {
        // No-op
    }

    override fun onUnbind(intent: Intent?): Boolean {
        if (instance === this) {
            instance = null
        }
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instance === this) {
            instance = null
        }
        mainHandler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    fun performGlobalBack() {
        mainHandler.post {
            runCatching { performGlobalAction(GLOBAL_ACTION_BACK) }
        }
    }

    private fun currentBounds(): Pair<Float, Float> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            val bounds = runCatching { wm?.currentWindowMetrics?.bounds }.getOrNull()
            if (bounds != null && bounds.width() > 1 && bounds.height() > 1) {
                return (bounds.width() - 1).toFloat() to (bounds.height() - 1).toFloat()
            }
        }
        val metrics = resources.displayMetrics
        return (metrics.widthPixels - 1).coerceAtLeast(1).toFloat() to
            (metrics.heightPixels - 1).coerceAtLeast(1).toFloat()
    }

    fun dispatchTapAt(x: Float, y: Float, durationMs: Long = 35L) {
        if (!x.isFinite() || !y.isFinite()) return
        val now = System.currentTimeMillis()
        if (now - lastTapDispatchMs < 30L) return
        lastTapDispatchMs = now

        val (maxW, maxH) = currentBounds()
        val safeX = x.coerceIn(1f, maxW)
        val safeY = y.coerceIn(1f, maxH)

        mainHandler.post {
            runCatching {
                val path = Path().apply { moveTo(safeX, safeY) }
                val stroke = GestureDescription.StrokeDescription(
                    path,
                    0L,
                    durationMs.coerceIn(15L, 200L)
                )
                val gesture = GestureDescription.Builder().addStroke(stroke).build()
                dispatchGesture(gesture, null, null)
            }
        }
    }

    companion object {
        @Volatile
        var instance: BedrockAccessibilityService? = null
            private set
    }
}
