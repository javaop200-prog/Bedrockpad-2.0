package com.bedrockpad.overlay.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.RectF
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.SparseArray
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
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
import kotlinx.coroutines.CoroutineExceptionHandler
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
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class OverlayForegroundService : LifecycleService() {

    private class OverlayViewTreeOwner : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
        private val lifecycleRegistry = LifecycleRegistry(this)
        private val savedStateController = SavedStateRegistryController.create(this)
        private val store = ViewModelStore()

        override val lifecycle: Lifecycle
            get() = lifecycleRegistry

        override val savedStateRegistry: SavedStateRegistry
            get() = savedStateController.savedStateRegistry

        override val viewModelStore: ViewModelStore
            get() = store

        fun attachAndResume() {
            savedStateController.performAttach()
            savedStateController.performRestore(null)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }

        fun destroy() {
            runCatching {
                lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
                lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
                lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            }
            store.clear()
        }
    }

    private data class AttachedComposeWindow(
        val view: View,
        val owner: OverlayViewTreeOwner,
        val params: WindowManager.LayoutParams
    )

    private data class TouchClusterWindow(
        val leftPx: Float,
        val topPx: Float,
        val rightPx: Float,
        val bottomPx: Float,
        val buttons: List<ControlButtonData>
    )

    private lateinit var windowManager: WindowManager
    private lateinit var repository: ProfileRepository
    private lateinit var injector: InputInjector

    private val scopeExceptionHandler = CoroutineExceptionHandler { _, _ -> }
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + scopeExceptionHandler)

    private val playClusterWindows = mutableListOf<AttachedComposeWindow>()
    private var editorOverlayWindow: AttachedComposeWindow? = null
    private var cursorPointerWindow: AttachedComposeWindow? = null
    private var cursorTrackpadWindow: AttachedComposeWindow? = null
    private var menuChipWindow: AttachedComposeWindow? = null

    private var profilesState by mutableStateOf<List<ControlProfile>>(emptyList())
    private var activeProfileState by mutableStateOf<ControlProfile?>(null)
    private var settingsState by mutableStateOf(GlobalSettings())

    private var screenSizeState by mutableStateOf(1280f to 720f)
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
    private var lastPlayLayoutSignature: String? = null
    private var saveProfileJob: Job? = null

    private data class WasdDirectionState(
        val w: Boolean = false,
        val a: Boolean = false,
        val s: Boolean = false,
        val d: Boolean = false
    )

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        repository = ProfileRepository(applicationContext)
        injector = InputInjector(applicationContext)

        startForeground(NOTIFICATION_ID, buildNotification())
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        screenSizeState = currentScreenSize()
        virtualCursorPos = Offset(screenSizeState.first * 0.5f, screenSizeState.second * 0.5f)
        attachMenuChipWindow()

        serviceScope.launch {
            repository.settingsFlow.collectLatest { next ->
                settingsState = next
            }
        }
        serviceScope.launch {
            repository.profilesFlow.collectLatest { list ->
                profilesState = list
                val activeId = activeProfileState?.id
                activeProfileState = list.find { it.id == activeId } ?: list.firstOrNull()
                syncOverlayModeWindows()
            }
        }
        serviceScope.launch {
            repository.activeProfileIdFlow.collectLatest { id ->
                profilesState.find { it.id == id }?.let {
                    activeProfileState = it
                    syncOverlayModeWindows()
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        screenSizeState = currentScreenSize()
        if (menuChipWindow == null) {
            attachMenuChipWindow()
        }
        syncOverlayModeWindows()
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val updatedSize = currentScreenSize()
        if (updatedSize != screenSizeState) {
            screenSizeState = updatedSize
            virtualCursorPos = Offset(
                virtualCursorPos.x.coerceIn(0f, updatedSize.first),
                virtualCursorPos.y.coerceIn(0f, updatedSize.second)
            )
            syncOverlayModeWindows()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        saveProfileJob?.cancel()
        releaseAllActiveKeys()
        detachAllWindows()
        serviceScope.cancel()
    }

    override fun onBind(intent: Intent): IBinder? {
        return super.onBind(intent)
    }

    private fun currentScreenSize(): Pair<Float, Float> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            max(1, bounds.width()).toFloat() to max(1, bounds.height()).toFloat()
        } else {
            val pt = Point()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealSize(pt)
            max(1, pt.x).toFloat() to max(1, pt.y).toFloat()
        }
    }

    private fun attachMenuChipWindow() {
        menuChipWindow?.let { detachWindow(it) }
        menuChipWindow = null

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_SPLIT_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 18
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        val owner = OverlayViewTreeOwner().apply { attachAndResume() }
        val menuView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setContent {
                BedrockPadTheme {
                    FloatingControlMenu()
                }
            }
        }
        val added = runCatching { windowManager.addView(menuView, params) }.isSuccess
        if (added) {
            menuChipWindow = AttachedComposeWindow(menuView, owner, params)
        } else {
            owner.destroy()
        }
    }

    private fun bringMenuToFront() {
        attachMenuChipWindow()
    }

    private fun syncOverlayModeWindows() {
        if (!Settings.canDrawOverlays(this)) return
        val profile = activeProfileState

        if (isEditMode) {
            detachPlayClusterWindows()
            detachVirtualCursorWindows()
            if (editorOverlayWindow == null && profile != null) {
                attachEditorOverlayWindow()
                bringMenuToFront()
            }
            return
        }

        detachEditorOverlayWindow()

        if (!isHudVisible || profile == null) {
            detachPlayClusterWindows()
            detachVirtualCursorWindows()
            return
        }

        rebuildPlayClusterWindows(profile)
        syncVirtualCursorWindows()
    }

    private fun attachEditorOverlayWindow() {
        detachEditorOverlayWindow()
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        val owner = OverlayViewTreeOwner().apply { attachAndResume() }
        val editorView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setContent {
                BedrockPadTheme {
                    EditModeOverlaySurface()
                }
            }
        }
        val added = runCatching { windowManager.addView(editorView, params) }.isSuccess
        if (added) {
            editorOverlayWindow = AttachedComposeWindow(editorView, owner, params)
        } else {
            owner.destroy()
        }
    }

    private fun rebuildPlayClusterWindows(profile: ControlProfile) {
        val (screenW, screenH) = screenSizeState
        val densityScale = resources.displayMetrics.density
        val signature = buildString {
            append(profile.id).append('|')
            append(screenW.roundToInt()).append('x').append(screenH.roundToInt()).append('|')
            profile.buttons.forEach {
                append(it.id).append(':')
                append(it.xFraction).append(',').append(it.yFraction).append(',')
                append(it.widthDp).append(',').append(it.heightDp).append(',')
                append(it.swipeable).append(',')
                append(it.actionType).append(';')
            }
        }
        if (signature == lastPlayLayoutSignature && playClusterWindows.isNotEmpty()) {
            return
        }

        detachPlayClusterWindows()
        lastPlayLayoutSignature = signature
        val clusters = computeTouchClusters(profile.buttons, screenW, screenH, densityScale)

        clusters.forEach { cluster ->
            val leftInt = cluster.leftPx.coerceIn(0f, max(0f, screenW - 1f)).roundToInt()
            val topInt = cluster.topPx.coerceIn(0f, max(0f, screenH - 1f)).roundToInt()
            val leftPx = leftInt.toFloat()
            val topPx = topInt.toFloat()
            val widthPx = max(1, (cluster.rightPx - leftPx).roundToInt())
            val heightPx = max(1, (cluster.bottomPx - topPx).roundToInt())

            val params = WindowManager.LayoutParams(
                widthPx,
                heightPx,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_SPLIT_TOUCH,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = leftInt
                y = topInt
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }

            val owner = OverlayViewTreeOwner().apply { attachAndResume() }
            val composeView = ComposeView(this).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
                setViewTreeLifecycleOwner(owner)
                setViewTreeSavedStateRegistryOwner(owner)
                setViewTreeViewModelStoreOwner(owner)
                setContent {
                    BedrockPadTheme {
                        PlayClusterButtonsLayer(
                            buttons = cluster.buttons,
                            clusterLeftPx = leftPx,
                            clusterTopPx = topPx,
                            screenW = screenW,
                            screenH = screenH
                        )
                    }
                }
            }

            val touchOverlay = ClusterTouchOverlayView(
                context = this,
                clusterButtons = cluster.buttons,
                clusterLeftPx = leftPx,
                clusterTopPx = topPx,
                screenW = screenW,
                screenH = screenH,
                densityScale = densityScale
            )

            val container = FrameLayout(this).apply {
                addView(
                    composeView,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )
                addView(
                    touchOverlay,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )
            }

            val added = runCatching { windowManager.addView(container, params) }.isSuccess
            if (added) {
                playClusterWindows.add(AttachedComposeWindow(container, owner, params))
            } else {
                owner.destroy()
            }
        }
        bringMenuToFront()
    }

    private fun syncVirtualCursorWindows() {
        if (!isVirtualCursorEnabled || isEditMode || !isHudVisible) {
            detachVirtualCursorWindows()
            return
        }

        if (cursorPointerWindow == null) {
            val sizePx = (settingsState.virtualCursorSizeDp * resources.displayMetrics.density)
                .roundToInt()
                .coerceAtLeast(16)
            val pointerParams = WindowManager.LayoutParams(
                sizePx,
                sizePx,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = (virtualCursorPos.x - sizePx / 2f).roundToInt()
                y = (virtualCursorPos.y - sizePx / 2f).roundToInt()
            }
            val owner = OverlayViewTreeOwner().apply { attachAndResume() }
            val pointerView = ComposeView(this).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
                setViewTreeLifecycleOwner(owner)
                setViewTreeSavedStateRegistryOwner(owner)
                setViewTreeViewModelStoreOwner(owner)
                setContent {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(ComposeColor(0xD8F8FAFC))
                            .border(2.dp, ComposeColor(0xFF0F172A), CircleShape)
                    )
                }
            }
            if (runCatching { windowManager.addView(pointerView, pointerParams) }.isSuccess) {
                cursorPointerWindow = AttachedComposeWindow(pointerView, owner, pointerParams)
            } else {
                owner.destroy()
            }
        }

        if (cursorTrackpadWindow == null) {
            val (screenW, screenH) = screenSizeState
            val density = resources.displayMetrics.density
            val padW = (176f * density).roundToInt()
            val padH = (120f * density).roundToInt()
            val padParams = WindowManager.LayoutParams(
                padW,
                padH,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_SPLIT_TOUCH,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = (screenW - padW - 24f * density).roundToInt().coerceAtLeast(0)
                y = (screenH - padH - 72f * density).roundToInt().coerceAtLeast(0)
            }
            val owner = OverlayViewTreeOwner().apply { attachAndResume() }
            val padView = ComposeView(this).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
                setViewTreeLifecycleOwner(owner)
                setViewTreeSavedStateRegistryOwner(owner)
                setViewTreeViewModelStoreOwner(owner)
                setContent {
                    BedrockPadTheme {
                        Surface(
                            color = ComposeColor(0x8822252A),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .border(1.dp, ComposeColor(0x55FFFFFF), RoundedCornerShape(10.dp))
                                .pointerInput(settingsState.virtualCursorSpeed, settingsState.cameraSensitivity) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        val (w, h) = screenSizeState
                                        val mult = settingsState.virtualCursorSpeed * settingsState.cameraSensitivity
                                        val dx = dragAmount.x * mult * settingsState.axisMultiplierX
                                        val dy = dragAmount.y * mult * settingsState.axisMultiplierY
                                        val nextX = (virtualCursorPos.x + dx).coerceIn(0f, w)
                                        val nextY = (virtualCursorPos.y + dy).coerceIn(0f, h)
                                        virtualCursorPos = Offset(nextX, nextY)
                                        updateCursorPointerLayout(nextX, nextY)
                                        injector.dispatchMouseMove(dx, dy, nextX, nextY, settingsState.preferShizuku)
                                    }
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Text(
                                    text = "Cursor Trackpad",
                                    color = ComposeColor.White.copy(alpha = 0.8f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
            if (runCatching { windowManager.addView(padView, padParams) }.isSuccess) {
                cursorTrackpadWindow = AttachedComposeWindow(padView, owner, padParams)
            } else {
                owner.destroy()
            }
        }
    }

    private fun updateCursorPointerLayout(absX: Float, absY: Float) {
        val win = cursorPointerWindow ?: return
        val halfW = win.params.width / 2f
        val halfH = win.params.height / 2f
        win.params.x = (absX - halfW).roundToInt()
        win.params.y = (absY - halfH).roundToInt()
        runCatching { windowManager.updateViewLayout(win.view, win.params) }
    }

    private fun detachWindow(entry: AttachedComposeWindow) {
        runCatching { windowManager.removeView(entry.view) }
        entry.owner.destroy()
    }

    private fun detachPlayClusterWindows() {
        lastPlayLayoutSignature = null
        playClusterWindows.forEach { detachWindow(it) }
        playClusterWindows.clear()
    }

    private fun detachEditorOverlayWindow() {
        editorOverlayWindow?.let { detachWindow(it) }
        editorOverlayWindow = null
    }

    private fun detachVirtualCursorWindows() {
        cursorPointerWindow?.let { detachWindow(it) }
        cursorPointerWindow = null
        cursorTrackpadWindow?.let { detachWindow(it) }
        cursorTrackpadWindow = null
    }

    private fun detachAllWindows() {
        detachPlayClusterWindows()
        detachEditorOverlayWindow()
        detachVirtualCursorWindows()
        menuChipWindow?.let { detachWindow(it) }
        menuChipWindow = null
    }

    private fun computeTouchClusters(
        buttons: List<ControlButtonData>,
        screenW: Float,
        screenH: Float,
        densityScale: Float,
        adjacencyGapDp: Float = 28f
    ): List<TouchClusterWindow> {
        if (buttons.isEmpty()) return emptyList()
        val gapPx = adjacencyGapDp * densityScale

        data class RectBox(
            val btn: ControlButtonData,
            val left: Float,
            val top: Float,
            val right: Float,
            val bottom: Float
        )

        val boxes = buttons.map { btn ->
            val left = btn.xFraction * screenW
            val top = btn.yFraction * screenH
            RectBox(
                btn = btn,
                left = left,
                top = top,
                right = left + btn.widthDp * densityScale,
                bottom = top + btn.heightDp * densityScale
            )
        }

        val n = boxes.size
        val visited = BooleanArray(n)
        val clusters = mutableListOf<TouchClusterWindow>()

        fun canSwipeMerge(a: RectBox, b: RectBox): Boolean {
            if (a.btn.actionType == ActionType.JOYSTICK || b.btn.actionType == ActionType.JOYSTICK) return false
            if (!a.btn.swipeable && !b.btn.swipeable) return false
            val sameGroup = !a.btn.swipeGroup.isNullOrBlank() && a.btn.swipeGroup == b.btn.swipeGroup
            val margin = if (sameGroup) gapPx * 1.8f else gapPx
            return !(
                a.right + margin < b.left ||
                    b.right + margin < a.left ||
                    a.bottom + margin < b.top ||
                    b.bottom + margin < a.top
                )
        }

        for (i in 0 until n) {
            if (visited[i]) continue
            visited[i] = true
            val queue = ArrayDeque<Int>()
            queue.addLast(i)
            val memberIndices = mutableListOf<Int>()

            while (queue.isNotEmpty()) {
                val curr = queue.removeFirst()
                memberIndices.add(curr)
                for (j in 0 until n) {
                    if (!visited[j] && canSwipeMerge(boxes[curr], boxes[j])) {
                        visited[j] = true
                        queue.addLast(j)
                    }
                }
            }

            var leftPx = Float.POSITIVE_INFINITY
            var topPx = Float.POSITIVE_INFINITY
            var rightPx = Float.NEGATIVE_INFINITY
            var bottomPx = Float.NEGATIVE_INFINITY
            val members = mutableListOf<ControlButtonData>()

            for (idx in memberIndices) {
                val box = boxes[idx]
                leftPx = min(leftPx, box.left)
                topPx = min(topPx, box.top)
                rightPx = max(rightPx, box.right)
                bottomPx = max(bottomPx, box.bottom)
                members.add(box.btn)
            }

            clusters.add(
                TouchClusterWindow(
                    leftPx = leftPx,
                    topPx = topPx,
                    rightPx = rightPx,
                    bottomPx = bottomPx,
                    buttons = members
                )
            )
        }

        return clusters
    }

    @Composable
    private fun FloatingControlMenu() {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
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
                        onClick = {
                            menuExpanded = false
                            releaseAllActiveKeys()
                            isEditMode = !isEditMode
                            syncOverlayModeWindows()
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = if (isEditMode) Icons.Default.Lock else Icons.Default.Edit,
                            contentDescription = if (isEditMode) "Lock Controls" else "Edit Controls",
                            tint = if (isEditMode) ComposeColor(0xFF38BDF8) else ComposeColor.White
                        )
                    }
                    IconButton(
                        onClick = {
                            menuExpanded = false
                            releaseAllActiveKeys()
                            isHudVisible = !isHudVisible
                            syncOverlayModeWindows()
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = if (isHudVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            contentDescription = "Toggle HUD",
                            tint = ComposeColor.White
                        )
                    }
                    IconButton(
                        onClick = {
                            isVirtualCursorEnabled = !isVirtualCursorEnabled
                            syncVirtualCursorWindows()
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mouse,
                            contentDescription = "Toggle Virtual Mouse",
                            tint = if (isVirtualCursorEnabled) ComposeColor(0xFF38BDF8) else ComposeColor.White
                        )
                    }
                    IconButton(
                        onClick = { menuExpanded = !menuExpanded },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Context Menu & Profiles",
                            tint = if (menuExpanded) ComposeColor(0xFF22C55E) else ComposeColor.White
                        )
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

            // Inline profile & menu drawer inside the same TYPE_APPLICATION_OVERLAY window
            // (avoids PopupWindow / DropdownMenu BadTokenException inside a Service).
            AnimatedVisibility(visible = menuExpanded) {
                Surface(
                    color = ComposeColor(0xEE131720),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .widthIn(min = 190.dp, max = 240.dp)
                        .border(1.dp, ComposeColor(0x38FFFFFF), RoundedCornerShape(10.dp))
                ) {
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        profilesState.forEach { profile ->
                            val isActive = profile.id == activeProfileState?.id
                            Text(
                                text = if (isActive) "● ${profile.name}" else profile.name,
                                color = if (isActive) ComposeColor(0xFF22C55E) else ComposeColor.White,
                                fontSize = 13.sp,
                                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        menuExpanded = false
                                        releaseAllActiveKeys()
                                        serviceScope.launch { repository.setActiveProfileId(profile.id) }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                        HorizontalDivider(color = ComposeColor(0x22FFFFFF), modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            text = "Open Dashboard",
                            color = ComposeColor(0xFF38BDF8),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    menuExpanded = false
                                    val intent = Intent(this@OverlayForegroundService, MainActivity::class.java).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    runCatching { startActivity(intent) }
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun PlayClusterButtonsLayer(
        buttons: List<ControlButtonData>,
        clusterLeftPx: Float,
        clusterTopPx: Float,
        screenW: Float,
        screenH: Float
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            buttons.forEach { btn ->
                val relX = (btn.xFraction * screenW - clusterLeftPx).roundToInt()
                val relY = (btn.yFraction * screenH - clusterTopPx).roundToInt()
                val isPressed = activePressedIds[btn.id] == true || toggleLatchedIds[btn.id] == true
                RenderButtonTile(
                    btn = btn,
                    isPressed = isPressed,
                    isSelected = false,
                    modifier = Modifier.offset { IntOffset(relX, relY) }
                )
            }
        }
    }

    @Composable
    private fun EditModeOverlaySurface() {
        val profile = activeProfileState ?: return
        val density = LocalDensity.current
        val (screenW, screenH) = screenSizeState

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ComposeColor(0x44000000))
        ) {
            if (settingsState.gridSnapEnabled) {
                val gridPx = with(density) { settingsState.gridSizeDp.dp.toPx() }
                Canvas(modifier = Modifier.fillMaxSize()) {
                    var x = 0f
                    while (x < size.width) {
                        drawLine(ComposeColor(0x28FFFFFF), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                        x += gridPx
                    }
                    var y = 0f
                    while (y < size.height) {
                        drawLine(ComposeColor(0x28FFFFFF), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                        y += gridPx
                    }
                }
            }

            profile.buttons.forEach { btn ->
                val wPx = with(density) { btn.widthDp.dp.toPx() }
                val hPx = with(density) { btn.heightDp.dp.toPx() }
                val xPx = btn.xFraction * screenW
                val yPx = btn.yFraction * screenH
                val isSelected = selectedButtonId == btn.id

                RenderButtonTile(
                    btn = btn,
                    isPressed = false,
                    isSelected = isSelected,
                    modifier = Modifier
                        .offset { IntOffset(xPx.roundToInt(), yPx.roundToInt()) }
                        .pointerInput(btn.id) {
                            detectTapGestures(onTap = { selectedButtonId = btn.id })
                        }
                        .pointerInput(btn.id, settingsState.gridSnapEnabled, settingsState.gridSizeDp, screenW, screenH) {
                            detectDragGestures(
                                onDragStart = { selectedButtonId = btn.id },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val latest = activeProfileState?.buttons?.find { it.id == btn.id } ?: btn
                                    val rawX = (latest.xFraction * screenW + dragAmount.x)
                                        .coerceIn(0f, max(0f, screenW - wPx))
                                    val rawY = (latest.yFraction * screenH + dragAmount.y)
                                        .coerceIn(0f, max(0f, screenH - hPx))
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
                )
            }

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

    @Composable
    private fun RenderButtonTile(
        btn: ControlButtonData,
        isPressed: Boolean,
        isSelected: Boolean,
        modifier: Modifier = Modifier
    ) {
        val parsedBg = runCatching { ComposeColor(Color.parseColor(btn.bgColorHex)) }
            .getOrDefault(ComposeColor(0xFF22252A))
        val parsedStroke = runCatching { ComposeColor(Color.parseColor(btn.strokeColorHex)) }
            .getOrDefault(ComposeColor(0xFF525866))
        val isJoystick = btn.actionType == ActionType.JOYSTICK
        val shape = if (isJoystick) CircleShape else RoundedCornerShape(btn.cornerRadiusDp.dp)

        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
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

    private inner class ClusterTouchOverlayView(
        context: Context,
        private val clusterButtons: List<ControlButtonData>,
        private val clusterLeftPx: Float,
        private val clusterTopPx: Float,
        private val screenW: Float,
        private val screenH: Float,
        private val densityScale: Float
    ) : View(context) {
        private val pointerMap = SparseArray<PointerTrack>()

        override fun onTouchEvent(event: MotionEvent): Boolean {
            val swipeThresholdPx = settingsState.swipeThresholdDp * densityScale
            val actionMasked = event.actionMasked
            val actionIndex = event.actionIndex
            val pointerId = event.getPointerId(actionIndex)

            when (actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                    val globalX = clusterLeftPx + event.getX(actionIndex)
                    val globalY = clusterTopPx + event.getY(actionIndex)
                    val hit = hitTestButton(clusterButtons, globalX, globalY, screenW, screenH, densityScale)
                    if (hit != null) {
                        val isStick = hit.actionType == ActionType.JOYSTICK
                        pointerMap.put(
                            pointerId,
                            PointerTrack(globalX, globalY, hit.id, false, isStick, hit.swipeable)
                        )
                        if (isStick) {
                            updateJoystickMotion(hit, globalX, globalY, screenW, screenH, densityScale)
                        } else {
                            triggerButtonDown(hit)
                        }
                        return true
                    }
                    return pointerMap.size() > 0
                }
                MotionEvent.ACTION_MOVE -> {
                    for (i in 0 until event.pointerCount) {
                        val pid = event.getPointerId(i)
                        val track = pointerMap.get(pid) ?: continue
                        val globalX = clusterLeftPx + event.getX(i)
                        val globalY = clusterTopPx + event.getY(i)
                        val currentBtn = track.activeButtonId?.let { id ->
                            clusterButtons.find { it.id == id }
                        }
                        if (track.isJoystick && currentBtn != null) {
                            updateJoystickMotion(currentBtn, globalX, globalY, screenW, screenH, densityScale)
                            continue
                        }
                        val dist = hypot(globalX - track.startX, globalY - track.startY)
                        if (dist >= swipeThresholdPx) {
                            track.hasSwiped = true
                        }
                        if (!track.hasSwiped) continue

                        val nextHit = hitTestButton(clusterButtons, globalX, globalY, screenW, screenH, densityScale)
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
                    return pointerMap.size() > 0
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                    if (actionMasked == MotionEvent.ACTION_CANCEL) {
                        for (i in 0 until pointerMap.size()) {
                            val track = pointerMap.valueAt(i)
                            releaseTrack(track)
                        }
                        pointerMap.clear()
                        return true
                    }
                    val track = pointerMap.get(pointerId)
                    if (track != null) {
                        releaseTrack(track)
                        pointerMap.remove(pointerId)
                        return true
                    }
                    return false
                }
            }
            return false
        }

        private fun releaseTrack(track: PointerTrack) {
            val activeBtn = track.activeButtonId?.let { id ->
                clusterButtons.find { it.id == id }
            }
            if (track.isJoystick && activeBtn != null) {
                releaseJoystick(activeBtn.id)
            } else if (activeBtn != null && activeBtn.triggerMode == TriggerMode.MOMENTARY) {
                triggerButtonUp(activeBtn)
            }
        }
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
            syncVirtualCursorWindows()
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
            ActionType.MOUSE_BUTTON -> {
                val targetX = if (isVirtualCursorEnabled) virtualCursorPos.x else screenSizeState.first * 0.5f
                val targetY = if (isVirtualCursorEnabled) virtualCursorPos.y else screenSizeState.second * 0.5f
                injector.dispatchMouseButton(
                    button = btn.mouseButton,
                    isDown = isDown,
                    screenX = targetX,
                    screenY = targetY,
                    preferShizuku = settingsState.preferShizuku
                )
            }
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
            ActionType.MOUSE_BUTTON -> {
                val targetX = if (isVirtualCursorEnabled) virtualCursorPos.x else screenSizeState.first * 0.5f
                val targetY = if (isVirtualCursorEnabled) virtualCursorPos.y else screenSizeState.second * 0.5f
                injector.dispatchMouseButton(
                    button = mouseButton,
                    isDown = isDown,
                    screenX = targetX,
                    screenY = targetY,
                    preferShizuku = settingsState.preferShizuku
                )
            }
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
        scheduleProfileSave(updated)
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
        scheduleProfileSave(updated)
    }

    private fun scheduleProfileSave(updated: ControlProfile) {
        saveProfileJob?.cancel()
        saveProfileJob = serviceScope.launch {
            delay(200L)
            repository.updateProfile(updated)
        }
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
                .widthIn(max = 420.dp)
                .fillMaxWidth(0.92f)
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
                Text(
                    "Corner Radius: ${corner.roundToInt()}dp · Opacity: ${(opacity * 100).roundToInt()}%",
                    color = ComposeColor.LightGray,
                    fontSize = 12.sp
                )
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
