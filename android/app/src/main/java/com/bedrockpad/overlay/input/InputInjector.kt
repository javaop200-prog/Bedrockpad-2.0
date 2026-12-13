package com.bedrockpad.overlay.input

import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.InputEvent
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.MotionEvent
import android.widget.Toast
import com.bedrockpad.overlay.service.BedrockAccessibilityService
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper
import java.io.OutputStreamWriter
import java.lang.reflect.Method
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

enum class ActiveBackend {
    SHIZUKU,
    ACCESSIBILITY,
    NONE
}

interface InputBackend {
    val backendType: ActiveBackend
    fun sendKey(keyCode: Int, isDown: Boolean, metaState: Int = 0, fallbackTapX: Float = -1f, fallbackTapY: Float = -1f)
    fun sendMouseButton(button: Int, isDown: Boolean, screenX: Float, screenY: Float)
    fun sendMouseMove(deltaX: Float, deltaY: Float, absX: Float, absY: Float)
    fun sendTouchPoint(id: String, isDown: Boolean, screenX: Float, screenY: Float)
}

/**
 * Privileged zero-root input dispatcher using:
 * 1) Persistent ShizukuInputDaemon (`app_process` UID 2000 shell) with IInputManager.injectInputEvent
 * 2) Direct ShizukuBinderWrapper(SystemServiceHelper.getSystemService("input")) fallback
 * 3) Interactive `sh` `input` command fallback if Binder reflection is unavailable on a custom ROM.
 */
class ShizukuInputBackend(private val context: Context) : InputBackend {
    override val backendType: ActiveBackend = ActiveBackend.SHIZUKU

    private val scopeHandler = CoroutineExceptionHandler { _, _ -> }
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + scopeHandler)

    private var shellProcess: Process? = null
    private var shellWriter: OutputStreamWriter? = null
    @Volatile
    private var daemonBinderActive: Boolean = false

    // Optional in-process ShizukuBinderWrapper fallback
    private var directInputService: Any? = null
    private var directInjectMethod: Method? = null
    private val directDownTimes = ConcurrentHashMap<Int, Long>()
    @Volatile
    private var directMouseDownTime: Long = 0L

    private fun tryInitDirectBinder(): Boolean {
        if (directInputService != null && directInjectMethod != null) return true
        return runCatching {
            val rawBinder = SystemServiceHelper.getSystemService("input") ?: return@runCatching false
            val wrapped = ShizukuBinderWrapper(rawBinder)
            val stubClass = Class.forName("android.hardware.input.IInputManager\$Stub")
            val asInterface = stubClass.getDeclaredMethod("asInterface", IBinder::class.java)
            val service = asInterface.invoke(null, wrapped) ?: return@runCatching false
            val method = service.javaClass.getMethod(
                "injectInputEvent",
                InputEvent::class.java,
                Int::class.javaPrimitiveType
            )
            directInputService = service
            directInjectMethod = method
            true
        }.getOrDefault(false)
    }

    private fun injectDirectEvent(event: InputEvent): Boolean {
        val svc = directInputService ?: return false
        val method = directInjectMethod ?: return false
        return runCatching {
            (method.invoke(svc, event, 0) as? Boolean) ?: true
        }.getOrDefault(false)
    }

    @Synchronized
    private fun ensureShell(): OutputStreamWriter? {
        val granted = runCatching {
            Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        if (!granted) {
            shellProcess = null
            shellWriter = null
            daemonBinderActive = false
            return null
        }

        val currentProc = shellProcess
        if (currentProc != null && currentProc.isAlive && shellWriter != null) {
            return shellWriter
        }

        val newProcessMethod = runCatching {
            Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            ).apply { isAccessible = true }
        }.getOrNull() ?: return null

        // Attempt 1: Launch persistent ShizukuInputDaemon via app_process
        val apkPath = runCatching { context.applicationInfo.sourceDir }.getOrNull().orEmpty()
        if (apkPath.isNotBlank()) {
            val daemonReady = runCatching {
                val safeApkPath = apkPath.replace("\"", "\\\"")
                val daemonCmd = arrayOf(
                    "sh",
                    "-c",
                    "CLASSPATH=\"$safeApkPath\" exec /system/bin/app_process /system/bin com.bedrockpad.overlay.input.ShizukuInputDaemon"
                )
                val proc = newProcessMethod.invoke(null, daemonCmd, null, null) as? Process
                if (proc != null) {
                    val latch = CountDownLatch(1)
                    var ready = false
                    ioScope.launch {
                        runCatching {
                            proc.inputStream.bufferedReader().use { r ->
                                r.forEachLine { line ->
                                    if (line.startsWith("DAEMON_")) {
                                        ready = true
                                        latch.countDown()
                                    }
                                }
                            }
                        }
                        latch.countDown()
                    }
                    ioScope.launch {
                        runCatching { proc.errorStream.bufferedReader().use { r -> r.forEachLine { } } }
                    }
                    latch.await(700, TimeUnit.MILLISECONDS)
                    if (ready && proc.isAlive) {
                        shellProcess = proc
                        daemonBinderActive = true
                        shellWriter = OutputStreamWriter(proc.outputStream)
                        true
                    } else {
                        runCatching { proc.destroy() }
                        false
                    }
                } else {
                    false
                }
            }.getOrDefault(false)

            if (daemonReady) {
                return shellWriter
            }
        }

        // Attempt 2: Plain `sh` shell fallback
        return runCatching {
            val proc = newProcessMethod.invoke(null, arrayOf("sh"), null, null) as? Process ?: return null
            shellProcess = proc
            daemonBinderActive = false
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
    private fun sendLine(cmd: String): Boolean {
        return runCatching {
            val writer = ensureShell() ?: return false
            writer.write(cmd)
            writer.flush()
            true
        }.onFailure {
            runCatching { shellWriter?.close() }
            runCatching { shellProcess?.destroy() }
            shellProcess = null
            shellWriter = null
            daemonBinderActive = false
        }.getOrDefault(false)
    }

    @Synchronized
    fun release() {
        runCatching {
            if (daemonBinderActive) {
                shellWriter?.write("QUIT\n")
                shellWriter?.flush()
            }
        }
        runCatching { shellWriter?.close() }
        runCatching { shellProcess?.destroy() }
        shellProcess = null
        shellWriter = null
        daemonBinderActive = false
        directInputService = null
        directInjectMethod = null
        ioScope.cancel()
    }

    override fun sendKey(
        keyCode: Int,
        isDown: Boolean,
        metaState: Int,
        fallbackTapX: Float,
        fallbackTapY: Float
    ) {
        if (keyCode <= 0) return
        ioScope.launch {
            runCatching {
                ensureShell()
                if (daemonBinderActive) {
                    sendLine("K $keyCode ${if (isDown) 1 else 0} $metaState\n")
                    return@runCatching
                }
                if (tryInitDirectBinder()) {
                    val now = SystemClock.uptimeMillis()
                    val downTime = if (isDown) {
                        directDownTimes[keyCode] = now
                        now
                    } else {
                        directDownTimes.remove(keyCode) ?: now
                    }
                    val ev = KeyEvent(
                        downTime,
                        now,
                        if (isDown) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP,
                        keyCode,
                        0,
                        metaState,
                        KeyCharacterMap.VIRTUAL_KEYBOARD,
                        0,
                        KeyEvent.FLAG_FROM_SYSTEM,
                        InputDevice.SOURCE_KEYBOARD
                    )
                    if (injectDirectEvent(ev)) return@runCatching
                }
                if (isDown) {
                    sendLine("input keyevent $keyCode\n")
                }
            }
        }
    }

    override fun sendMouseButton(button: Int, isDown: Boolean, screenX: Float, screenY: Float) {
        if (!screenX.isFinite() || !screenY.isFinite()) return
        val ix = screenX.coerceAtLeast(1f)
        val iy = screenY.coerceAtLeast(1f)
        ioScope.launch {
            runCatching {
                ensureShell()
                if (daemonBinderActive) {
                    sendLine("M ${if (isDown) 1 else 0} $button $ix $iy\n")
                    return@runCatching
                }
                if (tryInitDirectBinder()) {
                    val now = SystemClock.uptimeMillis()
                    val downTime = if (isDown) {
                        directMouseDownTime = now
                        now
                    } else {
                        directMouseDownTime.takeIf { it > 0L } ?: now
                    }
                    val props = arrayOf(
                        MotionEvent.PointerProperties().apply {
                            id = 0
                            toolType = MotionEvent.TOOL_TYPE_MOUSE
                        }
                    )
                    val coords = arrayOf(
                        MotionEvent.PointerCoords().apply {
                            x = ix
                            y = iy
                            pressure = if (isDown) 1f else 0f
                            size = 1f
                        }
                    )
                    val ev = MotionEvent.obtain(
                        downTime,
                        now,
                        if (isDown) MotionEvent.ACTION_DOWN else MotionEvent.ACTION_UP,
                        1,
                        props,
                        coords,
                        0,
                        if (isDown) button else 0,
                        1f,
                        1f,
                        0,
                        0,
                        InputDevice.SOURCE_MOUSE,
                        0
                    )
                    val ok = injectDirectEvent(ev)
                    ev.recycle()
                    if (ok) return@runCatching
                }
                if (isDown) {
                    sendLine("input tap ${ix.toInt()} ${iy.toInt()}\n")
                }
            }
        }
    }

    override fun sendMouseMove(deltaX: Float, deltaY: Float, absX: Float, absY: Float) {
        if (!absX.isFinite() || !absY.isFinite()) return
        ioScope.launch {
            runCatching {
                if (daemonBinderActive) {
                    sendLine("H $absX $absY\n")
                }
            }
        }
    }

    override fun sendTouchPoint(id: String, isDown: Boolean, screenX: Float, screenY: Float) {
        if (!screenX.isFinite() || !screenY.isFinite()) return
        val pointerSlot = (id.hashCode() and 0x7)
        ioScope.launch {
            runCatching {
                ensureShell()
                if (daemonBinderActive) {
                    sendLine("T ${if (isDown) 1 else 0} $pointerSlot $screenX $screenY\n")
                } else if (isDown) {
                    sendLine("input tap ${screenX.toInt()} ${screenY.toInt()}\n")
                }
            }
        }
    }
}

/**
 * Non-rooted fallback using AccessibilityService:
 * - Held touch strokes (continueStroke) for Mouse PRI/SEC and Touch Point buttons
 * - Global Back for ESC
 * - Android 13+ IME sendKeyEvent when an active input connection exists
 * - Screen touch coordinate fallback if configured on a key button
 */
class AccessibilityInputBackend(private val context: Context) : InputBackend {
    override val backendType: ActiveBackend = ActiveBackend.ACCESSIBILITY

    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile
    private var warnedShizukuNeeded = false

    override fun sendKey(
        keyCode: Int,
        isDown: Boolean,
        metaState: Int,
        fallbackTapX: Float,
        fallbackTapY: Float
    ) {
        val service = BedrockAccessibilityService.instance ?: return
        if (keyCode == KeyEvent.KEYCODE_ESCAPE) {
            if (isDown) service.performGlobalBack()
            return
        }
        // Try Android 13+ IME key delivery if chat/text field is open
        if (service.dispatchImeKey(keyCode, isDown, metaState)) {
            return
        }
        // If button has explicit touch fallback coordinates configured, hold/release that screen point
        if (fallbackTapX > 0f && fallbackTapY > 0f) {
            val touchKey = "key_$keyCode"
            if (isDown) {
                service.dispatchTouchDown(touchKey, fallbackTapX, fallbackTapY)
            } else {
                service.dispatchTouchUp(touchKey)
            }
            return
        }
        if (isDown && !warnedShizukuNeeded) {
            warnedShizukuNeeded = true
            mainHandler.post {
                Toast.makeText(
                    context,
                    "Start Shizuku for full keyboard keys (Accessibility handles touches/mouse/back).",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    override fun sendMouseButton(button: Int, isDown: Boolean, screenX: Float, screenY: Float) {
        if (screenX <= 0f || screenY <= 0f) return
        val service = BedrockAccessibilityService.instance ?: return
        val touchKey = "mouse_$button"
        if (isDown) {
            service.dispatchTouchDown(touchKey, screenX, screenY)
        } else {
            service.dispatchTouchUp(touchKey)
        }
    }

    override fun sendMouseMove(deltaX: Float, deltaY: Float, absX: Float, absY: Float) {
        // Virtual pointer coordinates are tracked inside OverlayForegroundService
    }

    override fun sendTouchPoint(id: String, isDown: Boolean, screenX: Float, screenY: Float) {
        if (screenX <= 0f || screenY <= 0f) return
        val service = BedrockAccessibilityService.instance ?: return
        if (isDown) {
            service.dispatchTouchDown("tp_$id", screenX, screenY)
        } else {
            service.dispatchTouchUp("tp_$id")
        }
    }
}

class InputInjector(private val context: Context) {
    private val shizukuBackend = ShizukuInputBackend(context)
    private val accessibilityBackend = AccessibilityInputBackend(context)
    private val heldModifierKeys = ConcurrentHashMap.newKeySet<Int>()

    private fun isModifierKeyCode(keyCode: Int): Boolean = when (keyCode) {
        KeyEvent.KEYCODE_SHIFT_LEFT,
        KeyEvent.KEYCODE_SHIFT_RIGHT,
        KeyEvent.KEYCODE_CTRL_LEFT,
        KeyEvent.KEYCODE_CTRL_RIGHT,
        KeyEvent.KEYCODE_ALT_LEFT,
        KeyEvent.KEYCODE_ALT_RIGHT,
        KeyEvent.KEYCODE_META_LEFT,
        KeyEvent.KEYCODE_META_RIGHT -> true
        else -> false
    }

    private fun computeHeldMetaState(): Int {
        var meta = 0
        if (KeyEvent.KEYCODE_SHIFT_LEFT in heldModifierKeys) {
            meta = meta or KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON
        }
        if (KeyEvent.KEYCODE_SHIFT_RIGHT in heldModifierKeys) {
            meta = meta or KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_RIGHT_ON
        }
        if (KeyEvent.KEYCODE_CTRL_LEFT in heldModifierKeys) {
            meta = meta or KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
        }
        if (KeyEvent.KEYCODE_CTRL_RIGHT in heldModifierKeys) {
            meta = meta or KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_RIGHT_ON
        }
        if (KeyEvent.KEYCODE_ALT_LEFT in heldModifierKeys) {
            meta = meta or KeyEvent.META_ALT_ON or KeyEvent.META_ALT_LEFT_ON
        }
        if (KeyEvent.KEYCODE_ALT_RIGHT in heldModifierKeys) {
            meta = meta or KeyEvent.META_ALT_ON or KeyEvent.META_ALT_RIGHT_ON
        }
        if (KeyEvent.KEYCODE_META_LEFT in heldModifierKeys) {
            meta = meta or KeyEvent.META_META_ON or KeyEvent.META_META_LEFT_ON
        }
        if (KeyEvent.KEYCODE_META_RIGHT in heldModifierKeys) {
            meta = meta or KeyEvent.META_META_ON or KeyEvent.META_META_RIGHT_ON
        }
        return meta
    }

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

    fun dispatchKey(
        keyCode: Int,
        isDown: Boolean,
        preferShizuku: Boolean,
        metaState: Int = 0,
        fallbackTapX: Float = -1f,
        fallbackTapY: Float = -1f
    ) {
        if (isModifierKeyCode(keyCode)) {
            if (isDown) heldModifierKeys.add(keyCode) else heldModifierKeys.remove(keyCode)
        }
        val effectiveMeta = metaState or computeHeldMetaState()
        activeBackend(preferShizuku)?.sendKey(keyCode, isDown, effectiveMeta, fallbackTapX, fallbackTapY)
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

    fun dispatchTouchPoint(
        id: String,
        isDown: Boolean,
        screenX: Float,
        screenY: Float,
        preferShizuku: Boolean
    ) {
        activeBackend(preferShizuku)?.sendTouchPoint(id, isDown, screenX, screenY)
    }

    fun release() {
        heldModifierKeys.clear()
        shizukuBackend.release()
    }

    companion object {
        fun isShizukuAvailable(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

        fun isShizukuGranted(): Boolean = runCatching {
            Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    }
}
