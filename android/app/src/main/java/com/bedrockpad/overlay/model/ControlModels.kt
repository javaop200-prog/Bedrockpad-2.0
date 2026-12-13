package com.bedrockpad.overlay.model

import android.graphics.Color
import android.view.KeyEvent
import android.view.MotionEvent
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.UUID
import kotlin.math.roundToInt

@Serializable
enum class TriggerMode {
    @SerialName("momentary") MOMENTARY,
    @SerialName("toggle") TOGGLE
}

@Serializable
enum class ActionType {
    @SerialName("key") KEY,
    @SerialName("mouse_button") MOUSE_BUTTON,
    @SerialName("macro") MACRO,
    @SerialName("joystick") JOYSTICK,
    @SerialName("drawer") DRAWER,
    @SerialName("touch_point") TOUCH_POINT,
    @SerialName("special_cursor") SPECIAL_CURSOR,
    @SerialName("special_menu") SPECIAL_MENU
}

@Serializable
enum class MacroStepAction {
    @SerialName("tap") TAP,
    @SerialName("down") DOWN,
    @SerialName("up") UP,
    @SerialName("delay") DELAY
}

@Serializable
data class MacroStep(
    val id: String = UUID.randomUUID().toString(),
    val action: MacroStepAction = MacroStepAction.TAP,
    val targetType: ActionType = ActionType.KEY,
    val keyCode: Int = KeyEvent.KEYCODE_SPACE,
    val mouseButton: Int = 0,
    val label: String = "SPACE",
    val delayMs: Long = 40L
)

@Serializable
data class ControlButtonData(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val label: String,
    val actionType: ActionType = ActionType.KEY,
    val keyCode: Int = KeyEvent.KEYCODE_SPACE,
    val mouseButton: Int = 0,
    // Normalized coordinates (0f..1f) relative to screen dimensions
    val xFraction: Float,
    val yFraction: Float,
    // PojavLauncher dynamicX / dynamicY expressions (e.g. "0.8150 * ${screen_width}")
    val xExpression: String = "",
    val yExpression: String = "",
    val widthDp: Float = 64f,
    val heightDp: Float = 64f,
    val cornerRadiusDp: Float = 2f,
    val bgOpacity: Float = 0.52f,
    val bgColorHex: String = "#4D000000",
    val strokeWidthDp: Float = 1f,
    val strokeColorHex: String = "#88FFFFFF",
    val textColorHex: String = "#FFFFFFFF",
    val triggerMode: TriggerMode = TriggerMode.MOMENTARY,
    val swipeable: Boolean = false,
    val swipeGroup: String? = null,
    val passThrough: Boolean = false,
    val macroSteps: List<MacroStep> = emptyList(),
    val macroLoopWhileHeld: Boolean = false,
    // PojavLauncher Drawer support (VERTICAL, HORIZONTAL, UP, DOWN, LEFT, RIGHT)
    val drawerOrientation: String = "VERTICAL",
    val drawerButtons: List<ControlButtonData> = emptyList(),
    // Screen touch coordinate target (0f..1f) for TOUCH_POINT or Accessibility touch fallback
    val tapXFraction: Float = 0.5f,
    val tapYFraction: Float = 0.5f
)

@Serializable
data class LaunchAppTarget(
    val packageName: String,
    val label: String
)

@Serializable
data class GlobalSettings(
    val cameraSensitivity: Float = 1.0f,
    val axisMultiplierX: Float = 1.0f,
    val axisMultiplierY: Float = 1.0f,
    val swipeThresholdDp: Float = 12f,
    val swipeableEnabled: Boolean = true,
    val gridSnapEnabled: Boolean = true,
    val gridSizeDp: Int = 16,
    val virtualCursorSpeed: Float = 1.4f,
    val virtualCursorSizeDp: Float = 24f,
    val preferShizuku: Boolean = true,
    val selectedApps: List<LaunchAppTarget> = listOf(
        LaunchAppTarget(
            packageName = "com.mojang.minecraftpe",
            label = "Minecraft"
        )
    ),
    val activeAppPackage: String = "com.mojang.minecraftpe"
)

@Serializable
data class ControlProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val description: String = "",
    val version: Int = 2,
    val buttons: List<ControlButtonData> = emptyList(),
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Serializable
data class PojavExportBundle(
    val format: String = "bedrockpad-pojav-v2",
    val profile: ControlProfile,
    val settings: GlobalSettings = GlobalSettings()
)

object ArgbColorUtil {
    fun parseHexColor(rawHex: String, fallback: Int, opacityMultiplier: Float = 1f): Int {
        val trimmed = rawHex.trim().removePrefix("#")
        val parsed = when (trimmed.length) {
            8 -> runCatching { Color.parseColor("#$trimmed") }.getOrDefault(fallback)
            6 -> {
                val rgb = runCatching { Color.parseColor("#$trimmed") }.getOrDefault(fallback)
                val a = (opacityMultiplier.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
                (rgb and 0x00FFFFFF) or (a shl 24)
            }
            else -> fallback
        }
        return if (trimmed.length == 8 && opacityMultiplier < 0.999f) {
            val baseA = ((parsed ushr 24) and 0xFF) / 255f
            val effectiveA = (baseA * opacityMultiplier).coerceIn(0f, 1f)
            val aInt = (effectiveA * 255f).roundToInt().coerceIn(0, 255)
            (parsed and 0x00FFFFFF) or (aInt shl 24)
        } else {
            parsed
        }
    }

    fun normalizeToArgbHex(rawHex: String, defaultAlphaFrac: Float = 1f, fallback: String = "#4D000000"): String {
        val clean = rawHex.trim().removePrefix("#")
        return when (clean.length) {
            8 -> if (clean.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) "#${clean.uppercase()}" else fallback
            6 -> if (clean.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) {
                val a = (defaultAlphaFrac.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
                "#%02X%s".format(a, clean.uppercase())
            } else {
                fallback
            }
            else -> fallback
        }
    }

    fun toArgbInt(rawHex: String, opacityFrac: Float = 1f, fallbackRgb: Int = 0x000000): Int {
        val clean = rawHex.trim().removePrefix("#")
        if (clean.length == 8) {
            val argb = clean.toLongOrNull(16)
            if (argb != null) return argb.toInt()
        }
        val rgb = if (clean.length == 6) clean.toIntOrNull(16) ?: fallbackRgb else fallbackRgb
        val a = (opacityFrac.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
        return (a shl 24) or (rgb and 0x00FFFFFF)
    }

    fun formatArgbInt(argbInt: Int): String {
        return "#%08X".format(argbInt)
    }
}

object ControlJsonSerializer {
    val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun exportProfile(profile: ControlProfile, settings: GlobalSettings): String {
        return PojavJsonCodec.exportToPojavJson(profile, settings, json)
    }

    fun importProfile(rawJson: String): ControlProfile {
        val trimmed = rawJson.trim()
        val parsedObj = json.parseToJsonElement(trimmed) as? kotlinx.serialization.json.JsonObject
        if (parsedObj != null && PojavJsonCodec.isPojavLayout(parsedObj)) {
            return PojavJsonCodec.importFromPojavJson(parsedObj, json)
        }
        return if (trimmed.contains("\"profile\"")) {
            val bundle = json.decodeFromString<PojavExportBundle>(trimmed)
            bundle.profile.copy(
                id = UUID.randomUUID().toString(),
                updatedAtEpochMs = System.currentTimeMillis()
            )
        } else {
            val profile = json.decodeFromString<ControlProfile>(trimmed)
            profile.copy(
                id = UUID.randomUUID().toString(),
                updatedAtEpochMs = System.currentTimeMillis()
            )
        }
    }
}

object KeyCodeCatalog {
    data class KeyOption(
        val label: String,
        val keyCode: Int,
        val actionType: ActionType = ActionType.KEY,
        val mouseButton: Int = 0
    )

    val all: List<KeyOption> = buildList {
        // Movement & common Minecraft keys
        add(KeyOption("W (Forward)", KeyEvent.KEYCODE_W))
        add(KeyOption("A (Left)", KeyEvent.KEYCODE_A))
        add(KeyOption("S (Back)", KeyEvent.KEYCODE_S))
        add(KeyOption("D (Right)", KeyEvent.KEYCODE_D))
        add(KeyOption("SPACE (Jump)", KeyEvent.KEYCODE_SPACE))
        add(KeyOption("SHIFT (Sneak)", KeyEvent.KEYCODE_SHIFT_LEFT))
        add(KeyOption("RSHIFT", KeyEvent.KEYCODE_SHIFT_RIGHT))
        add(KeyOption("CTRL (Sprint)", KeyEvent.KEYCODE_CTRL_LEFT))
        add(KeyOption("ALT", KeyEvent.KEYCODE_ALT_LEFT))
        add(KeyOption("Q (Drop)", KeyEvent.KEYCODE_Q))
        add(KeyOption("E (Inventory)", KeyEvent.KEYCODE_E))
        add(KeyOption("F (Offhand)", KeyEvent.KEYCODE_F))
        add(KeyOption("T (Chat)", KeyEvent.KEYCODE_T))
        add(KeyOption("/ (Command)", KeyEvent.KEYCODE_SLASH))
        add(KeyOption("TAB (Players)", KeyEvent.KEYCODE_TAB))
        add(KeyOption("ESC (Pause/Back)", KeyEvent.KEYCODE_ESCAPE))
        add(KeyOption("ENTER", KeyEvent.KEYCODE_ENTER))
        add(KeyOption("BACKSPACE", KeyEvent.KEYCODE_DEL))

        // Mouse & Special Pojav actions
        add(KeyOption("PRI / LMB (Primary Mouse)", 0, ActionType.MOUSE_BUTTON, MotionEvent.BUTTON_PRIMARY))
        add(KeyOption("SEC / RMB (Secondary Mouse)", 0, ActionType.MOUSE_BUTTON, MotionEvent.BUTTON_SECONDARY))
        add(KeyOption("MMB (Middle Mouse)", 0, ActionType.MOUSE_BUTTON, MotionEvent.BUTTON_TERTIARY))
        add(KeyOption("MOUSE (Toggle Virtual Cursor)", 0, ActionType.SPECIAL_CURSOR))
        add(KeyOption("TOUCH POINT (Screen Tap/Hold)", 0, ActionType.TOUCH_POINT))
        add(KeyOption("JOYSTICK (Analog WASD)", 0, ActionType.JOYSTICK))
        add(KeyOption("DRAWER (Collapsible Stack)", 0, ActionType.DRAWER))
        add(KeyOption("MACRO (Multi-Step)", 0, ActionType.MACRO))

        // Function keys F1-F12
        for (f in 1..12) {
            val hint = when (f) {
                1 -> " (Hide GUI)"
                3 -> " (Debug)"
                5 -> " (View)"
                11 -> " (Fullscreen)"
                else -> ""
            }
            add(KeyOption("F$f$hint", KeyEvent.KEYCODE_F1 + (f - 1)))
        }

        // Digits 1-9, 0
        for (d in 1..9) add(KeyOption("$d (Hotbar $d)", KeyEvent.KEYCODE_1 + (d - 1)))
        add(KeyOption("0", KeyEvent.KEYCODE_0))

        // Remaining A-Z letters
        val common = setOf('W', 'A', 'S', 'D', 'Q', 'E', 'F', 'T')
        for (ch in 'A'..'Z') {
            if (ch !in common) {
                add(KeyOption(ch.toString(), KeyEvent.KEYCODE_A + (ch - 'A')))
            }
        }

        // Arrow keys
        add(KeyOption("UP ARROW", KeyEvent.KEYCODE_DPAD_UP))
        add(KeyOption("DOWN ARROW", KeyEvent.KEYCODE_DPAD_DOWN))
        add(KeyOption("LEFT ARROW", KeyEvent.KEYCODE_DPAD_LEFT))
        add(KeyOption("RIGHT ARROW", KeyEvent.KEYCODE_DPAD_RIGHT))
    }

    fun describeControl(btn: ControlButtonData): String = when (btn.actionType) {
        ActionType.MOUSE_BUTTON -> when (btn.mouseButton) {
            MotionEvent.BUTTON_SECONDARY -> "SEC / RMB"
            MotionEvent.BUTTON_TERTIARY -> "MMB"
            else -> "PRI / LMB"
        }
        ActionType.SPECIAL_CURSOR -> "MOUSE (Virtual Cursor)"
        ActionType.SPECIAL_MENU -> "MENU"
        ActionType.JOYSTICK -> "JOYSTICK (WASD)"
        ActionType.DRAWER -> "DRAWER (${btn.drawerButtons.size} items)"
        ActionType.TOUCH_POINT -> "TOUCH (${(btn.tapXFraction * 100).roundToInt()}%, ${(btn.tapYFraction * 100).roundToInt()}%)"
        ActionType.MACRO -> "MACRO (${btn.macroSteps.size} steps)"
        ActionType.KEY -> labelForKeyCode(btn.keyCode)
    }

    fun labelForKeyCode(keyCode: Int): String {
        val raw = KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_")
        return when (keyCode) {
            KeyEvent.KEYCODE_SHIFT_LEFT -> "SHIFT"
            KeyEvent.KEYCODE_SHIFT_RIGHT -> "RSHIFT"
            KeyEvent.KEYCODE_CTRL_LEFT -> "CTRL"
            KeyEvent.KEYCODE_ALT_LEFT -> "ALT"
            KeyEvent.KEYCODE_ESCAPE -> "ESC"
            KeyEvent.KEYCODE_DEL -> "BKSP"
            else -> raw
        }
    }
}

object DefaultProfiles {
    private fun hotbarButtons(): List<ControlButtonData> = (1..9).map { slot ->
        val keyCode = KeyEvent.KEYCODE_1 + (slot - 1)
        ControlButtonData(
            id = "hotbar_$slot",
            name = slot.toString(),
            label = slot.toString(),
            keyCode = keyCode,
            xFraction = 0.275f + (slot - 1) * 0.048f,
            yFraction = 0.875f,
            xExpression = "${"%.4f".format(0.275f + (slot - 1) * 0.048f)} * \${screen_width}",
            yExpression = "0.8750 * \${screen_height}",
            widthDp = 40f,
            heightDp = 40f,
            cornerRadiusDp = 2f,
            bgOpacity = 0.48f,
            bgColorHex = "#7A000000",
            strokeColorHex = "#88FFFFFF",
            swipeable = true,
            swipeGroup = "hotbar"
        )
    }

    private fun wasdCluster(): List<ControlButtonData> = listOf(
        ControlButtonData(id = "key_w", name = "W", label = "W", keyCode = KeyEvent.KEYCODE_W, xFraction = 0.11f, yFraction = 0.54f, widthDp = 56f, heightDp = 56f, swipeable = true, swipeGroup = "wasd"),
        ControlButtonData(id = "key_a", name = "A", label = "A", keyCode = KeyEvent.KEYCODE_A, xFraction = 0.04f, yFraction = 0.69f, widthDp = 56f, heightDp = 56f, swipeable = true, swipeGroup = "wasd"),
        ControlButtonData(id = "key_s", name = "S", label = "S", keyCode = KeyEvent.KEYCODE_S, xFraction = 0.11f, yFraction = 0.69f, widthDp = 56f, heightDp = 56f, swipeable = true, swipeGroup = "wasd"),
        ControlButtonData(id = "key_d", name = "D", label = "D", keyCode = KeyEvent.KEYCODE_D, xFraction = 0.18f, yFraction = 0.69f, widthDp = 56f, heightDp = 56f, swipeable = true, swipeGroup = "wasd")
    )

    private fun combatDrawer(): ControlButtonData = ControlButtonData(
        id = "pv_combat_drawer",
        name = "Combat",
        label = "Combat",
        actionType = ActionType.DRAWER,
        keyCode = 0,
        xFraction = 0.89f,
        yFraction = 0.18f,
        xExpression = "0.8900 * \${screen_width}",
        yExpression = "0.1800 * \${screen_height}",
        widthDp = 64f,
        heightDp = 42f,
        cornerRadiusDp = 2f,
        bgOpacity = 0.52f,
        bgColorHex = "#4D000000",
        strokeColorHex = "#FFFFFFFF",
        drawerOrientation = "VERTICAL",
        drawerButtons = listOf(
            ControlButtonData(
                id = "drw_pri",
                name = "PRI",
                label = "PRI",
                actionType = ActionType.MOUSE_BUTTON,
                mouseButton = MotionEvent.BUTTON_PRIMARY,
                keyCode = 0,
                xFraction = 0f,
                yFraction = 0f,
                widthDp = 64f,
                heightDp = 44f,
                bgOpacity = 0.55f,
                bgColorHex = "#55000000",
                strokeColorHex = "#FFFFFFFF",
                swipeable = true,
                swipeGroup = "drawer_combat"
            ),
            ControlButtonData(
                id = "drw_sec",
                name = "SEC",
                label = "SEC",
                actionType = ActionType.MOUSE_BUTTON,
                mouseButton = MotionEvent.BUTTON_SECONDARY,
                keyCode = 0,
                xFraction = 0f,
                yFraction = 0f,
                widthDp = 64f,
                heightDp = 44f,
                bgOpacity = 0.55f,
                bgColorHex = "#55000000",
                strokeColorHex = "#FFFFFFFF",
                swipeable = true,
                swipeGroup = "drawer_combat"
            ),
            ControlButtonData(
                id = "drw_offhand",
                name = "Offhand",
                label = "F",
                actionType = ActionType.KEY,
                keyCode = KeyEvent.KEYCODE_F,
                xFraction = 0f,
                yFraction = 0f,
                widthDp = 64f,
                heightDp = 42f,
                bgOpacity = 0.55f,
                bgColorHex = "#55000000",
                strokeColorHex = "#FFFFFFFF"
            )
        )
    )

    fun presets(): List<ControlProfile> = listOf(
        ControlProfile(
            id = "preset_pojav_default",
            name = "default",
            description = "PojavLauncher default layout with 1-9 hotbar, Jump, Shift, Q, Inventory, GUI, Chat, View, Mouse, ESC, Joystick, and Combat Drawer.",
            version = 5,
            buttons = hotbarButtons() + listOf(
                ControlButtonData(id = "pv_esc", name = "ESC", label = "ESC", keyCode = KeyEvent.KEYCODE_ESCAPE, xFraction = 0.01f, yFraction = 0.02f, widthDp = 64f, heightDp = 34f, bgColorHex = "#4D000000", strokeColorHex = "#FFFFFFFF"),
                ControlButtonData(id = "pv_chat", name = "Chat", label = "Chat", keyCode = KeyEvent.KEYCODE_T, xFraction = 0.09f, yFraction = 0.02f, widthDp = 64f, heightDp = 34f, bgColorHex = "#4D000000", strokeColorHex = "#FFFFFFFF"),
                ControlButtonData(id = "pv_tab", name = "Tab", label = "Tab", keyCode = KeyEvent.KEYCODE_TAB, xFraction = 0.17f, yFraction = 0.02f, widthDp = 60f, heightDp = 34f, bgColorHex = "#4D000000", strokeColorHex = "#FFFFFFFF"),
                ControlButtonData(id = "pv_view", name = "View", label = "View", keyCode = KeyEvent.KEYCODE_F5, xFraction = 0.01f, yFraction = 0.10f, widthDp = 64f, heightDp = 34f, bgColorHex = "#4D000000", strokeColorHex = "#FFFFFFFF"),
                ControlButtonData(id = "pv_drop", name = "Q", label = "Q", keyCode = KeyEvent.KEYCODE_Q, xFraction = 0.72f, yFraction = 0.02f, widthDp = 54f, heightDp = 44f, bgColorHex = "#4D000000", strokeColorHex = "#FFFFFFFF"),
                ControlButtonData(id = "pv_mouse", name = "Mouse", label = "Mouse", actionType = ActionType.SPECIAL_CURSOR, keyCode = 0, xFraction = 0.88f, yFraction = 0.02f, widthDp = 82f, heightDp = 34f, bgColorHex = "#4D000000", strokeColorHex = "#FFFFFFFF"),
                ControlButtonData(id = "pv_joystick", name = "Joystick", label = "STICK", actionType = ActionType.JOYSTICK, keyCode = 0, xFraction = 0.08f, yFraction = 0.48f, widthDp = 128f, heightDp = 128f, cornerRadiusDp = 999f, bgOpacity = 0.45f, bgColorHex = "#4D000000", strokeColorHex = "#88FFFFFF"),
                ControlButtonData(id = "pv_gui", name = "GUI", label = "GUI", keyCode = KeyEvent.KEYCODE_F1, xFraction = 0.01f, yFraction = 0.85f, widthDp = 56f, heightDp = 48f, bgColorHex = "#4D000000", strokeColorHex = "#FFFFFFFF"),
                ControlButtonData(id = "pv_sec", name = "SEC", label = "SEC", actionType = ActionType.MOUSE_BUTTON, mouseButton = MotionEvent.BUTTON_SECONDARY, keyCode = 0, xFraction = 0.65f, yFraction = 0.25f, widthDp = 62f, heightDp = 56f, bgColorHex = "#4D000000", strokeColorHex = "#FFFFFFFF", swipeable = true, swipeGroup = "combat"),
                ControlButtonData(id = "pv_pri", name = "PRI", label = "PRI", actionType = ActionType.MOUSE_BUTTON, mouseButton = MotionEvent.BUTTON_PRIMARY, keyCode = 0, xFraction = 0.73f, yFraction = 0.25f, widthDp = 62f, heightDp = 56f, bgColorHex = "#4D000000", strokeColorHex = "#FFFFFFFF", swipeable = true, swipeGroup = "combat"),
                ControlButtonData(id = "pv_jump", name = "Jump", label = "Jump", keyCode = KeyEvent.KEYCODE_SPACE, xFraction = 0.81f, yFraction = 0.36f, widthDp = 66f, heightDp = 56f, bgColorHex = "#4D000000", strokeColorHex = "#FFFFFFFF", swipeable = true, swipeGroup = "combat"),
                ControlButtonData(id = "pv_shift", name = "Shift", label = "Shift", keyCode = KeyEvent.KEYCODE_SHIFT_LEFT, xFraction = 0.81f, yFraction = 0.51f, widthDp = 66f, heightDp = 56f, bgColorHex = "#4D000000", strokeColorHex = "#FFFFFFFF", swipeable = true, swipeGroup = "combat"),
                ControlButtonData(id = "pv_inv", name = "Inventory", label = "Inventory", keyCode = KeyEvent.KEYCODE_E, xFraction = 0.72f, yFraction = 0.86f, widthDp = 82f, heightDp = 40f, bgColorHex = "#4D000000", strokeColorHex = "#FFFFFFFF"),
                combatDrawer()
            )
        ),
        ControlProfile(
            id = "preset_pvp",
            name = "PvP (WASD)",
            description = "PojavLauncher flat tiles with WASD cluster, sprint toggle, PRI/SEC triggers, and swipeable 1-9 hotbar.",
            buttons = wasdCluster() + hotbarButtons() + listOf(
                ControlButtonData(id = "pvp_sprint", name = "CTRL", label = "CTRL", keyCode = KeyEvent.KEYCODE_CTRL_LEFT, xFraction = 0.04f, yFraction = 0.44f, widthDp = 62f, heightDp = 44f, triggerMode = TriggerMode.TOGGLE),
                ControlButtonData(id = "pvp_sneak", name = "SHIFT", label = "SHIFT", keyCode = KeyEvent.KEYCODE_SHIFT_LEFT, xFraction = 0.18f, yFraction = 0.56f, widthDp = 56f, heightDp = 56f),
                ControlButtonData(id = "pvp_jump", name = "SPACE", label = "SPACE", keyCode = KeyEvent.KEYCODE_SPACE, xFraction = 0.85f, yFraction = 0.73f, widthDp = 82f, heightDp = 64f),
                ControlButtonData(id = "pvp_lmb", name = "PRI", label = "PRI", actionType = ActionType.MOUSE_BUTTON, mouseButton = MotionEvent.BUTTON_PRIMARY, keyCode = 0, xFraction = 0.75f, yFraction = 0.54f, widthDp = 66f, heightDp = 66f),
                ControlButtonData(id = "pvp_rmb", name = "SEC", label = "SEC", actionType = ActionType.MOUSE_BUTTON, mouseButton = MotionEvent.BUTTON_SECONDARY, keyCode = 0, xFraction = 0.86f, yFraction = 0.54f, widthDp = 66f, heightDp = 66f),
                ControlButtonData(id = "pvp_f5", name = "F5", label = "F5", keyCode = KeyEvent.KEYCODE_F5, xFraction = 0.88f, yFraction = 0.16f, widthDp = 50f, heightDp = 42f),
                ControlButtonData(id = "pvp_inv", name = "E", label = "E", keyCode = KeyEvent.KEYCODE_E, xFraction = 0.78f, yFraction = 0.74f, widthDp = 52f, heightDp = 52f),
                ControlButtonData(id = "pvp_drop", name = "Q", label = "Q", keyCode = KeyEvent.KEYCODE_Q, xFraction = 0.78f, yFraction = 0.16f, widthDp = 50f, heightDp = 42f),
                ControlButtonData(id = "pvp_cursor", name = "Mouse", label = "Mouse", actionType = ActionType.SPECIAL_CURSOR, keyCode = 0, xFraction = 0.68f, yFraction = 0.16f, widthDp = 74f, heightDp = 42f)
            )
        ),
        ControlProfile(
            id = "preset_speedbridge",
            name = "Speedbridge",
            description = "Oversized RMB/Shift rhythm pads positioned for thumb-to-index bridging precision.",
            buttons = wasdCluster() + hotbarButtons() + listOf(
                ControlButtonData(id = "sb_sneak", name = "SHIFT", label = "SHIFT", keyCode = KeyEvent.KEYCODE_SHIFT_LEFT, xFraction = 0.72f, yFraction = 0.66f, widthDp = 86f, heightDp = 76f, strokeColorHex = "#FFF59E0B"),
                ControlButtonData(id = "sb_rmb", name = "RMB", label = "RMB", actionType = ActionType.MOUSE_BUTTON, mouseButton = MotionEvent.BUTTON_SECONDARY, keyCode = 0, xFraction = 0.85f, yFraction = 0.56f, widthDp = 86f, heightDp = 86f, strokeColorHex = "#FF22C55E"),
                ControlButtonData(id = "sb_jump", name = "SPACE", label = "SPACE", keyCode = KeyEvent.KEYCODE_SPACE, xFraction = 0.85f, yFraction = 0.77f, widthDp = 86f, heightDp = 58f),
                ControlButtonData(id = "sb_esc", name = "ESC", label = "ESC", keyCode = KeyEvent.KEYCODE_ESCAPE, xFraction = 0.90f, yFraction = 0.14f, widthDp = 54f, heightDp = 40f)
            )
        ),
        ControlProfile(
            id = "preset_survival",
            name = "Survival",
            description = "Balanced layout with inventory, offhand swap, F3 info, and virtual mouse cursor.",
            buttons = wasdCluster() + hotbarButtons() + listOf(
                ControlButtonData(id = "surv_jump", name = "SPACE", label = "SPACE", keyCode = KeyEvent.KEYCODE_SPACE, xFraction = 0.86f, yFraction = 0.72f, widthDp = 78f, heightDp = 60f),
                ControlButtonData(id = "surv_sneak", name = "SHIFT", label = "SHIFT", keyCode = KeyEvent.KEYCODE_SHIFT_LEFT, xFraction = 0.18f, yFraction = 0.56f, widthDp = 56f, heightDp = 56f, triggerMode = TriggerMode.TOGGLE),
                ControlButtonData(id = "surv_inv", name = "E", label = "E", keyCode = KeyEvent.KEYCODE_E, xFraction = 0.76f, yFraction = 0.72f, widthDp = 56f, heightDp = 56f),
                ControlButtonData(id = "surv_offhand", name = "F", label = "F", keyCode = KeyEvent.KEYCODE_F, xFraction = 0.76f, yFraction = 0.56f, widthDp = 56f, heightDp = 56f),
                ControlButtonData(id = "surv_lmb", name = "LMB", label = "LMB", actionType = ActionType.MOUSE_BUTTON, mouseButton = MotionEvent.BUTTON_PRIMARY, keyCode = 0, xFraction = 0.86f, yFraction = 0.54f, widthDp = 64f, heightDp = 64f),
                ControlButtonData(id = "surv_cursor", name = "Mouse", label = "Mouse", actionType = ActionType.SPECIAL_CURSOR, keyCode = 0, xFraction = 0.74f, yFraction = 0.15f, widthDp = 74f, heightDp = 42f),
                ControlButtonData(id = "surv_f5", name = "F5", label = "F5", keyCode = KeyEvent.KEYCODE_F5, xFraction = 0.86f, yFraction = 0.15f, widthDp = 52f, heightDp = 42f)
            )
        )
    )
}
