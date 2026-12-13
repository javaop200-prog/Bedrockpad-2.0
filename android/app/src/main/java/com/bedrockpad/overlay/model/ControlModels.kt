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

enum class KeyCategory(val label: String) {
    LETTERS("Letters"),
    NUMBERS("Numbers"),
    FUNCTIONS("Functions"),
    MODIFIERS("Modifiers"),
    NAVIGATION("Navigation"),
    SYMBOLS("Symbols"),
    NUMPAD("Numpad"),
    MOUSE_SPECIAL("Mouse & Special")
}

enum class KeyPickerScope {
    ALL,
    DRAWER_CHILD,
    KEY_OR_MOUSE
}

object KeyCodeCatalog {
    data class KeyOption(
        val label: String,
        val shortLabel: String,
        val keyCode: Int,
        val keyCodeName: String,
        val category: KeyCategory,
        val actionType: ActionType = ActionType.KEY,
        val mouseButton: Int = 0,
        val aliases: List<String> = emptyList()
    )

    private val letterHints = mapOf(
        'W' to "Forward",
        'A' to "Left",
        'S' to "Back",
        'D' to "Right",
        'Q' to "Drop",
        'E' to "Inventory",
        'F' to "Offhand",
        'T' to "Chat"
    )

    private val lettersOrder = listOf(
        'W', 'A', 'S', 'D', 'Q', 'E', 'F', 'T',
        'B', 'C', 'G', 'H', 'I', 'J', 'K', 'L', 'M',
        'N', 'O', 'P', 'R', 'U', 'V', 'X', 'Y', 'Z'
    )

    val all: List<KeyOption> = buildList {
        // Modifiers & Lock Keys
        add(KeyOption("Left Shift (Sneak)", "SHIFT", KeyEvent.KEYCODE_SHIFT_LEFT, "KEYCODE_SHIFT_LEFT", KeyCategory.MODIFIERS, aliases = listOf("shift", "lshift", "sneak")))
        add(KeyOption("Right Shift", "RSHIFT", KeyEvent.KEYCODE_SHIFT_RIGHT, "KEYCODE_SHIFT_RIGHT", KeyCategory.MODIFIERS, aliases = listOf("rshift", "right shift")))
        add(KeyOption("Left Ctrl (Sprint)", "CTRL", KeyEvent.KEYCODE_CTRL_LEFT, "KEYCODE_CTRL_LEFT", KeyCategory.MODIFIERS, aliases = listOf("ctrl", "control", "lctrl", "sprint")))
        add(KeyOption("Right Ctrl", "RCTRL", KeyEvent.KEYCODE_CTRL_RIGHT, "KEYCODE_CTRL_RIGHT", KeyCategory.MODIFIERS, aliases = listOf("rctrl", "right ctrl", "control")))
        add(KeyOption("Left Alt", "ALT", KeyEvent.KEYCODE_ALT_LEFT, "KEYCODE_ALT_LEFT", KeyCategory.MODIFIERS, aliases = listOf("alt", "lalt", "option")))
        add(KeyOption("Right Alt (AltGr)", "RALT", KeyEvent.KEYCODE_ALT_RIGHT, "KEYCODE_ALT_RIGHT", KeyCategory.MODIFIERS, aliases = listOf("ralt", "altgr", "right alt")))
        add(KeyOption("Tab (Players)", "TAB", KeyEvent.KEYCODE_TAB, "KEYCODE_TAB", KeyCategory.MODIFIERS, aliases = listOf("tab", "players")))
        add(KeyOption("Caps Lock", "CAPS", KeyEvent.KEYCODE_CAPS_LOCK, "KEYCODE_CAPS_LOCK", KeyCategory.MODIFIERS, aliases = listOf("caps", "caps lock", "capslock")))
        add(KeyOption("Left Meta (Win / Super)", "WIN", KeyEvent.KEYCODE_META_LEFT, "KEYCODE_META_LEFT", KeyCategory.MODIFIERS, aliases = listOf("meta", "win", "super", "cmd")))
        add(KeyOption("Right Meta (Win / Super)", "RWIN", KeyEvent.KEYCODE_META_RIGHT, "KEYCODE_META_RIGHT", KeyCategory.MODIFIERS, aliases = listOf("rmeta", "rwin", "right meta")))

        // Navigation & Editing
        add(KeyOption("Space (Jump)", "SPACE", KeyEvent.KEYCODE_SPACE, "KEYCODE_SPACE", KeyCategory.NAVIGATION, aliases = listOf("space", "jump", "spacebar")))
        add(KeyOption("Enter (Return)", "ENTER", KeyEvent.KEYCODE_ENTER, "KEYCODE_ENTER", KeyCategory.NAVIGATION, aliases = listOf("enter", "return")))
        add(KeyOption("Esc (Pause / Back)", "ESC", KeyEvent.KEYCODE_ESCAPE, "KEYCODE_ESCAPE", KeyCategory.NAVIGATION, aliases = listOf("esc", "escape", "pause", "back")))
        add(KeyOption("Backspace", "BKSP", KeyEvent.KEYCODE_DEL, "KEYCODE_DEL", KeyCategory.NAVIGATION, aliases = listOf("backspace", "bksp", "del")))
        add(KeyOption("Delete (Forward Del)", "DEL", KeyEvent.KEYCODE_FORWARD_DEL, "KEYCODE_FORWARD_DEL", KeyCategory.NAVIGATION, aliases = listOf("delete", "del", "forward del")))
        add(KeyOption("Insert", "INS", KeyEvent.KEYCODE_INSERT, "KEYCODE_INSERT", KeyCategory.NAVIGATION, aliases = listOf("insert", "ins")))
        add(KeyOption("Home", "HOME", KeyEvent.KEYCODE_MOVE_HOME, "KEYCODE_MOVE_HOME", KeyCategory.NAVIGATION, aliases = listOf("home", "move_home")))
        add(KeyOption("End", "END", KeyEvent.KEYCODE_MOVE_END, "KEYCODE_MOVE_END", KeyCategory.NAVIGATION, aliases = listOf("end", "move_end")))
        add(KeyOption("Page Up", "PGUP", KeyEvent.KEYCODE_PAGE_UP, "KEYCODE_PAGE_UP", KeyCategory.NAVIGATION, aliases = listOf("page up", "pgup")))
        add(KeyOption("Page Down", "PGDN", KeyEvent.KEYCODE_PAGE_DOWN, "KEYCODE_PAGE_DOWN", KeyCategory.NAVIGATION, aliases = listOf("page down", "pgdn")))
        add(KeyOption("Up Arrow", "UP", KeyEvent.KEYCODE_DPAD_UP, "KEYCODE_DPAD_UP", KeyCategory.NAVIGATION, aliases = listOf("up", "arrow up")))
        add(KeyOption("Down Arrow", "DOWN", KeyEvent.KEYCODE_DPAD_DOWN, "KEYCODE_DPAD_DOWN", KeyCategory.NAVIGATION, aliases = listOf("down", "arrow down")))
        add(KeyOption("Left Arrow", "LEFT", KeyEvent.KEYCODE_DPAD_LEFT, "KEYCODE_DPAD_LEFT", KeyCategory.NAVIGATION, aliases = listOf("left", "arrow left")))
        add(KeyOption("Right Arrow", "RIGHT", KeyEvent.KEYCODE_DPAD_RIGHT, "KEYCODE_DPAD_RIGHT", KeyCategory.NAVIGATION, aliases = listOf("right", "arrow right")))
        add(KeyOption("Print Screen (SysRq)", "PRTSC", KeyEvent.KEYCODE_SYSRQ, "KEYCODE_SYSRQ", KeyCategory.NAVIGATION, aliases = listOf("print screen", "prtsc", "sysrq")))
        add(KeyOption("Scroll Lock", "SCRLK", KeyEvent.KEYCODE_SCROLL_LOCK, "KEYCODE_SCROLL_LOCK", KeyCategory.NAVIGATION, aliases = listOf("scroll lock", "scrlk")))
        add(KeyOption("Pause / Break", "PAUSE", KeyEvent.KEYCODE_BREAK, "KEYCODE_BREAK", KeyCategory.NAVIGATION, aliases = listOf("pause", "break")))

        // Letters A-Z
        lettersOrder.forEach { ch ->
            val hint = letterHints[ch]
            val code = KeyEvent.KEYCODE_A + (ch - 'A')
            val label = if (hint != null) "$ch ($hint)" else ch.toString()
            val aliases = if (hint != null) listOf(ch.lowercase(), hint.lowercase()) else listOf(ch.lowercase())
            add(KeyOption(label, ch.toString(), code, "KEYCODE_$ch", KeyCategory.LETTERS, aliases = aliases))
        }

        // Top-row numbers 1-9, 0
        for (d in 1..9) {
            add(KeyOption("$d (Hotbar $d)", d.toString(), KeyEvent.KEYCODE_0 + d, "KEYCODE_$d", KeyCategory.NUMBERS, aliases = listOf(d.toString(), "hotbar $d")))
        }
        add(KeyOption("0", "0", KeyEvent.KEYCODE_0, "KEYCODE_0", KeyCategory.NUMBERS, aliases = listOf("0", "zero")))

        // Function keys F1-F12
        for (f in 1..12) {
            val hint = when (f) {
                1 -> "Hide GUI"
                3 -> "Debug"
                5 -> "View"
                11 -> "Fullscreen"
                else -> null
            }
            val label = if (hint != null) "F$f ($hint)" else "F$f"
            val aliases = if (hint != null) listOf("f$f", hint.lowercase()) else listOf("f$f")
            add(KeyOption(label, "F$f", KeyEvent.KEYCODE_F1 + (f - 1), "KEYCODE_F$f", KeyCategory.FUNCTIONS, aliases = aliases))
        }

        // Punctuation & Symbols
        add(KeyOption("- (Minus / Hyphen)", "-", KeyEvent.KEYCODE_MINUS, "KEYCODE_MINUS", KeyCategory.SYMBOLS, aliases = listOf("-", "minus", "hyphen", "dash")))
        add(KeyOption("= (Equals / Plus)", "=", KeyEvent.KEYCODE_EQUALS, "KEYCODE_EQUALS", KeyCategory.SYMBOLS, aliases = listOf("=", "equals", "plus")))
        add(KeyOption("[ (Left Bracket)", "[", KeyEvent.KEYCODE_LEFT_BRACKET, "KEYCODE_LEFT_BRACKET", KeyCategory.SYMBOLS, aliases = listOf("[", "left bracket", "lbracket")))
        add(KeyOption("] (Right Bracket)", "]", KeyEvent.KEYCODE_RIGHT_BRACKET, "KEYCODE_RIGHT_BRACKET", KeyCategory.SYMBOLS, aliases = listOf("]", "right bracket", "rbracket")))
        add(KeyOption("\\ (Backslash)", "\\", KeyEvent.KEYCODE_BACKSLASH, "KEYCODE_BACKSLASH", KeyCategory.SYMBOLS, aliases = listOf("\\", "backslash", "pipe")))
        add(KeyOption("; (Semicolon)", ";", KeyEvent.KEYCODE_SEMICOLON, "KEYCODE_SEMICOLON", KeyCategory.SYMBOLS, aliases = listOf(";", "semicolon", "colon")))
        add(KeyOption("' (Apostrophe / Quote)", "'", KeyEvent.KEYCODE_APOSTROPHE, "KEYCODE_APOSTROPHE", KeyCategory.SYMBOLS, aliases = listOf("'", "apostrophe", "quote")))
        add(KeyOption("` (Grave / Tilde)", "`", KeyEvent.KEYCODE_GRAVE, "KEYCODE_GRAVE", KeyCategory.SYMBOLS, aliases = listOf("`", "~", "grave", "tilde", "backquote")))
        add(KeyOption(", (Comma)", ",", KeyEvent.KEYCODE_COMMA, "KEYCODE_COMMA", KeyCategory.SYMBOLS, aliases = listOf(",", "comma")))
        add(KeyOption(". (Period / Dot)", ".", KeyEvent.KEYCODE_PERIOD, "KEYCODE_PERIOD", KeyCategory.SYMBOLS, aliases = listOf(".", "period", "dot")))
        add(KeyOption("/ (Slash / Command)", "/", KeyEvent.KEYCODE_SLASH, "KEYCODE_SLASH", KeyCategory.SYMBOLS, aliases = listOf("/", "slash", "command")))

        // Numpad
        add(KeyOption("Num Lock", "NUMLK", KeyEvent.KEYCODE_NUM_LOCK, "KEYCODE_NUM_LOCK", KeyCategory.NUMPAD, aliases = listOf("numlock", "num lock")))
        for (d in 0..9) {
            add(KeyOption("Numpad $d", "NUM$d", KeyEvent.KEYCODE_NUMPAD_0 + d, "KEYCODE_NUMPAD_$d", KeyCategory.NUMPAD, aliases = listOf("numpad $d", "num $d", "kp$d")))
        }
        add(KeyOption("Numpad / (Divide)", "NUM /", KeyEvent.KEYCODE_NUMPAD_DIVIDE, "KEYCODE_NUMPAD_DIVIDE", KeyCategory.NUMPAD, aliases = listOf("numpad /", "numpad divide")))
        add(KeyOption("Numpad * (Multiply)", "NUM *", KeyEvent.KEYCODE_NUMPAD_MULTIPLY, "KEYCODE_NUMPAD_MULTIPLY", KeyCategory.NUMPAD, aliases = listOf("numpad *", "numpad multiply")))
        add(KeyOption("Numpad - (Subtract)", "NUM -", KeyEvent.KEYCODE_NUMPAD_SUBTRACT, "KEYCODE_NUMPAD_SUBTRACT", KeyCategory.NUMPAD, aliases = listOf("numpad -", "numpad subtract", "num minus")))
        add(KeyOption("Numpad + (Add)", "NUM +", KeyEvent.KEYCODE_NUMPAD_ADD, "KEYCODE_NUMPAD_ADD", KeyCategory.NUMPAD, aliases = listOf("numpad +", "numpad add", "num plus")))
        add(KeyOption("Numpad . (Decimal)", "NUM .", KeyEvent.KEYCODE_NUMPAD_DOT, "KEYCODE_NUMPAD_DOT", KeyCategory.NUMPAD, aliases = listOf("numpad .", "numpad dot", "numpad decimal")))
        add(KeyOption("Numpad Enter", "NUMENT", KeyEvent.KEYCODE_NUMPAD_ENTER, "KEYCODE_NUMPAD_ENTER", KeyCategory.NUMPAD, aliases = listOf("numpad enter", "num enter")))
        add(KeyOption("Numpad = (Equals)", "NUM =", KeyEvent.KEYCODE_NUMPAD_EQUALS, "KEYCODE_NUMPAD_EQUALS", KeyCategory.NUMPAD, aliases = listOf("numpad =", "numpad equals")))

        // Mouse & Special Pojav actions
        add(KeyOption("Left Mouse (PRI / LMB)", "PRI", 0, "BUTTON_PRIMARY", KeyCategory.MOUSE_SPECIAL, ActionType.MOUSE_BUTTON, MotionEvent.BUTTON_PRIMARY, aliases = listOf("left mouse", "lmb", "pri", "attack", "primary")))
        add(KeyOption("Right Mouse (SEC / RMB)", "SEC", 0, "BUTTON_SECONDARY", KeyCategory.MOUSE_SPECIAL, ActionType.MOUSE_BUTTON, MotionEvent.BUTTON_SECONDARY, aliases = listOf("right mouse", "rmb", "sec", "use", "place", "secondary")))
        add(KeyOption("Middle Mouse (MMB)", "MMB", 0, "BUTTON_TERTIARY", KeyCategory.MOUSE_SPECIAL, ActionType.MOUSE_BUTTON, MotionEvent.BUTTON_TERTIARY, aliases = listOf("middle mouse", "mmb", "pick block")))
        add(KeyOption("Virtual Cursor Toggle (Mouse)", "Mouse", 0, "VIRTUAL_CURSOR", KeyCategory.MOUSE_SPECIAL, ActionType.SPECIAL_CURSOR, aliases = listOf("virtual cursor", "mouse")))
        add(KeyOption("Touch Point (Screen Tap/Hold)", "TOUCH", 0, "TOUCH_POINT", KeyCategory.MOUSE_SPECIAL, ActionType.TOUCH_POINT, aliases = listOf("touch point", "screen tap")))
        add(KeyOption("Virtual Joystick (Analog WASD)", "STICK", 0, "JOYSTICK_WASD", KeyCategory.MOUSE_SPECIAL, ActionType.JOYSTICK, aliases = listOf("joystick", "analog")))
        add(KeyOption("Drawer (Collapsible Stack)", "DRAWER", 0, "DRAWER_STACK", KeyCategory.MOUSE_SPECIAL, ActionType.DRAWER, aliases = listOf("drawer", "stack")))
        add(KeyOption("Macro (Multi-Step)", "MACRO", 0, "MACRO_SEQUENCE", KeyCategory.MOUSE_SPECIAL, ActionType.MACRO, aliases = listOf("macro", "combo", "sequence")))
    }

    fun filter(
        query: String,
        category: KeyCategory?,
        scope: KeyPickerScope = KeyPickerScope.ALL
    ): List<KeyOption> {
        val scoped = when (scope) {
            KeyPickerScope.KEY_OR_MOUSE -> all.filter { it.actionType == ActionType.KEY || it.actionType == ActionType.MOUSE_BUTTON }
            KeyPickerScope.DRAWER_CHILD -> all.filter {
                it.actionType == ActionType.KEY ||
                    it.actionType == ActionType.MOUSE_BUTTON ||
                    it.actionType == ActionType.TOUCH_POINT ||
                    it.actionType == ActionType.SPECIAL_CURSOR
            }
            KeyPickerScope.ALL -> all
        }
        val byCat = if (category == null) scoped else scoped.filter { it.category == category }
        val q = query.trim().lowercase()
        if (q.isEmpty()) return byCat
        return byCat.filter { opt ->
            opt.label.lowercase().contains(q) ||
                opt.shortLabel.lowercase().contains(q) ||
                opt.keyCodeName.lowercase().contains(q) ||
                opt.aliases.any { it.lowercase().contains(q) }
        }
    }

    fun findByKeyCode(keyCode: Int): KeyOption? =
        all.firstOrNull { it.actionType == ActionType.KEY && it.keyCode == keyCode }

    fun shouldAutoFillLabel(currentLabel: String): Boolean {
        val trimmed = currentLabel.trim()
        if (trimmed.isEmpty()) return true
        return Regex("^((Button|Key|Sub|Macro)\\s*\\d*|K\\d+|New Key|New Button)$", RegexOption.IGNORE_CASE)
            .matches(trimmed)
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
        ActionType.KEY -> findByKeyCode(btn.keyCode)?.label ?: labelForKeyCode(btn.keyCode)
    }

    fun labelForKeyCode(keyCode: Int): String {
        findByKeyCode(keyCode)?.let { return it.shortLabel }
        val raw = KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_")
        return when (keyCode) {
            KeyEvent.KEYCODE_SHIFT_LEFT -> "SHIFT"
            KeyEvent.KEYCODE_SHIFT_RIGHT -> "RSHIFT"
            KeyEvent.KEYCODE_CTRL_LEFT -> "CTRL"
            KeyEvent.KEYCODE_CTRL_RIGHT -> "RCTRL"
            KeyEvent.KEYCODE_ALT_LEFT -> "ALT"
            KeyEvent.KEYCODE_ALT_RIGHT -> "RALT"
            KeyEvent.KEYCODE_META_LEFT -> "WIN"
            KeyEvent.KEYCODE_META_RIGHT -> "RWIN"
            KeyEvent.KEYCODE_ESCAPE -> "ESC"
            KeyEvent.KEYCODE_DEL -> "BKSP"
            KeyEvent.KEYCODE_FORWARD_DEL -> "DEL"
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
