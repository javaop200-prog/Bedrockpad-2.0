package com.bedrockpad.overlay.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import java.util.concurrent.ConcurrentHashMap

class BedrockAccessibilityService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())

    private data class HeldStrokeState(
        var x: Float,
        var y: Float,
        var stroke: GestureDescription.StrokeDescription?,
        var readyToContinue: Boolean = false,
        var pendingRelease: Boolean = false
    )

    private val heldStrokes = ConcurrentHashMap<String, HeldStrokeState>()

    @Volatile
    private var lastTapDispatchMs = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // No-op: used as a touch gesture, global back, and API 33+ IME key dispatcher
    }

    override fun onInterrupt() {
        heldStrokes.clear()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        if (instance === this) {
            instance = null
        }
        heldStrokes.clear()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instance === this) {
            instance = null
        }
        heldStrokes.clear()
        mainHandler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    fun performGlobalBack() {
        mainHandler.post {
            runCatching { performGlobalAction(GLOBAL_ACTION_BACK) }
        }
    }

    fun dispatchImeKey(keyCode: Int, isDown: Boolean, metaState: Int = 0): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        val ic = runCatching { inputMethod?.currentInputConnection }.getOrNull() ?: return false
        val now = SystemClock.uptimeMillis()
        val action = if (isDown) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP
        val event = KeyEvent(
            now,
            now,
            action,
            keyCode,
            0,
            metaState,
            KeyCharacterMap.VIRTUAL_KEYBOARD,
            0,
            KeyEvent.FLAG_SOFT_KEYBOARD or KeyEvent.FLAG_KEEP_TOUCH_MODE
        )
        return runCatching {
            ic.sendKeyEvent(event)
            true
        }.getOrDefault(false)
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

    fun dispatchTouchDown(key: String, x: Float, y: Float) {
        if (!x.isFinite() || !y.isFinite()) return
        val (maxW, maxH) = currentBounds()
        val safeX = x.coerceIn(1f, maxW)
        val safeY = y.coerceIn(1f, maxH)

        mainHandler.post {
            runCatching {
                val path = Path().apply { moveTo(safeX, safeY) }
                val stroke = GestureDescription.StrokeDescription(path, 0L, 45L, true)
                val state = HeldStrokeState(x = safeX, y = safeY, stroke = stroke)
                heldStrokes[key] = state
                val gesture = GestureDescription.Builder().addStroke(stroke).build()
                dispatchGesture(
                    gesture,
                    object : GestureResultCallback() {
                        override fun onCompleted(gestureDescription: GestureDescription?) {
                            state.readyToContinue = true
                            if (state.pendingRelease) {
                                finishHeldStroke(key, state)
                            }
                        }

                        override fun onCancelled(gestureDescription: GestureDescription?) {
                            heldStrokes.remove(key)
                        }
                    },
                    mainHandler
                )
            }
        }
    }

    fun dispatchTouchUp(key: String) {
        mainHandler.post {
            val state = heldStrokes[key] ?: return@post
            if (!state.readyToContinue) {
                state.pendingRelease = true
                return@post
            }
            finishHeldStroke(key, state)
        }
    }

    private fun finishHeldStroke(key: String, state: HeldStrokeState) {
        heldStrokes.remove(key)
        val currentStroke = state.stroke ?: return
        runCatching {
            val endPath = Path().apply { moveTo(state.x, state.y) }
            val endStroke = currentStroke.continueStroke(endPath, 0L, 25L, false)
            val gesture = GestureDescription.Builder().addStroke(endStroke).build()
            dispatchGesture(gesture, null, null)
        }
    }

    fun dispatchTapAt(x: Float, y: Float, durationMs: Long = 35L) {
        if (!x.isFinite() || !y.isFinite()) return
        val now = System.currentTimeMillis()
        if (now - lastTapDispatchMs < 25L) return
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
