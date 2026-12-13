package com.bedrockpad.overlay.input

import android.os.IBinder
import android.os.SystemClock
import android.view.InputDevice
import android.view.InputEvent
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.MotionEvent
import java.io.BufferedReader
import java.io.InputStreamReader
import java.lang.reflect.Method
import java.util.concurrent.ConcurrentHashMap

/**
 * Privileged input injection daemon executed inside Shizuku's UID 2000 (shell) process
 * via `/system/bin/app_process`. Uses IInputManager.injectInputEvent for zero-latency
 * ACTION_DOWN / ACTION_UP key holds, SOURCE_MOUSE hover/button events, and touchscreen holds.
 */
object ShizukuInputDaemon {
    private var inputManagerTarget: Any? = null
    private var injectMethod: Method? = null
    private var injectModeArgCount: Int = 2
    private val setActionButtonMethod: Method? by lazy {
        runCatching {
            MotionEvent::class.java.getMethod("setActionButton", Int::class.javaPrimitiveType)
        }.getOrNull()
    }

    private val keyDownTimes = ConcurrentHashMap<Int, Long>()
    private val touchDownTimes = ConcurrentHashMap<Int, Long>()
    @Volatile
    private var mouseDownTime: Long = 0L

    @JvmStatic
    fun main(args: Array<String>) {
        exemptHiddenApis()
        val binderOk = initInputManager()
        println(if (binderOk) "DAEMON_BINDER_OK" else "DAEMON_SHELL_OK")
        System.out.flush()

        val reader = BufferedReader(InputStreamReader(System.`in`))
        while (true) {
            val line = reader.readLine() ?: break
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            if (trimmed == "QUIT") break
            runCatching { handleCommand(trimmed) }
        }
    }

    private fun exemptHiddenApis() {
        runCatching {
            val vmRuntimeClass = Class.forName("dalvik.system.VMRuntime")
            val getRuntime = vmRuntimeClass.getDeclaredMethod("getRuntime")
            val runtime = getRuntime.invoke(null)
            val setExemptions = vmRuntimeClass.getDeclaredMethod(
                "setHiddenApiExemptions",
                Array<String>::class.java
            )
            setExemptions.invoke(runtime, arrayOf("L"))
        }
    }

    private fun initInputManager(): Boolean {
        // Path 1: Android 14-16 InputManagerGlobal
        runCatching {
            val imgClass = Class.forName("android.hardware.input.InputManagerGlobal")
            val instance = imgClass.getDeclaredMethod("getInstance").invoke(null)
            val method = imgClass.getDeclaredMethod(
                "injectInputEvent",
                InputEvent::class.java,
                Int::class.javaPrimitiveType
            )
            if (instance != null) {
                inputManagerTarget = instance
                injectMethod = method
                injectModeArgCount = 2
                return true
            }
        }

        // Path 2: ServiceManager + IInputManager$Stub (Android 8-16)
        runCatching {
            val smClass = Class.forName("android.os.ServiceManager")
            val binder = smClass.getDeclaredMethod("getService", String::class.java)
                .invoke(null, "input") as? IBinder ?: return@runCatching
            val stubClass = Class.forName("android.hardware.input.IInputManager\$Stub")
            val service = stubClass.getDeclaredMethod("asInterface", IBinder::class.java)
                .invoke(null, binder) ?: return@runCatching
            val method = service.javaClass.getMethod(
                "injectInputEvent",
                InputEvent::class.java,
                Int::class.javaPrimitiveType
            )
            inputManagerTarget = service
            injectMethod = method
            injectModeArgCount = 2
            return true
        }

        // Path 3: InputManager.getInstance() fallback
        runCatching {
            val imClass = Class.forName("android.hardware.input.InputManager")
            val instance = imClass.getDeclaredMethod("getInstance").invoke(null)
            val method = imClass.getMethod(
                "injectInputEvent",
                InputEvent::class.java,
                Int::class.javaPrimitiveType
            )
            if (instance != null) {
                inputManagerTarget = instance
                injectMethod = method
                injectModeArgCount = 2
                return true
            }
        }
        return false
    }

    private fun injectEvent(event: InputEvent): Boolean {
        val target = inputManagerTarget ?: return false
        val method = injectMethod ?: return false
        return runCatching {
            val res = if (injectModeArgCount == 2) {
                method.invoke(target, event, 0)
            } else {
                method.invoke(target, event, 0, -1)
            }
            (res as? Boolean) ?: true
        }.getOrDefault(false)
    }

    private fun handleCommand(line: String) {
        val parts = line.split(' ')
        if (parts.isEmpty()) return
        when (parts[0]) {
            "K" -> {
                if (parts.size < 3) return
                val keyCode = parts[1].toIntOrNull() ?: return
                val isDown = parts[2] == "1"
                val meta = parts.getOrNull(3)?.toIntOrNull() ?: 0
                dispatchKey(keyCode, isDown, meta)
            }
            "M" -> {
                if (parts.size < 5) return
                val isDown = parts[1] == "1"
                val button = parts[2].toIntOrNull() ?: MotionEvent.BUTTON_PRIMARY
                val x = parts[3].toFloatOrNull() ?: return
                val y = parts[4].toFloatOrNull() ?: return
                dispatchMouseButton(button, isDown, x, y)
            }
            "H" -> {
                if (parts.size < 3) return
                val x = parts[1].toFloatOrNull() ?: return
                val y = parts[2].toFloatOrNull() ?: return
                dispatchMouseHover(x, y)
            }
            "T" -> {
                if (parts.size < 5) return
                val actionCode = parts[1].toIntOrNull() ?: return
                val pointerId = parts[2].toIntOrNull() ?: 0
                val x = parts[3].toFloatOrNull() ?: return
                val y = parts[4].toFloatOrNull() ?: return
                dispatchTouch(actionCode, pointerId, x, y)
            }
        }
    }

    private fun dispatchKey(keyCode: Int, isDown: Boolean, metaState: Int) {
        val now = SystemClock.uptimeMillis()
        val downTime = if (isDown) {
            keyDownTimes[keyCode] = now
            now
        } else {
            keyDownTimes.remove(keyCode) ?: now
        }
        val action = if (isDown) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP
        val event = KeyEvent(
            downTime,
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
        if (!injectEvent(event) && isDown) {
            runCatching {
                Runtime.getRuntime().exec(arrayOf("input", "keyevent", keyCode.toString()))
            }
        }
    }

    private fun obtainMouseEvent(
        downTime: Long,
        eventTime: Long,
        action: Int,
        buttonState: Int,
        x: Float,
        y: Float
    ): MotionEvent {
        val props = arrayOf(
            MotionEvent.PointerProperties().apply {
                id = 0
                toolType = MotionEvent.TOOL_TYPE_MOUSE
            }
        )
        val coords = arrayOf(
            MotionEvent.PointerCoords().apply {
                this.x = x
                this.y = y
                pressure = if (buttonState != 0) 1f else 0f
                size = 1f
            }
        )
        return MotionEvent.obtain(
            downTime,
            eventTime,
            action,
            1,
            props,
            coords,
            0,
            buttonState,
            1f,
            1f,
            0,
            0,
            InputDevice.SOURCE_MOUSE,
            0
        )
    }

    private fun dispatchMouseButton(button: Int, isDown: Boolean, x: Float, y: Float) {
        val now = SystemClock.uptimeMillis()
        if (isDown) {
            mouseDownTime = now
            val downEv = obtainMouseEvent(now, now, MotionEvent.ACTION_DOWN, button, x, y)
            val injected = injectEvent(downEv)
            downEv.recycle()

            val pressEv = obtainMouseEvent(now, now, MotionEvent.ACTION_BUTTON_PRESS, button, x, y)
            runCatching { setActionButtonMethod?.invoke(pressEv, button) }
            injectEvent(pressEv)
            pressEv.recycle()

            if (!injected) {
                runCatching {
                    Runtime.getRuntime().exec(arrayOf("input", "tap", x.toInt().toString(), y.toInt().toString()))
                }
            }
        } else {
            val downTime = mouseDownTime.takeIf { it > 0L } ?: now
            val relEv = obtainMouseEvent(downTime, now, MotionEvent.ACTION_BUTTON_RELEASE, 0, x, y)
            runCatching { setActionButtonMethod?.invoke(relEv, button) }
            injectEvent(relEv)
            relEv.recycle()

            val upEv = obtainMouseEvent(downTime, now, MotionEvent.ACTION_UP, 0, x, y)
            injectEvent(upEv)
            upEv.recycle()
            mouseDownTime = 0L
        }
    }

    private fun dispatchMouseHover(x: Float, y: Float) {
        val now = SystemClock.uptimeMillis()
        val hoverEv = obtainMouseEvent(now, now, MotionEvent.ACTION_HOVER_MOVE, 0, x, y)
        injectEvent(hoverEv)
        hoverEv.recycle()
    }

    private fun dispatchTouch(actionCode: Int, pointerId: Int, x: Float, y: Float) {
        val now = SystemClock.uptimeMillis()
        val downTime = when (actionCode) {
            1 -> {
                touchDownTimes[pointerId] = now
                now
            }
            0 -> touchDownTimes.remove(pointerId) ?: now
            else -> touchDownTimes[pointerId] ?: now
        }
        val action = when (actionCode) {
            1 -> MotionEvent.ACTION_DOWN
            0 -> MotionEvent.ACTION_UP
            else -> MotionEvent.ACTION_MOVE
        }
        val props = arrayOf(
            MotionEvent.PointerProperties().apply {
                id = pointerId.coerceIn(0, 15)
                toolType = MotionEvent.TOOL_TYPE_FINGER
            }
        )
        val coords = arrayOf(
            MotionEvent.PointerCoords().apply {
                this.x = x
                this.y = y
                pressure = if (actionCode == 0) 0f else 1f
                size = 1f
            }
        )
        val ev = MotionEvent.obtain(
            downTime,
            now,
            action,
            1,
            props,
            coords,
            0,
            0,
            1f,
            1f,
            0,
            0,
            InputDevice.SOURCE_TOUCHSCREEN,
            0
        )
        val injected = injectEvent(ev)
        ev.recycle()
        if (!injected && actionCode == 1) {
            runCatching {
                Runtime.getRuntime().exec(arrayOf("input", "tap", x.toInt().toString(), y.toInt().toString()))
            }
        }
    }
}
