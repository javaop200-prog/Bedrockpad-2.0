package com.bedrockpad.overlay.input

import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.MotionEvent
import com.bedrockpad.overlay.service.BedrockAccessibilityService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku
import java.io.OutputStreamWriter
import java.util.concurrent.atomic.AtomicBoolean

enum class ActiveBackend {
    SHIZUKU,
    ACCESSIBILITY,
    NONE
}

interface InputBackend {
    val backendType: ActiveBackend
    fun sendKey(keyCode: Int, isDown: Boolean, metaState: Int = 0)
    fun sendMouseButton(button: Int, isDown: Boolean, screenX: Float, screenY: Float)
    fun sendMouseMove(deltaX: Float, deltaY: Float, absX: Float, absY: Float)
}

/**
 * Privileged zero-root input dispatcher using Shizuku shell process & InputManager reflection
 * for low-latency key events and mouse motion injection.
 */
class ShizukuInputBackend : InputBackend {
    override val backendType: ActiveBackend = ActiveBackend.SHIZUKU

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inputManagerPermitted = AtomicBoolean(true)
    private var shellProcess: Process? = null
    private var shellWriter: OutputStreamWriter? = null

    @Synchronized
    private fun ensureShell(): OutputStreamWriter? {
        val granted = runCatching {
            Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        if (!granted) {
            shellProcess = null
            shellWriter = null
            return null
        }

        val currentProc = shellProcess
        if (currentProc != null && currentProc.isAlive && shellWriter != null) {
            return shellWriter
        }
        return runCatching {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            ).apply { isAccessible = true }
            val proc = method.invoke(null, arrayOf("sh"), null, null) as Process
            shellProcess = proc
            ioScope.launch {
                runCatching { proc.inputStream.bufferedReader().use { r -> r.forEachLine { } } }
            }
            ioScope.launch {
                runCatching { proc.errorStream.bufferedReader().use { r -> r.forEachLine { } } }
            }
            OutputStreamWriter(proc.outputStream).also { shellWriter = it }
        }.getOrNull()
    }

    override fun sendKey(keyCode: Int, isDown: Boolean, metaState: Int) {
        if (keyCode <= 0) return
        ioScope.launch {
            val injectedDirectly = if (inputManagerPermitted.get()) {
                runCatching {
                    injectViaAndroidInputManager(buildKeyEvent(keyCode, isDown, metaState))
                }.onFailure { err ->
                    if (err is SecurityException || err is IllegalStateException) {
                        inputManagerPermitted.set(false)
                    }
                }.getOrDefault(false)
            } else {
                false
            }

            if (!injectedDirectly && isDown) {
                val writer = ensureShell() ?: return@launch
                runCatching {
                    writer.write("input keyevent $keyCode\n")
                    writer.flush()
                }.onFailure {
                    runCatching { shellProcess?.destroy() }
                    shellProcess = null
                    shellWriter = null
                }
            }
        }
    }

    override fun sendMouseButton(button: Int, isDown: Boolean, screenX: Float, screenY: Float) {
        if (!screenX.isFinite() || !screenY.isFinite()) return
        ioScope.launch {
            val injectedDirectly = if (inputManagerPermitted.get()) {
                runCatching {
                    val action = if (isDown) MotionEvent.ACTION_DOWN else MotionEvent.ACTION_UP
                    val now = SystemClock.uptimeMillis()
                    val ev = MotionEvent.obtain(
                        now,
                        now,
                        action,
                        screenX,
                        screenY,
                        0
                    ).apply {
                        source = InputDevice.SOURCE_MOUSE
                    }
                    try {
                        injectViaAndroidInputManager(ev)
                    } finally {
                        ev.recycle()
                    }
                }.onFailure { err ->
                    if (err is SecurityException || err is IllegalStateException) {
                        inputManagerPermitted.set(false)
                    }
                }.getOrDefault(false)
            } else {
                false
            }

            if (!injectedDirectly && isDown) {
                val writer = ensureShell() ?: return@launch
                runCatching {
                    writer.write("input tap ${screenX.toInt().coerceAtLeast(1)} ${screenY.toInt().coerceAtLeast(1)}\n")
                    writer.flush()
                }.onFailure {
                    runCatching { shellProcess?.destroy() }
                    shellProcess = null
                    shellWriter = null
                }
            }
        }
    }

    override fun sendMouseMove(deltaX: Float, deltaY: Float, absX: Float, absY: Float) {
        if (!inputManagerPermitted.get()) return
        if (!absX.isFinite() || !absY.isFinite()) return
        ioScope.launch {
            runCatching {
                val now = SystemClock.uptimeMillis()
                val ev = MotionEvent.obtain(
                    now,
                    now,
                    MotionEvent.ACTION_HOVER_MOVE,
                    absX,
                    absY,
                    0
                ).apply {
                    source = InputDevice.SOURCE_MOUSE
                }
                try {
                    injectViaAndroidInputManager(ev)
                } finally {
                    ev.recycle()
                }
            }.onFailure { err ->
                if (err is SecurityException || err is IllegalStateException) {
                    inputManagerPermitted.set(false)
                }
            }
        }
    }

    private fun buildKeyEvent(keyCode: Int, isDown: Boolean, metaState: Int): KeyEvent {
        val now = SystemClock.uptimeMillis()
        val action = if (isDown) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP
        return KeyEvent(
            now,
            now,
            action,
            keyCode,
            0,
            metaState,
            KeyCharacterMap.VIRTUAL_KEYBOARD,
            0,
            KeyEvent.FLAG_FROM_SYSTEM,
            InputDevice.SOURCE_KEYBOARD
        )
    }

    @Suppress("PrivateApi")
    private fun injectViaAndroidInputManager(event: android.view.InputEvent): Boolean {
        val inputManagerClass = Class.forName("android.hardware.input.InputManager")
        val getInstance = inputManagerClass.getMethod("getInstance")
        val im = getInstance.invoke(null) ?: return false
        val injectMethod = inputManagerClass.getMethod(
            "injectInputEvent",
            android.view.InputEvent::class.java,
            Int::class.javaPrimitiveType
        )
        // INJECT_INPUT_EVENT_MODE_ASYNC = 0
        return (injectMethod.invoke(im, event, 0) as? Boolean) ?: false
    }
}

/**
 * Non-rooted fallback using AccessibilityService global navigation and explicit cursor taps.
 * Never injects blind center-screen taps on key presses so active Minecraft touch gestures are never interrupted.
 */
class AccessibilityInputBackend : InputBackend {
    override val backendType: ActiveBackend = ActiveBackend.ACCESSIBILITY

    override fun sendKey(keyCode: Int, isDown: Boolean, metaState: Int) {
        if (!isDown) return
        val service = BedrockAccessibilityService.instance ?: return
        if (keyCode == KeyEvent.KEYCODE_ESCAPE) {
            service.performGlobalBack()
        }
    }

    override fun sendMouseButton(button: Int, isDown: Boolean, screenX: Float, screenY: Float) {
        if (!isDown) return
        if (screenX <= 0f || screenY <= 0f) return
        BedrockAccessibilityService.instance?.dispatchTapAt(screenX, screenY)
    }

    override fun sendMouseMove(deltaX: Float, deltaY: Float, absX: Float, absY: Float) {
        // Virtual pointer coordinates are tracked inside OverlayForegroundService
    }
}

class InputInjector(private val context: Context) {
    private val shizukuBackend = ShizukuInputBackend()
    private val accessibilityBackend = AccessibilityInputBackend()

    fun resolveBackend(preferShizuku: Boolean): ActiveBackend {
        val shizukuReady = runCatching {
            Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

        val accessibilityReady = BedrockAccessibilityService.instance != null

        return when {
            preferShizuku && shizukuReady -> ActiveBackend.SHIZUKU
            accessibilityReady -> ActiveBackend.ACCESSIBILITY
            shizukuReady -> ActiveBackend.SHIZUKU
            else -> ActiveBackend.NONE
        }
    }

    private fun activeBackend(preferShizuku: Boolean): InputBackend? {
        return when (resolveBackend(preferShizuku)) {
            ActiveBackend.SHIZUKU -> shizukuBackend
            ActiveBackend.ACCESSIBILITY -> accessibilityBackend
            ActiveBackend.NONE -> null
        }
    }

    fun dispatchKey(keyCode: Int, isDown: Boolean, preferShizuku: Boolean, metaState: Int = 0) {
        activeBackend(preferShizuku)?.sendKey(keyCode, isDown, metaState)
    }

    fun dispatchMouseButton(
        button: Int,
        isDown: Boolean,
        screenX: Float,
        screenY: Float,
        preferShizuku: Boolean
    ) {
        activeBackend(preferShizuku)?.sendMouseButton(button, isDown, screenX, screenY)
    }

    fun dispatchMouseMove(
        deltaX: Float,
        deltaY: Float,
        absX: Float,
        absY: Float,
        preferShizuku: Boolean
    ) {
        activeBackend(preferShizuku)?.sendMouseMove(deltaX, deltaY, absX, absY)
    }

    companion object {
        fun isShizukuAvailable(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

        fun isShizukuGranted(): Boolean = runCatching {
            Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    }
}
