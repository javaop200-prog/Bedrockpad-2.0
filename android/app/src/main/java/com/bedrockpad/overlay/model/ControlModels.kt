package com.bedrockpad.overlay.model

import android.view.KeyEvent
import android.view.MotionEvent
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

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
    // Normalized coordinates (0f..1f) relative to landscape screen dimensions
    val xFraction: Float,
    val yFraction: Float,
    val widthDp: Float = 64f,
    val heightDp: Float = 64f,
    val cornerRadiusDp: Float = 2f,
    val bgOpacity: Float = 0.52f,
    val bgColorHex: String = "#22252A",
    val strokeWidthDp: Float = 1f,
    val strokeColorHex: String = "#525866",
    val textColorHex: String = "#F8FAFC",
    val triggerMode: TriggerMode = TriggerMode.MOMENTARY,
    val swipeable: Boolean = false,
    val swipeGroup: String? = null,
    val passThrough: Boolean = false,
    val macroSteps: List<MacroStep> = emptyList(),
    val macroLoopWhileHeld: Boolean = false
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
    data class KeyOption(val label: String, val keyCode: Int, val actionType: ActionType = ActionType.KEY, val mouseButton: Int = 0)

    val all: List<KeyOption> = listOf(
        KeyOption("W", KeyEvent.KEYCODE_W),
        KeyOption("A", KeyEvent.KEYCODE_A),
        KeyOption("S", KeyEvent.KEYCODE_S),
        KeyOption("D", KeyEvent.KEYCODE_D),
        KeyOption("SPACE", KeyEvent.KEYCODE_SPACE),
        KeyOption("SHIFT", KeyEvent.KEYCODE_SHIFT_LEFT),
        KeyOption("CTRL", KeyEvent.KEYCODE_CTRL_LEFT),
        KeyOption("Q (Drop)", KeyEvent.KEYCODE_Q),
        KeyOption("E (Inv)", KeyEvent.KEYCODE_E),
        KeyOption("F (Offhand)", KeyEvent.KEYCODE_F),
        KeyOption("F1 (HUD)", KeyEvent.KEYCODE_F1),
        KeyOption("F3 (Debug)", KeyEvent.KEYCODE_F3),
        KeyOption("F5 (Cam)", KeyEvent.KEYCODE_F5),
        KeyOption("TAB", KeyEvent.KEYCODE_TAB),
        KeyOption("ESC", KeyEvent.KEYCODE_ESCAPE),
        KeyOption("LMB", 0, ActionType.MOUSE_BUTTON, MotionEvent.BUTTON_PRIMARY),
        KeyOption("RMB", 0, ActionType.MOUSE_BUTTON, MotionEvent.BUTTON_SECONDARY),
        KeyOption("MMB", 0, ActionType.MOUSE_BUTTON, MotionEvent.BUTTON_TERTIARY),
        KeyOption("1", KeyEvent.KEYCODE_1),
        KeyOption("2", KeyEvent.KEYCODE_2),
        KeyOption("3", KeyEvent.KEYCODE_3),
        KeyOption("4", KeyEvent.KEYCODE_4),
        KeyOption("5", KeyEvent.KEYCODE_5),
        KeyOption("6", KeyEvent.KEYCODE_6),
        KeyOption("7", KeyEvent.KEYCODE_7),
        KeyOption("8", KeyEvent.KEYCODE_8),
        KeyOption("9", KeyEvent.KEYCODE_9),
        KeyOption("MOUSE", 0, ActionType.SPECIAL_CURSOR),
        KeyOption("JOYSTICK (WASD)", 0, ActionType.JOYSTICK),
        KeyOption("MACRO", 0, ActionType.MACRO)
    )
}

object DefaultProfiles {
    private fun hotbarButtons(): List<ControlButtonData> = (1..9).map { slot ->
        val keyCode = KeyEvent.KEYCODE_1 + (slot - 1)
        ControlButtonData(
            id = "hotbar_$slot",
            name = "Hotbar $slot",
            label = slot.toString(),
            keyCode = keyCode,
            xFraction = 0.28f + (slot - 1) * 0.05f,
            yFraction = 0.87f,
            widthDp = 42f,
            heightDp = 42f,
            cornerRadiusDp = 10f,
            bgOpacity = 0.45f,
            swipeable = true,
            swipeGroup = "hotbar"
        )
    }

    private fun wasdCluster(): List<ControlButtonData> = listOf(
        ControlButtonData(id = "key_w", name = "Forward", label = "W", keyCode = KeyEvent.KEYCODE_W, xFraction = 0.11f, yFraction = 0.56f, widthDp = 56f, heightDp = 56f, swipeable = true, swipeGroup = "wasd"),
        ControlButtonData(id = "key_a", name = "Strafe Left", label = "A", keyCode = KeyEvent.KEYCODE_A, xFraction = 0.04f, yFraction = 0.70f, widthDp = 56f, heightDp = 56f, swipeable = true, swipeGroup = "wasd"),
        ControlButtonData(id = "key_s", name = "Backward", label = "S", keyCode = KeyEvent.KEYCODE_S, xFraction = 0.11f, yFraction = 0.70f, widthDp = 56f, heightDp = 56f, swipeable = true, swipeGroup = "wasd"),
        ControlButtonData(id = "key_d", name = "Strafe Right", label = "D", keyCode = KeyEvent.KEYCODE_D, xFraction = 0.18f, yFraction = 0.70f, widthDp = 56f, heightDp = 56f, swipeable = true, swipeGroup = "wasd")
    )

    fun presets(): List<ControlProfile> = listOf(
        ControlProfile(
            id = "preset_pojav_pvp",
            name = "Pojav PvP",
            description = "Authentic PojavLauncher flat translucent tiles with PRI/SEC, analog Joystick, utility bar, and CRIT macro.",
            buttons = hotbarButtons() + listOf(
                ControlButtonData(id = "pv_kb", name = "Keyboard", label = "Keyboard", keyCode = KeyEvent.KEYCODE_F3, xFraction = 0.01f, yFraction = 0.02f, widthDp = 76f, heightDp = 34f),
                ControlButtonData(id = "pv_chat", name = "Chat", label = "Chat", keyCode = KeyEvent.KEYCODE_T, xFraction = 0.10f, yFraction = 0.02f, widthDp = 64f, heightDp = 34f),
                ControlButtonData(id = "pv_tab", name = "Players", label = "Players", keyCode = KeyEvent.KEYCODE_TAB, xFraction = 0.18f, yFraction = 0.02f, widthDp = 68f, heightDp = 34f),
                ControlButtonData(id = "pv_view", name = "View", label = "View", keyCode = KeyEvent.KEYCODE_F5, xFraction = 0.01f, yFraction = 0.10f, widthDp = 76f, heightDp = 34f),
                ControlButtonData(id = "pv_mouse", name = "Mouse Toggle", label = "Mouse", actionType = ActionType.SPECIAL_CURSOR, keyCode = 0, xFraction = 0.89f, yFraction = 0.02f, widthDp = 78f, heightDp = 34f),
                ControlButtonData(id = "pv_joystick", name = "WASD Joystick", label = "STICK", actionType = ActionType.JOYSTICK, keyCode = 0, xFraction = 0.09f, yFraction = 0.48f, widthDp = 128f, heightDp = 128f, cornerRadiusDp = 999f, bgOpacity = 0.45f, strokeColorHex = "#64748B"),
                ControlButtonData(id = "pv_gui", name = "Hide GUI", label = "GUI", keyCode = KeyEvent.KEYCODE_F1, xFraction = 0.01f, yFraction = 0.84f, widthDp = 56f, heightDp = 52f),
                ControlButtonData(id = "pv_sec", name = "Secondary", label = "SEC", actionType = ActionType.MOUSE_BUTTON, mouseButton = MotionEvent.BUTTON_SECONDARY, keyCode = 0, xFraction = 0.63f, yFraction = 0.24f, widthDp = 62f, heightDp = 58f, swipeable = true, swipeGroup = "combat"),
                ControlButtonData(id = "pv_pri", name = "Primary", label = "PRI", actionType = ActionType.MOUSE_BUTTON, mouseButton = MotionEvent.BUTTON_PRIMARY, keyCode = 0, xFraction = 0.71f, yFraction = 0.24f, widthDp = 62f, heightDp = 58f, swipeable = true, swipeGroup = "combat"),
                ControlButtonData(id = "pv_jump", name = "Jump", label = "Jump", keyCode = KeyEvent.KEYCODE_SPACE, xFraction = 0.82f, yFraction = 0.34f, widthDp = 66f, heightDp = 58f, swipeable = true, swipeGroup = "combat"),
                ControlButtonData(id = "pv_shift", name = "Shift", label = "Shift", keyCode = KeyEvent.KEYCODE_SHIFT_LEFT, xFraction = 0.82f, yFraction = 0.49f, widthDp = 66f, heightDp = 58f, swipeable = true, swipeGroup = "combat"),
                ControlButtonData(id = "pv_inv", name = "Inventory", label = "Inventory", keyCode = KeyEvent.KEYCODE_E, xFraction = 0.64f, yFraction = 0.85f, widthDp = 78f, heightDp = 42f),
                ControlButtonData(id = "pv_drop", name = "Drop", label = "Q", keyCode = KeyEvent.KEYCODE_Q, xFraction = 0.68f, yFraction = 0.02f, widthDp = 54f, heightDp = 48f),
                ControlButtonData(
                    id = "pvp_crit_macro",
                    name = "Jump Crit Macro",
                    label = "CRIT",
                    actionType = ActionType.MACRO,
                    keyCode = 0,
                    xFraction = 0.71f,
                    yFraction = 0.39f,
                    widthDp = 62f,
                    heightDp = 48f,
                    swipeable = true,
                    swipeGroup = "combat",
                    macroSteps = listOf(
                        MacroStep(action = MacroStepAction.TAP, targetType = ActionType.KEY, keyCode = KeyEvent.KEYCODE_SPACE, label = "SPACE", delayMs = 140L),
                        MacroStep(action = MacroStepAction.TAP, targetType = ActionType.MOUSE_BUTTON, mouseButton = MotionEvent.BUTTON_PRIMARY, label = "LMB", delayMs = 45L)
                    )
                )
            )
        ),
        ControlProfile(
            id = "preset_pvp",
            name = "PvP (WASD)",
            description = "PojavLauncher flat tiles with WASD cluster, sprint toggle, PRI/SEC triggers, and swipeable 1-9 hotbar.",
            buttons = wasdCluster() + hotbarButtons() + listOf(
                ControlButtonData(id = "pvp_sprint", name = "Sprint", label = "CTRL", keyCode = KeyEvent.KEYCODE_CTRL_LEFT, xFraction = 0.04f, yFraction = 0.44f, widthDp = 62f, heightDp = 44f, triggerMode = TriggerMode.TOGGLE),
                ControlButtonData(id = "pvp_sneak", name = "Sneak", label = "SHIFT", keyCode = KeyEvent.KEYCODE_SHIFT_LEFT, xFraction = 0.18f, yFraction = 0.56f, widthDp = 56f, heightDp = 56f),
                ControlButtonData(id = "pvp_jump", name = "Jump", label = "SPACE", keyCode = KeyEvent.KEYCODE_SPACE, xFraction = 0.85f, yFraction = 0.73f, widthDp = 82f, heightDp = 64f),
                ControlButtonData(id = "pvp_lmb", name = "Attack", label = "PRI", actionType = ActionType.MOUSE_BUTTON, mouseButton = MotionEvent.BUTTON_PRIMARY, keyCode = 0, xFraction = 0.75f, yFraction = 0.54f, widthDp = 66f, heightDp = 66f),
                ControlButtonData(id = "pvp_rmb", name = "Use / Block", label = "SEC", actionType = ActionType.MOUSE_BUTTON, mouseButton = MotionEvent.BUTTON_SECONDARY, keyCode = 0, xFraction = 0.86f, yFraction = 0.54f, widthDp = 66f, heightDp = 66f),
                ControlButtonData(id = "pvp_f5", name = "Perspective", label = "F5", keyCode = KeyEvent.KEYCODE_F5, xFraction = 0.88f, yFraction = 0.16f, widthDp = 50f, heightDp = 42f),
                ControlButtonData(id = "pvp_inv", name = "Inventory", label = "E", keyCode = KeyEvent.KEYCODE_E, xFraction = 0.78f, yFraction = 0.74f, widthDp = 52f, heightDp = 52f),
                ControlButtonData(id = "pvp_drop", name = "Drop", label = "Q", keyCode = KeyEvent.KEYCODE_Q, xFraction = 0.78f, yFraction = 0.16f, widthDp = 50f, heightDp = 42f),
                ControlButtonData(id = "pvp_cursor", name = "Virtual Mouse", label = "MOUSE", actionType = ActionType.SPECIAL_CURSOR, keyCode = 0, xFraction = 0.68f, yFraction = 0.16f, widthDp = 64f, heightDp = 42f)
            )
        ),
        ControlProfile(
            id = "preset_speedbridge",
            name = "Speedbridge",
            description = "Oversized RMB/Shift rhythm pads positioned for thumb-to-index bridging precision.",
            buttons = wasdCluster() + hotbarButtons() + listOf(
                ControlButtonData(id = "sb_sneak", name = "Sneak Hold", label = "SHIFT", keyCode = KeyEvent.KEYCODE_SHIFT_LEFT, xFraction = 0.72f, yFraction = 0.66f, widthDp = 86f, heightDp = 76f, strokeColorHex = "#F59E0B"),
                ControlButtonData(id = "sb_rmb", name = "Place Block", label = "RMB", actionType = ActionType.MOUSE_BUTTON, mouseButton = MotionEvent.BUTTON_SECONDARY, keyCode = 0, xFraction = 0.85f, yFraction = 0.56f, widthDp = 86f, heightDp = 86f, strokeColorHex = "#22C55E"),
                ControlButtonData(id = "sb_jump", name = "Jump", label = "SPACE", keyCode = KeyEvent.KEYCODE_SPACE, xFraction = 0.85f, yFraction = 0.77f, widthDp = 86f, heightDp = 58f),
                ControlButtonData(id = "sb_esc", name = "Pause", label = "ESC", keyCode = KeyEvent.KEYCODE_ESCAPE, xFraction = 0.90f, yFraction = 0.14f, widthDp = 54f, heightDp = 40f)
            )
        ),
        ControlProfile(
            id = "preset_survival",
            name = "Survival",
            description = "Balanced layout with inventory, offhand swap, F3 info, and virtual mouse cursor.",
            buttons = wasdCluster() + hotbarButtons() + listOf(
                ControlButtonData(id = "surv_jump", name = "Jump", label = "SPACE", keyCode = KeyEvent.KEYCODE_SPACE, xFraction = 0.86f, yFraction = 0.72f, widthDp = 78f, heightDp = 60f),
                ControlButtonData(id = "surv_sneak", name = "Crouch", label = "SHIFT", keyCode = KeyEvent.KEYCODE_SHIFT_LEFT, xFraction = 0.18f, yFraction = 0.56f, widthDp = 56f, heightDp = 56f, triggerMode = TriggerMode.TOGGLE),
                ControlButtonData(id = "surv_inv", name = "Inventory", label = "E", keyCode = KeyEvent.KEYCODE_E, xFraction = 0.76f, yFraction = 0.72f, widthDp = 56f, heightDp = 56f),
                ControlButtonData(id = "surv_offhand", name = "Offhand", label = "F", keyCode = KeyEvent.KEYCODE_F, xFraction = 0.76f, yFraction = 0.56f, widthDp = 56f, heightDp = 56f),
                ControlButtonData(id = "surv_lmb", name = "Mine", label = "LMB", actionType = ActionType.MOUSE_BUTTON, mouseButton = MotionEvent.BUTTON_PRIMARY, keyCode = 0, xFraction = 0.86f, yFraction = 0.54f, widthDp = 64f, heightDp = 64f),
                ControlButtonData(id = "surv_cursor", name = "Cursor", label = "MOUSE", actionType = ActionType.SPECIAL_CURSOR, keyCode = 0, xFraction = 0.74f, yFraction = 0.15f, widthDp = 64f, heightDp = 42f),
                ControlButtonData(id = "surv_f5", name = "Camera", label = "F5", keyCode = KeyEvent.KEYCODE_F5, xFraction = 0.86f, yFraction = 0.15f, widthDp = 52f, heightDp = 42f)
            )
        )
    )
}
