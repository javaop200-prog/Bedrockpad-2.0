package com.bedrockpad.overlay.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.RectF
import android.os.Build
import android.os.IBinder
import android.util.SparseArray
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.bedrockpad.overlay.MainActivity
import com.bedrockpad.overlay.data.ProfileRepository
import com.bedrockpad.overlay.input.InputInjector
import com.bedrockpad.overlay.model.ActionType
import com.bedrockpad.overlay.model.ControlButtonData
import com.bedrockpad.overlay.model.ControlProfile
import com.bedrockpad.overlay.model.GlobalSettings
import com.bedrockpad.overlay.model.MacroStepAction
import com.bedrockpad.overlay.model.TriggerMode
import com.bedrockpad.overlay.ui.theme.BedrockPadTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.hypot
import kotlin.math.roundToInt

class OverlayForegroundService : LifecycleService(), SavedStateRegistryOwner {

    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    private lateinit var windowManager: WindowManager
    private lateinit var repository: ProfileRepository
    private lateinit var injector: InputInjector
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var overlayRootView: ComposeView? = null
    private var menuChipView: ComposeView? = null

    private var profilesState by mutableStateOf<List<ControlProfile>>(emptyList())
    private var activeProfileState by mutableStateOf<ControlProfile?>(null)
    private var settingsState by mutableStateOf(GlobalSettings())

    private var isEditMode by mutableStateOf(false)
    private var isHudVisible by mutableStateOf(true)
    private var isVirtualCursorEnabled by mutableStateOf(false)
    private var selectedButtonId by mutableStateOf<String?>(null)
    private var menuExpanded by mutableStateOf(false)
    private var virtualCursorPos by mutableStateOf(Offset(640f, 360f))

    // Active multi-touch pressed state keyed by button ID
    private val activePressedIds = mutableStateMapOf<String, Boolean>()
    private val toggleLatchedIds = mutableStateMapOf<String, Boolean>()
    private val activeMacroJobs = mutableMapOf<String, Job>()
    private val joystickOffsets = mutableStateMapOf<String, Offset>()
    private val joystickWasdStates = mutableStateMapOf<String, WasdDirectionState>()

    private data class WasdDirectionState(
        val w: Boolean = false,
        val a: Boolean = false,
        val s: Boolean = false,
        val d: Boolean = false
    )

    override fun onCreate() {
        savedStateRegistryController.performAttach()
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        repository = ProfileRepository(applicationContext)
        injector = InputInjector(applicationContext)

        startForeground(NOTIFICATION_ID, buildNotification())
        attachOverlayWindows()

        serviceScope.launch {
            repository.settingsFlow.collectLatest { settingsState = it }
        }
        serviceScope.launch {
            repository.profilesFlow.collectLatest { list ->
                profilesState = list
                val activeId = activeProfileState?.id
                activeProfileState = list.find { it.id == activeId } ?: list.firstOrNull()
            }
        }
        serviceScope.launch {
            repository.activeProfileIdFlow.collectLatest { id ->
                profilesState.find { it.id == id }?.let { activeProfileState = it }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (intent?.action == ACTION_STOP) {
            stopSelf()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        releaseAllActiveKeys()
        overlayRootView?.let { runCatching { windowManager.removeView(it) } }
        menuChipView?.let { runCatching { windowManager.removeView(it) } }
        serviceScope.cancel()
    }

    override fun onBind(intent: Intent): IBinder? {
        return super.onBind(intent)
    }

    private fun attachOverlayWindows() {
        // Keep overlay non-focusable & touch-modal-free so soft on-screen keyboards (IME)
        // and Minecraft retain focus while overlay buttons stay interactive above them.
        val hudParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        val hudView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@OverlayForegroundService)
            setViewTreeSavedStateRegistryOwner(this@OverlayForegroundService)
            setContent {
                BedrockPadTheme {
                    OverlayHudSurface()
                }
            }
        }
        overlayRootView = hudView
        windowManager.addView(hudView, hudParams)

        val menuParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 18
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        val menuView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@OverlayForegroundService)
            setViewTreeSavedStateRegistryOwner(this@OverlayForegroundService)
            setContent {
                BedrockPadTheme {
                    FloatingControlMenu()
                }
            }
        }
        menuChipView = menuView
        windowManager.addView(menuView, menuParams)
    }

    @Composable
    private fun FloatingControlMenu() {
        Surface(
            color = ComposeColor(0xCC22252A),
            shape = RoundedCornerShape(8.dp),
            tonalElevation = 2.dp,
            modifier = Modifier.border(1.dp, ComposeColor(0x38FFFFFF), RoundedCornerShape(8.dp))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                IconButton(
                    onClick = { isEditMode = !isEditMode },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = if (isEditMode) Icons.Default.Lock else Icons.Default.Edit,
                        contentDescription = if (isEditMode) "Lock Controls" else "Edit Controls",
                        tint = if (isEditMode) ComposeColor(0xFF38BDF8) else ComposeColor.White
                    )
                }
                IconButton(
                    onClick = { isHudVisible = !isHudVisible },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = if (isHudVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        contentDescription = "Toggle HUD",
                        tint = ComposeColor.White
                    )
                }
                IconButton(
                    onClick = { isVirtualCursorEnabled = !isVirtualCursorEnabled },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Mouse,
                        contentDescription = "Toggle Virtual Mouse",
                        tint = if (isVirtualCursorEnabled) ComposeColor(0xFF38BDF8) else ComposeColor.White
                    )
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = !menuExpanded },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Context Menu & Profiles",
                            tint = ComposeColor.White
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        profilesState.forEach { profile ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (profile.id == activeProfileState?.id) "● ${profile.name}" else profile.name
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    releaseAllActiveKeys()
                                    serviceScope.launch { repository.setActiveProfileId(profile.id) }
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Open Dashboard") },
                            onClick = {
                                menuExpanded = false
                                val intent = Intent(this@OverlayForegroundService, MainActivity::class.java).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                startActivity(intent)
                            }
                        )
                    }
                }
                IconButton(
                    onClick = { stopSelf() },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Stop Overlay",
                        tint = ComposeColor(0xFFF87171)
                    )
                }
            }
        }
    }

    @Composable
    private fun OverlayHudSurface() {
        val profile = activeProfileState ?: return
        if (!isHudVisible && !isEditMode) return

        val density = LocalDensity.current
        val displayMetrics = resources.displayMetrics
        val screenW = displayMetrics.widthPixels.toFloat()
        val screenH = displayMetrics.heightPixels.toFloat()

        Box(modifier = Modifier.fillMaxSize()) {
            // Optional grid lines in Edit Mode
            if (isEditMode && settingsState.gridSnapEnabled) {
                val gridPx = with(density) { settingsState.gridSizeDp.dp.toPx() }
                Canvas(modifier = Modifier.fillMaxSize()) {
                    var x = 0f
                    while (x < size.width) {
                        drawLine(ComposeColor(0x22FFFFFF), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                        x += gridPx
                    }
                    var y = 0f
                    while (y < size.height) {
                        drawLine(ComposeColor(0x22FFFFFF), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                        y += gridPx
                    }
                }
            }

            // Virtual Mouse Cursor Layer (for Inventory / Chests / Crafting)
            if (isVirtualCursorEnabled && !isEditMode) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(settingsState.virtualCursorSpeed, settingsState.cameraSensitivity) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                val mult = settingsState.virtualCursorSpeed * settingsState.cameraSensitivity
                                val dx = dragAmount.x * mult * settingsState.axisMultiplierX
                                val dy = dragAmount.y * mult * settingsState.axisMultiplierY
                                val nextX = (virtualCursorPos.x + dx).coerceIn(0f, screenW)
                                val nextY = (virtualCursorPos.y + dy).coerceIn(0f, screenH)
                                virtualCursorPos = Offset(nextX, nextY)
                                injector.dispatchMouseMove(dx, dy, nextX, nextY, settingsState.preferShizuku)
                            }
                        }
                ) {
                    val cursorSize = settingsState.virtualCursorSizeDp.dp
                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    (virtualCursorPos.x - 6f).roundToInt(),
                                    (virtualCursorPos.y - 6f).roundToInt()
                                )
                            }
                            .size(cursorSize)
                            .clip(CircleShape)
                            .background(ComposeColor(0xCCF8FAFC))
                            .border(2.dp, ComposeColor(0xFF0F172A), CircleShape)
                    )
                }
            }

            // Play Mode Multi-Touch & Swipeable Button Router
            if (!isEditMode) {
                PlayModeTouchCanvas(
                    buttons = profile.buttons,
                    screenW = screenW,
                    screenH = screenH
                )
            }

            // Render every virtual button & joystick
            profile.buttons.forEach { btn ->
                val wPx = with(density) { btn.widthDp.dp.toPx() }
                val hPx = with(density) { btn.heightDp.dp.toPx() }
                val xPx = btn.xFraction * screenW
                val yPx = btn.yFraction * screenH
                val isPressed = activePressedIds[btn.id] == true || toggleLatchedIds[btn.id] == true
                val isSelected = isEditMode && selectedButtonId == btn.id

                val parsedBg = runCatching { ComposeColor(Color.parseColor(btn.bgColorHex)) }
                    .getOrDefault(ComposeColor(0xFF22252A))
                val parsedStroke = runCatching { ComposeColor(Color.parseColor(btn.strokeColorHex)) }
                    .getOrDefault(ComposeColor(0xFF525866))
                val isJoystick = btn.actionType == ActionType.JOYSTICK
                val shape = if (isJoystick) CircleShape else RoundedCornerShape(btn.cornerRadiusDp.dp)

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .offset { IntOffset(xPx.roundToInt(), yPx.roundToInt()) }
                        .size(btn.widthDp.dp, btn.heightDp.dp)
                        .clip(shape)
                        .background(
                            if (isPressed && !isJoystick) ComposeColor.White.copy(alpha = 0.28f)
                            else parsedBg.copy(alpha = btn.bgOpacity)
                        )
                        .border(
                            width = if (isSelected) 2.dp else btn.strokeWidthDp.dp,
                            color = if (isSelected) ComposeColor(0xFF38BDF8) else parsedStroke.copy(alpha = 0.55f),
                            shape = shape
                        )
                        .then(
                            if (isEditMode) {
                                Modifier.pointerInput(btn.id, settingsState.gridSnapEnabled, settingsState.gridSizeDp) {
                                    detectDragGestures(
                                        onDragStart = { selectedButtonId = btn.id },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            val rawX = (btn.xFraction * screenW + dragAmount.x)
                                                .coerceIn(0f, screenW - wPx)
                                            val rawY = (btn.yFraction * screenH + dragAmount.y)
                                                .coerceIn(0f, screenH - hPx)
                                            val gridPx = with(density) { settingsState.gridSizeDp.dp.toPx() }
                                            val snappedX = if (settingsState.gridSnapEnabled && gridPx > 1f) {
                                                (rawX / gridPx).roundToInt() * gridPx
                                            } else rawX
                                            val snappedY = if (settingsState.gridSnapEnabled && gridPx > 1f) {
                                                (rawY / gridPx).roundToInt() * gridPx
                                            } else rawY

                                            updateButtonInActiveProfile(btn.id) {
                                                it.copy(
                                                    xFraction = snappedX / screenW,
                                                    yFraction = snappedY / screenH
                                                )
                                            }
                                        }
                                    )
                                }
                            } else Modifier
                        )
                ) {
                    if (isJoystick) {
                        val knobOffset = joystickOffsets[btn.id] ?: Offset.Zero
                        val knobDiameter = (minOf(btn.widthDp, btn.heightDp) * 0.36f).dp
                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        knobOffset.x.roundToInt(),
                                        knobOffset.y.roundToInt()
                                    )
                                }
                                .size(knobDiameter)
                                .clip(CircleShape)
                                .background(ComposeColor(0xE0D1D5DB))
                        )
                    } else {
                        val displayLabel = if (btn.actionType == ActionType.SPECIAL_CURSOR && btn.label.equals("Mouse", ignoreCase = true)) {
                            if (isVirtualCursorEnabled) "Mouse ON" else "Mouse OFF"
                        } else {
                            btn.label
                        }
                        Text(
                            text = displayLabel,
                            color = ComposeColor.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Edit Mode Floating Inspector Panel
            if (isEditMode) {
                val selected = profile.buttons.find { it.id == selectedButtonId }
                if (selected != null) {
                    EditInspectorCard(
                        button = selected,
                        onUpdate = { updated -> updateButtonInActiveProfile(selected.id) { updated } },
                        onDismiss = { selectedButtonId = null },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 16.dp)
                    )
                }
            }
        }
    }

    private class TouchRouterState(
        var buttons: List<ControlButtonData>,
        var screenW: Float,
        var screenH: Float,
        var swipeThresholdPx: Float,
        var densityScale: Float
    )

    @Composable
    private fun PlayModeTouchCanvas(
        buttons: List<ControlButtonData>,
        screenW: Float,
        screenH: Float
    ) {
        val density = LocalDensity.current
        val swipeThresholdPx = with(density) { settingsState.swipeThresholdDp.dp.toPx() }
        val pointerMap = remember { SparseArray<PointerTrack>() }
        val routerState = remember {
            TouchRouterState(buttons, screenW, screenH, swipeThresholdPx, density.density)
        }
        routerState.buttons = buttons
        routerState.screenW = screenW
        routerState.screenH = screenH
        routerState.swipeThresholdPx = swipeThresholdPx
        routerState.densityScale = density.density

        androidx.compose.ui.viewinterop.AndroidView(
            modifier = Modifier.fillMaxSize(),
            update = {
                routerState.buttons = buttons
                routerState.screenW = screenW
                routerState.screenH = screenH
                routerState.swipeThresholdPx = swipeThresholdPx
                routerState.densityScale = density.density
            },
            factory = { ctx ->
                object : FrameLayout(ctx) {
                    override fun onTouchEvent(event: MotionEvent): Boolean {
                        val liveButtons = routerState.buttons
                        val liveW = routerState.screenW
                        val liveH = routerState.screenH
                        val liveThreshold = routerState.swipeThresholdPx
                        val liveDensity = routerState.densityScale

                        val actionMasked = event.actionMasked
                        val actionIndex = event.actionIndex
                        val pointerId = event.getPointerId(actionIndex)

                        when (actionMasked) {
                            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                                val x = event.getX(actionIndex)
                                val y = event.getY(actionIndex)
                                val hit = hitTestButton(liveButtons, x, y, liveW, liveH, liveDensity)
                                if (hit != null) {
                                    val isStick = hit.actionType == ActionType.JOYSTICK
                                    pointerMap.put(
                                        pointerId,
                                        PointerTrack(x, y, hit.id, false, isStick, hit.swipeable)
                                    )
                                    if (isStick) {
                                        updateJoystickMotion(hit, x, y, liveW, liveH, liveDensity)
                                    } else {
                                        triggerButtonDown(hit)
                                    }
                                    return true
                                }
                                return false
                            }
                            MotionEvent.ACTION_MOVE -> {
                                for (i in 0 until event.pointerCount) {
                                    val pid = event.getPointerId(i)
                                    val track = pointerMap.get(pid) ?: continue
                                    val x = event.getX(i)
                                    val y = event.getY(i)
                                    val currentBtn = track.activeButtonId?.let { id ->
                                        liveButtons.find { it.id == id }
                                    }
                                    if (track.isJoystick && currentBtn != null) {
                                        updateJoystickMotion(currentBtn, x, y, liveW, liveH, liveDensity)
                                        continue
                                    }
                                    val dist = hypot(x - track.startX, y - track.startY)
                                    if (dist >= liveThreshold) {
                                        track.hasSwiped = true
                                    }
                                    if (!track.hasSwiped) continue

                                    val nextHit = hitTestButton(liveButtons, x, y, liveW, liveH, liveDensity)
                                    if (nextHit == null) {
                                        if (currentBtn != null && (currentBtn.swipeable || track.swipeChainActive)) {
                                            if (currentBtn.triggerMode == TriggerMode.MOMENTARY) {
                                                triggerButtonUp(currentBtn)
                                            }
                                            track.activeButtonId = null
                                        }
                                        continue
                                    }

                                    if (nextHit.id != track.activeButtonId &&
                                        nextHit.actionType != ActionType.JOYSTICK &&
                                        (track.swipeChainActive || currentBtn?.swipeable == true || nextHit.swipeable)
                                    ) {
                                        if (currentBtn != null && currentBtn.triggerMode == TriggerMode.MOMENTARY) {
                                            triggerButtonUp(currentBtn)
                                        }
                                        triggerButtonDown(nextHit)
                                        track.activeButtonId = nextHit.id
                                    }
                                }
                                return true
                            }
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                                val track = pointerMap.get(pointerId)
                                if (track != null) {
                                    val activeBtn = track.activeButtonId?.let { id ->
                                        liveButtons.find { it.id == id }
                                    }
                                    if (track.isJoystick && activeBtn != null) {
                                        releaseJoystick(activeBtn.id)
                                    } else if (activeBtn != null && activeBtn.triggerMode == TriggerMode.MOMENTARY) {
                                        triggerButtonUp(activeBtn)
                                    }
                                    pointerMap.remove(pointerId)
                                    return true
                                }
                                return false
                            }
                        }
                        return super.onTouchEvent(event)
                    }
                }
            }
        )
    }

    private data class PointerTrack(
        val startX: Float,
        val startY: Float,
        var activeButtonId: String?,
        var hasSwiped: Boolean,
        val isJoystick: Boolean = false,
        val swipeChainActive: Boolean = false
    )

    private fun updateJoystickMotion(
        btn: ControlButtonData,
        pointerX: Float,
        pointerY: Float,
        screenW: Float,
        screenH: Float,
        densityScale: Float
    ) {
        val left = btn.xFraction * screenW
        val top = btn.yFraction * screenH
        val widthPx = btn.widthDp * densityScale
        val heightPx = btn.heightDp * densityScale
        val centerX = left + widthPx / 2f
        val centerY = top + heightPx / 2f
        val maxRadius = (minOf(widthPx, heightPx) / 2f) * 0.65f
        val rawDx = pointerX - centerX
        val rawDy = pointerY - centerY
        val distance = hypot(rawDx, rawDy)
        val clampedScale = if (distance > maxRadius && distance > 0f) maxRadius / distance else 1f
        val knobX = rawDx * clampedScale
        val knobY = rawDy * clampedScale
        joystickOffsets[btn.id] = Offset(knobX, knobY)

        val normX = if (maxRadius > 0f) knobX / maxRadius else 0f
        val normY = if (maxRadius > 0f) knobY / maxRadius else 0f
        val deadzone = 0.25f
        val next = WasdDirectionState(
            w = normY <= -deadzone,
            a = normX <= -deadzone,
            s = normY >= deadzone,
            d = normX >= deadzone
        )
        applyJoystickWasdDiff(btn.id, next)
    }

    private fun applyJoystickWasdDiff(buttonId: String, next: WasdDirectionState) {
        val prev = joystickWasdStates[buttonId] ?: WasdDirectionState()
        if (prev.w != next.w) injector.dispatchKey(KeyEvent.KEYCODE_W, next.w, settingsState.preferShizuku)
        if (prev.a != next.a) injector.dispatchKey(KeyEvent.KEYCODE_A, next.a, settingsState.preferShizuku)
        if (prev.s != next.s) injector.dispatchKey(KeyEvent.KEYCODE_S, next.s, settingsState.preferShizuku)
        if (prev.d != next.d) injector.dispatchKey(KeyEvent.KEYCODE_D, next.d, settingsState.preferShizuku)
        joystickWasdStates[buttonId] = next
    }

    private fun releaseJoystick(buttonId: String) {
        joystickOffsets.remove(buttonId)
        applyJoystickWasdDiff(buttonId, WasdDirectionState())
        joystickWasdStates.remove(buttonId)
    }

    private fun hitTestButton(
        buttons: List<ControlButtonData>,
        x: Float,
        y: Float,
        screenW: Float,
        screenH: Float,
        densityScale: Float
    ): ControlButtonData? {
        for (i in buttons.indices.reversed()) {
            val btn = buttons[i]
            val left = btn.xFraction * screenW
            val top = btn.yFraction * screenH
            val right = left + btn.widthDp * densityScale
            val bottom = top + btn.heightDp * densityScale
            if (RectF(left, top, right, bottom).contains(x, y)) {
                return btn
            }
        }
        return null
    }

    private fun triggerButtonDown(btn: ControlButtonData) {
        if (btn.actionType == ActionType.SPECIAL_CURSOR) {
            isVirtualCursorEnabled = !isVirtualCursorEnabled
            return
        }
        if (btn.triggerMode == TriggerMode.TOGGLE) {
            val currentlyLatched = toggleLatchedIds[btn.id] == true
            if (currentlyLatched) {
                toggleLatchedIds.remove(btn.id)
                dispatchButtonInput(btn, isDown = false)
            } else {
                toggleLatchedIds[btn.id] = true
                dispatchButtonInput(btn, isDown = true)
            }
            return
        }
        activePressedIds[btn.id] = true
        dispatchButtonInput(btn, isDown = true)
    }

    private fun triggerButtonUp(btn: ControlButtonData) {
        activePressedIds.remove(btn.id)
        dispatchButtonInput(btn, isDown = false)
    }

    private fun dispatchButtonInput(btn: ControlButtonData, isDown: Boolean) {
        when (btn.actionType) {
            ActionType.KEY -> injector.dispatchKey(btn.keyCode, isDown, settingsState.preferShizuku)
            ActionType.MOUSE_BUTTON -> injector.dispatchMouseButton(
                button = btn.mouseButton,
                isDown = isDown,
                screenX = virtualCursorPos.x,
                screenY = virtualCursorPos.y,
                preferShizuku = settingsState.preferShizuku
            )
            ActionType.MACRO -> {
                if (isDown) {
                    launchMacroSequence(btn)
                } else if (btn.macroLoopWhileHeld) {
                    activeMacroJobs.remove(btn.id)?.cancel()
                }
            }
            ActionType.JOYSTICK, ActionType.SPECIAL_CURSOR, ActionType.SPECIAL_MENU -> Unit
        }
    }

    private fun launchMacroSequence(btn: ControlButtonData) {
        activeMacroJobs.remove(btn.id)?.cancel()
        val job = serviceScope.launch {
            do {
                for (step in btn.macroSteps) {
                    if (!isActive) break
                    when (step.action) {
                        MacroStepAction.DOWN -> dispatchMacroTarget(step.targetType, step.keyCode, step.mouseButton, true)
                        MacroStepAction.UP -> dispatchMacroTarget(step.targetType, step.keyCode, step.mouseButton, false)
                        MacroStepAction.TAP -> {
                            dispatchMacroTarget(step.targetType, step.keyCode, step.mouseButton, true)
                            delay(step.delayMs.coerceIn(15L, 2000L))
                            dispatchMacroTarget(step.targetType, step.keyCode, step.mouseButton, false)
                        }
                        MacroStepAction.DELAY -> delay(step.delayMs.coerceIn(10L, 5000L))
                    }
                    if (step.action != MacroStepAction.TAP && step.action != MacroStepAction.DELAY && step.delayMs > 0L) {
                        delay(step.delayMs)
                    }
                }
            } while (btn.macroLoopWhileHeld && isActive && activePressedIds[btn.id] == true)
        }
        activeMacroJobs[btn.id] = job
    }

    private fun dispatchMacroTarget(targetType: ActionType, keyCode: Int, mouseButton: Int, isDown: Boolean) {
        when (targetType) {
            ActionType.KEY -> injector.dispatchKey(keyCode, isDown, settingsState.preferShizuku)
            ActionType.MOUSE_BUTTON -> injector.dispatchMouseButton(
                button = mouseButton,
                isDown = isDown,
                screenX = virtualCursorPos.x,
                screenY = virtualCursorPos.y,
                preferShizuku = settingsState.preferShizuku
            )
            else -> Unit
        }
    }

    private fun releaseAllActiveKeys() {
        activeMacroJobs.values.forEach { it.cancel() }
        activeMacroJobs.clear()
        val buttons = activeProfileState?.buttons.orEmpty()
        activePressedIds.keys.toList().forEach { id ->
            buttons.find { it.id == id }?.let { dispatchButtonInput(it, isDown = false) }
        }
        activePressedIds.clear()
        toggleLatchedIds.keys.toList().forEach { id ->
            buttons.find { it.id == id }?.let { dispatchButtonInput(it, isDown = false) }
        }
        toggleLatchedIds.clear()
        joystickWasdStates.keys.toList().forEach { id -> releaseJoystick(id) }
    }

    private fun cloneButtonInActiveProfile(source: ControlButtonData) {
        val current = activeProfileState ?: return
        val cloned = source.copy(
            id = UUID.randomUUID().toString(),
            name = "${source.name} Clone",
            xFraction = (source.xFraction + 0.045f).coerceAtMost(0.90f),
            yFraction = (source.yFraction + 0.045f).coerceAtMost(0.86f)
        )
        val updated = current.copy(buttons = current.buttons + cloned)
        activeProfileState = updated
        selectedButtonId = cloned.id
        serviceScope.launch { repository.updateProfile(updated) }
    }

    private fun updateButtonInActiveProfile(
        buttonId: String,
        transform: (ControlButtonData) -> ControlButtonData
    ) {
        val current = activeProfileState ?: return
        val updated = current.copy(
            buttons = current.buttons.map { if (it.id == buttonId) transform(it) else it }
        )
        activeProfileState = updated
        serviceScope.launch { repository.updateProfile(updated) }
    }

    @Composable
    private fun EditInspectorCard(
        button: ControlButtonData,
        onUpdate: (ControlButtonData) -> Unit,
        onDismiss: () -> Unit,
        modifier: Modifier = Modifier
    ) {
        var width by remember(button.id) { mutableFloatStateOf(button.widthDp) }
        var height by remember(button.id) { mutableFloatStateOf(button.heightDp) }
        var corner by remember(button.id) { mutableFloatStateOf(button.cornerRadiusDp) }
        var opacity by remember(button.id) { mutableFloatStateOf(button.bgOpacity) }

        Surface(
            color = ComposeColor(0xEE111827),
            shape = RoundedCornerShape(16.dp),
            modifier = modifier
                .width(420.dp)
                .border(1.dp, ComposeColor(0x33FFFFFF), RoundedCornerShape(16.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Editing: ${button.label} (${button.name})",
                        style = MaterialTheme.typography.titleSmall,
                        color = ComposeColor.White,
                        modifier = Modifier.weight(1f)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { cloneButtonInActiveProfile(button) },
                            colors = ButtonDefaults.buttonColors(containerColor = ComposeColor(0xFF334155))
                        ) {
                            Text("Clone")
                        }
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = ComposeColor(0xFF22C55E))
                        ) {
                            Text("Done")
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Width: ${width.roundToInt()}dp", color = ComposeColor.LightGray, fontSize = 12.sp)
                Slider(
                    value = width,
                    onValueChange = {
                        width = it
                        onUpdate(button.copy(widthDp = it))
                    },
                    valueRange = 32f..140f
                )
                Text("Height: ${height.roundToInt()}dp", color = ComposeColor.LightGray, fontSize = 12.sp)
                Slider(
                    value = height,
                    onValueChange = {
                        height = it
                        onUpdate(button.copy(heightDp = it))
                    },
                    valueRange = 32f..140f
                )
                Text("Corner Radius: ${corner.roundToInt()}dp · Opacity: ${(opacity * 100).roundToInt()}%", color = ComposeColor.LightGray, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Slider(
                        value = corner,
                        onValueChange = {
                            corner = it
                            onUpdate(button.copy(cornerRadiusDp = it))
                        },
                        valueRange = 0f..32f,
                        modifier = Modifier.weight(1f)
                    )
                    Slider(
                        value = opacity,
                        onValueChange = {
                            opacity = it
                            onUpdate(button.copy(bgOpacity = it))
                        },
                        valueRange = 0.1f..0.95f,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Swipeable Slide-to-Activate", color = ComposeColor.White, fontSize = 12.sp)
                    Switch(
                        checked = button.swipeable,
                        onCheckedChange = { onUpdate(button.copy(swipeable = it)) }
                    )
                }
            }
        }
    }

    private fun buildNotification(): Notification {
        val channelId = "bedrockpad_overlay_channel"
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "BedrockPad Overlay",
                NotificationManager.IMPORTANCE_LOW
            )
            nm.createNotificationChannel(channel)
        }

        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, OverlayForegroundService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, channelId)
            .setContentTitle("BedrockPad Overlay Active")
            .setContentText("Virtual Java-style controls running over Minecraft")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopIntent)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val NOTIFICATION_ID = 4091
        const val ACTION_STOP = "com.bedrockpad.overlay.STOP"
    }
}
