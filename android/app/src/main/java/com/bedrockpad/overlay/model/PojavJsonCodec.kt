package com.bedrockpad.overlay.model

import android.view.KeyEvent
import android.view.MotionEvent
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import java.util.UUID

/**
 * Bidirectional codec for original PojavLauncher / ZalithLauncher control layout JSONs
 * (version 4-8: mControlDataList, mDrawerDataList, mJoystickDataList, dynamicX/Y, ARGB ints,
 * GLFW keycodes & SPECIALBTN_* codes).
 */
object PojavJsonCodec {
    private const val REF_CANVAS_W = 920f
    private const val REF_CANVAS_H = 518f

    private const val SPECIALBTN_KEYBOARD = -1
    private const val SPECIALBTN_TOGGLECTRL = -2
    private const val SPECIALBTN_MOUSEPRI = -3
    private const val SPECIALBTN_MOUSESEC = -4
    private const val SPECIALBTN_VIRTUALMOUSE = -5
    private const val SPECIALBTN_MOUSEMID = -6
    private const val SPECIALBTN_SCROLLUP = -7
    private const val SPECIALBTN_SCROLLDOWN = -8
    private const val SPECIALBTN_MENU = -9

    private val glfwToAndroid: Map<Int, Int> = buildMap {
        put(32, KeyEvent.KEYCODE_SPACE)
        put(39, KeyEvent.KEYCODE_APOSTROPHE)
        put(44, KeyEvent.KEYCODE_COMMA)
        put(45, KeyEvent.KEYCODE_MINUS)
        put(46, KeyEvent.KEYCODE_PERIOD)
        put(47, KeyEvent.KEYCODE_SLASH)
        put(59, KeyEvent.KEYCODE_SEMICOLON)
        put(61, KeyEvent.KEYCODE_EQUALS)
        put(91, KeyEvent.KEYCODE_LEFT_BRACKET)
        put(92, KeyEvent.KEYCODE_BACKSLASH)
        put(93, KeyEvent.KEYCODE_RIGHT_BRACKET)
        put(96, KeyEvent.KEYCODE_GRAVE)
        put(256, KeyEvent.KEYCODE_ESCAPE)
        put(257, KeyEvent.KEYCODE_ENTER)
        put(258, KeyEvent.KEYCODE_TAB)
        put(259, KeyEvent.KEYCODE_DEL)
        put(260, KeyEvent.KEYCODE_INSERT)
        put(261, KeyEvent.KEYCODE_FORWARD_DEL)
        put(262, KeyEvent.KEYCODE_DPAD_RIGHT)
        put(263, KeyEvent.KEYCODE_DPAD_LEFT)
        put(264, KeyEvent.KEYCODE_DPAD_DOWN)
        put(265, KeyEvent.KEYCODE_DPAD_UP)
        put(266, KeyEvent.KEYCODE_PAGE_UP)
        put(267, KeyEvent.KEYCODE_PAGE_DOWN)
        put(268, KeyEvent.KEYCODE_MOVE_HOME)
        put(269, KeyEvent.KEYCODE_MOVE_END)
        put(280, KeyEvent.KEYCODE_CAPS_LOCK)
        put(281, KeyEvent.KEYCODE_SCROLL_LOCK)
        put(282, KeyEvent.KEYCODE_NUM_LOCK)
        put(283, KeyEvent.KEYCODE_SYSRQ)
        put(284, KeyEvent.KEYCODE_BREAK)
        put(330, KeyEvent.KEYCODE_NUMPAD_DOT)
        put(331, KeyEvent.KEYCODE_NUMPAD_DIVIDE)
        put(332, KeyEvent.KEYCODE_NUMPAD_MULTIPLY)
        put(333, KeyEvent.KEYCODE_NUMPAD_SUBTRACT)
        put(334, KeyEvent.KEYCODE_NUMPAD_ADD)
        put(335, KeyEvent.KEYCODE_NUMPAD_ENTER)
        put(336, KeyEvent.KEYCODE_NUMPAD_EQUALS)
        put(340, KeyEvent.KEYCODE_SHIFT_LEFT)
        put(341, KeyEvent.KEYCODE_CTRL_LEFT)
        put(342, KeyEvent.KEYCODE_ALT_LEFT)
        put(343, KeyEvent.KEYCODE_META_LEFT)
        put(344, KeyEvent.KEYCODE_SHIFT_RIGHT)
        put(345, KeyEvent.KEYCODE_CTRL_RIGHT)
        put(346, KeyEvent.KEYCODE_ALT_RIGHT)
        put(347, KeyEvent.KEYCODE_META_RIGHT)
        for (d in 0..9) put(48 + d, KeyEvent.KEYCODE_0 + d)
        for (d in 0..9) put(320 + d, KeyEvent.KEYCODE_NUMPAD_0 + d)
        for (i in 0 until 26) put(65 + i, KeyEvent.KEYCODE_A + i)
        for (f in 1..12) put(289 + f, KeyEvent.KEYCODE_F1 + (f - 1))
    }

    private val androidToGlfw: Map<Int, Int> = buildMap {
        glfwToAndroid.forEach { (glfw, android) ->
            if (!containsKey(android)) put(android, glfw)
        }
    }

    fun isPojavLayout(root: JsonObject): Boolean {
        return root.containsKey("mControlDataList") ||
            root.containsKey("mJoystickDataList") ||
            root.containsKey("mDrawerDataList") ||
            root.containsKey("controls")
    }

    private fun buildPojavControlJsonObject(btn: ControlButtonData, json: Json): JsonObject {
        val keycodes = if (btn.actionType == ActionType.MACRO && btn.macroSteps.isNotEmpty()) {
            val mapped = btn.macroSteps
                .filter { it.action != MacroStepAction.DELAY }
                .take(4)
                .map { androidToGlfwCode(it.targetType, it.keyCode, it.mouseButton) }
            listOf(
                mapped.getOrElse(0) { 0 },
                mapped.getOrElse(1) { 0 },
                mapped.getOrElse(2) { 0 },
                mapped.getOrElse(3) { 0 }
            )
        } else {
            listOf(androidToGlfwCode(btn.actionType, btn.keyCode, btn.mouseButton), 0, 0, 0)
        }

        val dynX = btn.xExpression.takeIf { it.isNotBlank() }
            ?: "${"%.4f".format(btn.xFraction)} * \${screen_width}"
        val dynY = btn.yExpression.takeIf { it.isNotBlank() }
            ?: "${"%.4f".format(btn.yFraction)} * \${screen_height}"

        return buildJsonObject {
            put("name", btn.label)
            put("keycodes", buildJsonArray { keycodes.forEach { add(JsonPrimitive(it)) } })
            put("dynamicX", dynX)
            put("dynamicY", dynY)
            put("width", btn.widthDp)
            put("height", btn.heightDp)
            put("bgColor", ArgbColorUtil.toArgbInt(btn.bgColorHex, btn.bgOpacity))
            put("strokeColor", ArgbColorUtil.toArgbInt(btn.strokeColorHex, 1f, 0xFFFFFF))
            put("strokeWidth", btn.strokeWidthDp)
            put("cornerRadius", btn.cornerRadiusDp)
            put("opacity", btn.bgOpacity)
            put("isToggle", btn.triggerMode == TriggerMode.TOGGLE)
            put("isSwipeable", btn.swipeable)
            put("passThruEnabled", btn.passThrough)
            put("displayInGame", true)
            put("displayInMenu", true)
            put("isDynamicBtn", false)
            put("bedrockpadId", btn.id)
            put("bedrockpadName", btn.name)
            put("bedrockpadActionType", btn.actionType.name)
            if (btn.actionType == ActionType.TOUCH_POINT || btn.tapXFraction != 0.5f || btn.tapYFraction != 0.5f) {
                put("bedrockpadTapX", btn.tapXFraction)
                put("bedrockpadTapY", btn.tapYFraction)
            }
            if (btn.actionType == ActionType.MACRO && btn.macroSteps.isNotEmpty()) {
                put("bedrockpadMacroLoopWhileHeld", btn.macroLoopWhileHeld)
                put(
                    "bedrockpadMacroSteps",
                    json.encodeToJsonElement(
                        kotlinx.serialization.builtins.ListSerializer(MacroStep.serializer()),
                        btn.macroSteps
                    )
                )
            }
        }
    }

    fun exportToPojavJson(profile: ControlProfile, settings: GlobalSettings, json: Json): String {
        val controlsArray = buildJsonArray {
            profile.buttons
                .filter { it.actionType != ActionType.JOYSTICK && it.actionType != ActionType.DRAWER }
                .forEach { btn -> add(buildPojavControlJsonObject(btn, json)) }
        }

        val drawersArray = buildJsonArray {
            profile.buttons
                .filter { it.actionType == ActionType.DRAWER }
                .forEach { drawer ->
                    add(
                        buildJsonObject {
                            put("properties", buildPojavControlJsonObject(drawer, json))
                            put("orientation", drawer.drawerOrientation)
                            put("isOpen", false)
                            put(
                                "buttonProperties",
                                buildJsonArray {
                                    drawer.drawerButtons.forEach { child ->
                                        add(buildPojavControlJsonObject(child, json))
                                    }
                                }
                            )
                        }
                    )
                }
        }

        val joysticksArray = buildJsonArray {
            profile.buttons.filter { it.actionType == ActionType.JOYSTICK }.forEach { stick ->
                val dynX = stick.xExpression.takeIf { it.isNotBlank() }
                    ?: "${"%.4f".format(stick.xFraction)} * \${screen_width}"
                val dynY = stick.yExpression.takeIf { it.isNotBlank() }
                    ?: "${"%.4f".format(stick.yFraction)} * \${screen_height}"
                add(
                    buildJsonObject {
                        put("dynamicX", dynX)
                        put("dynamicY", dynY)
                        put("width", stick.widthDp)
                        put("height", stick.heightDp)
                        put("bgColor", ArgbColorUtil.toArgbInt(stick.bgColorHex, stick.bgOpacity))
                        put("strokeColor", ArgbColorUtil.toArgbInt(stick.strokeColorHex, 1f, 0xFFFFFF))
                        put("strokeWidth", stick.strokeWidthDp)
                        put("opacity", stick.bgOpacity)
                        put("forwardLock", false)
                        put("absolute", false)
                        put("displayInGame", true)
                        put("displayInMenu", false)
                        put("bedrockpadId", stick.id)
                        put("bedrockpadName", stick.name)
                    }
                )
            }
        }

        val root = buildJsonObject {
            put("version", 8)
            put("scaledAt", 100.0)
            put("mControlDataList", controlsArray)
            put("mDrawerDataList", drawersArray)
            put("mJoystickDataList", joysticksArray)
            put("name", profile.name)
            put("description", profile.description)
            put("settings", json.encodeToJsonElement(GlobalSettings.serializer(), settings))
        }
        return json.encodeToString(JsonObject.serializer(), root)
    }

    fun importFromPojavJson(root: JsonObject, json: Json): ControlProfile {
        val scaledAt = (root["scaledAt"] as? JsonPrimitive)?.floatOrNull ?: 100f
        val scaleFactor = if (scaledAt > 10f) scaledAt / 100f else if (scaledAt > 0f) scaledAt else 1f

        val buttons = mutableListOf<ControlButtonData>()

        val controlList = (root["mControlDataList"] as? JsonArray)
            ?: (root["controls"] as? JsonArray)
        controlList?.forEachIndexed { idx, elem ->
            (elem as? JsonObject)?.let { obj ->
                buttons.add(convertControlObject(obj, idx, scaleFactor, json))
            }
        }

        val drawerList = root["mDrawerDataList"] as? JsonArray
        drawerList?.forEachIndexed { dIdx, drawerElem ->
            val drawerObj = drawerElem as? JsonObject ?: return@forEachIndexed
            val propsObj = (drawerObj["properties"] as? JsonObject) ?: JsonObject(emptyMap())
            val orientation = ((drawerObj["orientation"] as? JsonPrimitive)?.contentOrNull ?: "VERTICAL").uppercase()
            val childrenArr = drawerObj["buttonProperties"] as? JsonArray
            val children = buildList {
                childrenArr?.forEachIndexed { cIdx, childElem ->
                    (childElem as? JsonObject)?.let { child ->
                        add(convertControlObject(child, 500 + dIdx * 20 + cIdx, scaleFactor, json))
                    }
                }
            }
            val headerBase = convertControlObject(propsObj, 400 + dIdx, scaleFactor, json)
            buttons.add(
                headerBase.copy(
                    actionType = ActionType.DRAWER,
                    keyCode = 0,
                    mouseButton = 0,
                    label = headerBase.label.ifBlank { "Drawer ${dIdx + 1}" },
                    drawerOrientation = orientation,
                    drawerButtons = children
                )
            )
        }

        val joystickList = root["mJoystickDataList"] as? JsonArray
        joystickList?.forEachIndexed { jIdx, stickElem ->
            (stickElem as? JsonObject)?.let { stick ->
                buttons.add(convertJoystickObject(stick, jIdx, scaleFactor))
            }
        }

        val versionNum = (root["version"] as? JsonPrimitive)?.intOrNull
            ?: (root["mLayoutVersion"] as? JsonPrimitive)?.intOrNull
            ?: 8
        val name = (root["name"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: "Pojav Layout v$versionNum"
        val description = (root["description"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: "Imported PojavLauncher layout (${buttons.size} controls)"

        return ControlProfile(
            id = UUID.randomUUID().toString(),
            name = name,
            description = description,
            version = versionNum,
            buttons = buttons,
            updatedAtEpochMs = System.currentTimeMillis()
        )
    }

    private fun convertControlObject(
        obj: JsonObject,
        idx: Int,
        scaleFactor: Float,
        json: Json
    ): ControlButtonData {
        val label = (obj["name"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: "Key ${idx + 1}"
        val widthDp = (((obj["width"] as? JsonPrimitive)?.floatOrNull ?: 58f) * scaleFactor).coerceIn(24f, 220f)
        val heightDp = (((obj["height"] as? JsonPrimitive)?.floatOrNull ?: 56f) * scaleFactor).coerceIn(24f, 220f)

        val xExpr = (obj["dynamicX"] as? JsonPrimitive)?.contentOrNull ?: ""
        val yExpr = (obj["dynamicY"] as? JsonPrimitive)?.contentOrNull ?: ""
        val xPx = if (xExpr.isNotBlank()) {
            evaluateDynamicExpression(xExpr, REF_CANVAS_W, REF_CANVAS_H, widthDp, heightDp, scaleFactor)
        } else {
            val rawX = (obj["x"] as? JsonPrimitive)?.floatOrNull ?: 0f
            if (rawX <= 1f) rawX * REF_CANVAS_W else rawX
        }
        val yPx = if (yExpr.isNotBlank()) {
            evaluateDynamicExpression(yExpr, REF_CANVAS_W, REF_CANVAS_H, widthDp, heightDp, scaleFactor)
        } else {
            val rawY = (obj["y"] as? JsonPrimitive)?.floatOrNull ?: 0f
            if (rawY <= 1f) rawY * REF_CANVAS_H else rawY
        }

        val xFraction = (xPx / REF_CANVAS_W).coerceIn(0f, (1f - widthDp / REF_CANVAS_W).coerceAtLeast(0f))
        val yFraction = (yPx / REF_CANVAS_H).coerceIn(0f, (1f - heightDp / REF_CANVAS_H).coerceAtLeast(0f))

        val (bgHex, bgAlpha) = unpackArgb(obj["bgColor"], "#4D000000", 0.52f)
        val (strokeHex, _) = unpackArgb(obj["strokeColor"], "#FFFFFFFF", 1f)
        val opacity = ((obj["opacity"] as? JsonPrimitive)?.floatOrNull ?: bgAlpha).coerceIn(0.05f, 1f)
        val cornerRadius = ((obj["cornerRadius"] as? JsonPrimitive)?.floatOrNull ?: 2f).coerceIn(0f, 48f)
        val strokeWidth = ((obj["strokeWidth"] as? JsonPrimitive)?.floatOrNull ?: 1f).coerceIn(0f, 6f)

        val keycodes = (obj["keycodes"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.intOrNull }
            ?.filter { it != 0 }
            ?: listOfNotNull((obj["key"] as? JsonPrimitive)?.intOrNull?.takeIf { it != 0 })

        val savedMacroElem = obj["bedrockpadMacroSteps"] as? JsonArray
        val parsedMacros = savedMacroElem?.let { arr ->
            runCatching {
                json.decodeFromString(
                    kotlinx.serialization.builtins.ListSerializer(MacroStep.serializer()),
                    arr.toString()
                )
            }.getOrNull()
        }

        val savedActionHint = (obj["bedrockpadActionType"] as? JsonPrimitive)?.contentOrNull
        var actionType = ActionType.KEY
        var keyCode = KeyEvent.KEYCODE_SPACE
        var mouseButton = 0
        var macroSteps: List<MacroStep> = emptyList()

        if (savedActionHint == ActionType.TOUCH_POINT.name) {
            actionType = ActionType.TOUCH_POINT
            keyCode = 0
        } else if (!parsedMacros.isNullOrEmpty()) {
            actionType = ActionType.MACRO
            keyCode = 0
            macroSteps = parsedMacros
        } else if (keycodes.size > 1) {
            actionType = ActionType.MACRO
            keyCode = 0
            macroSteps = keycodes.mapIndexed { stepIdx, code ->
                val mapped = mapGlfwCode(code)
                MacroStep(
                    action = MacroStepAction.TAP,
                    targetType = if (mapped.first == ActionType.MOUSE_BUTTON) ActionType.MOUSE_BUTTON else ActionType.KEY,
                    keyCode = mapped.second,
                    mouseButton = mapped.third,
                    label = label,
                    delayMs = if (stepIdx == 0) 90L else 40L
                )
            }
        } else {
            val mapped = mapGlfwCode(keycodes.firstOrNull() ?: 32)
            actionType = mapped.first
            keyCode = mapped.second
            mouseButton = mapped.third
        }

        val tapX = (obj["bedrockpadTapX"] as? JsonPrimitive)?.floatOrNull?.coerceIn(0f, 1f) ?: 0.5f
        val tapY = (obj["bedrockpadTapY"] as? JsonPrimitive)?.floatOrNull?.coerceIn(0f, 1f) ?: 0.5f

        return ControlButtonData(
            id = (obj["bedrockpadId"] as? JsonPrimitive)?.contentOrNull ?: UUID.randomUUID().toString(),
            name = (obj["bedrockpadName"] as? JsonPrimitive)?.contentOrNull ?: label,
            label = label,
            actionType = actionType,
            keyCode = keyCode,
            mouseButton = mouseButton,
            xFraction = xFraction,
            yFraction = yFraction,
            xExpression = xExpr,
            yExpression = yExpr,
            widthDp = widthDp,
            heightDp = heightDp,
            cornerRadiusDp = cornerRadius,
            bgOpacity = opacity,
            bgColorHex = bgHex,
            strokeWidthDp = strokeWidth,
            strokeColorHex = strokeHex,
            triggerMode = if ((obj["isToggle"] as? JsonPrimitive)?.booleanOrNull == true) TriggerMode.TOGGLE else TriggerMode.MOMENTARY,
            swipeable = (obj["isSwipeable"] as? JsonPrimitive)?.booleanOrNull == true,
            passThrough = (obj["passThruEnabled"] as? JsonPrimitive)?.booleanOrNull == true,
            macroSteps = macroSteps,
            macroLoopWhileHeld = (obj["bedrockpadMacroLoopWhileHeld"] as? JsonPrimitive)?.booleanOrNull == true,
            tapXFraction = tapX,
            tapYFraction = tapY
        )
    }

    private fun convertJoystickObject(
        obj: JsonObject,
        idx: Int,
        scaleFactor: Float
    ): ControlButtonData {
        val widthDp = (((obj["width"] as? JsonPrimitive)?.floatOrNull ?: 128f) * scaleFactor).coerceIn(64f, 220f)
        val heightDp = (((obj["height"] as? JsonPrimitive)?.floatOrNull ?: 128f) * scaleFactor).coerceIn(64f, 220f)
        val xExpr = (obj["dynamicX"] as? JsonPrimitive)?.contentOrNull ?: "0.08 * \${screen_width}"
        val yExpr = (obj["dynamicY"] as? JsonPrimitive)?.contentOrNull ?: "0.48 * \${screen_height}"
        val xPx = evaluateDynamicExpression(xExpr, REF_CANVAS_W, REF_CANVAS_H, widthDp, heightDp, scaleFactor)
        val yPx = evaluateDynamicExpression(yExpr, REF_CANVAS_W, REF_CANVAS_H, widthDp, heightDp, scaleFactor)

        val (bgHex, bgAlpha) = unpackArgb(obj["bgColor"], "#4D000000", 0.45f)
        val (strokeHex, _) = unpackArgb(obj["strokeColor"], "#88FFFFFF", 1f)
        val opacity = ((obj["opacity"] as? JsonPrimitive)?.floatOrNull ?: bgAlpha).coerceIn(0.05f, 1f)

        return ControlButtonData(
            id = (obj["bedrockpadId"] as? JsonPrimitive)?.contentOrNull ?: "pojav_stick_$idx",
            name = (obj["bedrockpadName"] as? JsonPrimitive)?.contentOrNull ?: "Joystick",
            label = "STICK",
            actionType = ActionType.JOYSTICK,
            keyCode = 0,
            xFraction = (xPx / REF_CANVAS_W).coerceIn(0f, (1f - widthDp / REF_CANVAS_W).coerceAtLeast(0f)),
            yFraction = (yPx / REF_CANVAS_H).coerceIn(0f, (1f - heightDp / REF_CANVAS_H).coerceAtLeast(0f)),
            xExpression = xExpr,
            yExpression = yExpr,
            widthDp = widthDp,
            heightDp = heightDp,
            cornerRadiusDp = 999f,
            bgOpacity = opacity,
            bgColorHex = bgHex,
            strokeWidthDp = (obj["strokeWidth"] as? JsonPrimitive)?.floatOrNull ?: 1f,
            strokeColorHex = strokeHex
        )
    }

    private fun mapGlfwCode(glfwCode: Int): Triple<ActionType, Int, Int> = when (glfwCode) {
        SPECIALBTN_MOUSEPRI -> Triple(ActionType.MOUSE_BUTTON, 0, MotionEvent.BUTTON_PRIMARY)
        SPECIALBTN_MOUSESEC -> Triple(ActionType.MOUSE_BUTTON, 0, MotionEvent.BUTTON_SECONDARY)
        SPECIALBTN_MOUSEMID -> Triple(ActionType.MOUSE_BUTTON, 0, MotionEvent.BUTTON_TERTIARY)
        SPECIALBTN_VIRTUALMOUSE -> Triple(ActionType.SPECIAL_CURSOR, 0, 0)
        SPECIALBTN_KEYBOARD -> Triple(ActionType.KEY, KeyEvent.KEYCODE_F3, 0)
        SPECIALBTN_TOGGLECTRL -> Triple(ActionType.KEY, KeyEvent.KEYCODE_F1, 0)
        SPECIALBTN_MENU -> Triple(ActionType.KEY, KeyEvent.KEYCODE_ESCAPE, 0)
        SPECIALBTN_SCROLLUP -> Triple(ActionType.KEY, KeyEvent.KEYCODE_PAGE_UP, 0)
        SPECIALBTN_SCROLLDOWN -> Triple(ActionType.KEY, KeyEvent.KEYCODE_PAGE_DOWN, 0)
        else -> Triple(ActionType.KEY, glfwToAndroid[glfwCode] ?: KeyEvent.KEYCODE_SPACE, 0)
    }

    private fun androidToGlfwCode(actionType: ActionType, keyCode: Int, mouseButton: Int): Int = when (actionType) {
        ActionType.SPECIAL_CURSOR -> SPECIALBTN_VIRTUALMOUSE
        ActionType.SPECIAL_MENU -> SPECIALBTN_MENU
        ActionType.MOUSE_BUTTON -> when (mouseButton) {
            MotionEvent.BUTTON_SECONDARY -> SPECIALBTN_MOUSESEC
            MotionEvent.BUTTON_TERTIARY -> SPECIALBTN_MOUSEMID
            else -> SPECIALBTN_MOUSEPRI
        }
        else -> androidToGlfw[keyCode] ?: 32
    }

    private fun unpackArgb(elem: JsonElement?, fallbackHex: String, fallbackAlpha: Float): Pair<String, Float> {
        val prim = elem as? JsonPrimitive ?: return fallbackHex to fallbackAlpha
        val intVal = prim.intOrNull
        if (intVal != null) {
            val alpha = ((intVal ushr 24) and 0xFF) / 255f
            val hex = "#%08X".format(intVal)
            return hex to if (alpha > 0f) alpha else fallbackAlpha
        }
        val strVal = prim.contentOrNull
        if (strVal != null && strVal.startsWith("#")) {
            val normalized = ArgbColorUtil.normalizeToArgbHex(strVal, fallbackAlpha, fallbackHex)
            val parsedAlpha = if (normalized.length == 9) {
                (normalized.substring(1, 3).toIntOrNull(16) ?: 130) / 255f
            } else {
                fallbackAlpha
            }
            return normalized to if (parsedAlpha > 0f) parsedAlpha else fallbackAlpha
        }
        return fallbackHex to fallbackAlpha
    }

    private class DynamicExprParser(private val src: String) {
        private var pos = 0

        fun parseExpr(): Float {
            var v = parseTerm()
            while (pos < src.length && (src[pos] == '+' || src[pos] == '-')) {
                val op = src[pos++]
                val rhs = parseTerm()
                v = if (op == '+') v + rhs else v - rhs
            }
            return v
        }

        private fun parseTerm(): Float {
            var v = parseFactor()
            while (pos < src.length && (src[pos] == '*' || src[pos] == '/')) {
                val op = src[pos++]
                val rhs = parseFactor()
                v = if (op == '*') v * rhs else if (rhs == 0f) 0f else v / rhs
            }
            return v
        }

        private fun parseFactor(): Float {
            if (pos >= src.length) return 0f
            return when (src[pos]) {
                '+' -> {
                    pos++
                    parseFactor()
                }
                '-' -> {
                    pos++
                    -parseFactor()
                }
                '(' -> {
                    pos++
                    val inner = parseExpr()
                    if (pos < src.length && src[pos] == ')') pos++
                    inner
                }
                else -> {
                    val start = pos
                    while (pos < src.length && (src[pos].isDigit() || src[pos] == '.')) {
                        pos++
                    }
                    if (start == pos) 0f else src.substring(start, pos).toFloatOrNull() ?: 0f
                }
            }
        }
    }

    fun evaluateDynamicExpression(
        expr: String,
        screenW: Float,
        screenH: Float,
        btnW: Float,
        btnH: Float,
        scaleFactor: Float = 1f
    ): Float {
        if (expr.isBlank()) return 0f
        val substituted = expr
            .replace("\${screen_width}", screenW.toString())
            .replace("\${screen_height}", screenH.toString())
            .replace("\${width}", btnW.toString())
            .replace("\${height}", btnH.toString())
            .replace("\${margin}", "4")
            .replace("\${preferred_scale}", scaleFactor.toString())
            .replace("\\s+".toRegex(), "")

        return DynamicExprParser(substituted).parseExpr().takeIf { it.isFinite() } ?: 0f
    }
}
