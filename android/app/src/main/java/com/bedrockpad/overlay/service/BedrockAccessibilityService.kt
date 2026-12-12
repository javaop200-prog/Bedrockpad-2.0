package com.bedrockpad.overlay.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.os.Handler
import android.os.Looper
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

    fun dispatchTapAt(x: Float, y: Float, durationMs: Long = 35L) {
        if (!x.isFinite() || !y.isFinite()) return
        val now = System.currentTimeMillis()
        if (now - lastTapDispatchMs < 30L) return
        lastTapDispatchMs = now

        val metrics = resources.displayMetrics
        val maxW = (metrics.widthPixels - 1).coerceAtLeast(1).toFloat()
        val maxH = (metrics.heightPixels - 1).coerceAtLeast(1).toFloat()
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
