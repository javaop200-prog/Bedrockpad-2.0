package com.bedrockpad.overlay.input

import android.content.Context
import android.content.pm.PackageManager
import android.view.KeyEvent
import com.bedrockpad.overlay.service.BedrockAccessibilityService
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku
import java.io.OutputStreamWriter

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
 * Privileged zero-root input dispatcher using Shizuku shell process
 * for low-latency key events and mouse motion injection.
 */
class ShizukuInputBackend : InputBackend {
    override val backendType: ActiveBackend = ActiveBackend.SHIZUKU

    private val scopeHandler = CoroutineExceptionHandler { _, _ -> }
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + scopeHandler)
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
            val proc = method.invoke(null, arrayOf("sh"), null, null) as? Process ?: return null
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

    @Synchronized
    private fun sendShellCommand(cmd: String) {
        runCatching {
            val writer = ensureShell() ?: return
            writer.write(cmd)
            writer.flush()
        }.onFailure {
            runCatching { shellWriter?.close() }
            runCatching { shellProcess?.destroy() }
            shellProcess = null
            shellWriter = null
        }
    }

    @Synchronized
    fun release() {
        runCatching { shellWriter?.close() }
        runCatching { shellProcess?.destroy() }
        shellProcess = null
        shellWriter = null
        ioScope.cancel()
    }

    override fun sendKey(keyCode: Int, isDown: Boolean, metaState: Int) {
        if (keyCode <= 0) return
        ioScope.launch {
            runCatching {
                if (isDown) {
                    sendShellCommand("input keyevent $keyCode\n")
                }
            }
        }
    }

    override fun sendMouseButton(button: Int, isDown: Boolean, screenX: Float, screenY: Float) {
        if (!screenX.isFinite() || !screenY.isFinite()) return
        ioScope.launch {
            runCatching {
                if (isDown) {
                    val ix = screenX.toInt().coerceAtLeast(1)
                    val iy = screenY.toInt().coerceAtLeast(1)
                    sendShellCommand("input tap $ix $iy\n")
                }
            }
        }
    }

    override fun sendMouseMove(deltaX: Float, deltaY: Float, absX: Float, absY: Float) {
        // Absolute position tracked by OverlayForegroundService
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

    fun release() {
        shizukuBackend.release()
    }

    companion object {
        fun isShizukuAvailable(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

        fun isShizukuGranted(): Boolean = runCatching {
            Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    }
}
