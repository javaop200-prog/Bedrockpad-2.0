package com.bedrockpad.overlay.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.SparseArray
import android.view.Display
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapHoriz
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

    private data class AttachedPlainWindow(
        val view: View,
        val params: WindowManager.LayoutParams
    )

    private data class TouchClusterWindow(
        val leftPx: Float,
        val topPx: Float,
        val rightPx: Float,
        val bottomPx: Float,
        val buttons: List<ControlButtonData>
    )

    private lateinit var overlayUiContext: Context
    private lateinit var windowManager: WindowManager
    private lateinit var repository: ProfileRepository
    private lateinit var injector: InputInjector

    private val mainHandler = Handler(Looper.getMainLooper())
    private val scopeExceptionHandler = CoroutineExceptionHandler { _, _ -> }
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + scopeExceptionHandler)

    @Volatile
    private var isServiceAlive = false

    private val playClusterWindows = mutableListOf<AttachedPlainWindow>()
    private var editorOverlayWindow: AttachedComposeWindow? = null
    private var cursorPointerWindow: AttachedPlainWindow? = null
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

    // Active multi-touch pressed state keyed by button ID - thread-safe ConcurrentHashMap to prevent Compose snapshot crashes
    private val activePressedIds = java.util.concurrent.ConcurrentHashMap<String, Boolean>()
    private val toggleLatchedIds = java.util.concurrent.ConcurrentHashMap<String, Boolean>()
    private val activeMacroJobs = java.util.concurrent.ConcurrentHashMap<String, Job>()
    private val joystickOffsets = java.util.concurrent.ConcurrentHashMap<String, Offset>()
    private val joystickWasdStates = java.util.concurrent.ConcurrentHashMap<String, WasdDirectionState>()
    private var lastPlayLayoutSignature: String? = null
    private var preferredActiveProfileId: String? = null
    private var saveProfileJob: Job? = null
    private var pendingBringMenuToFront = false
    private var displayManager: DisplayManager? = null

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            if (displayId == Display.DEFAULT_DISPLAY && isServiceAlive) {
                mainHandler.post { syncScreenDimensionsIfChanged() }
            }
        }
    }

    private data class WasdDirectionState(
        val w: Boolean = false,
        val a: Boolean = false,
        val s: Boolean = false,
        val d: Boolean = false
    )

    override fun onCreate() {
        super.onCreate()
        isServiceAlive = true
        overlayUiContext = resolveOverlayUiContext()
        displayManager = getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        windowManager = (overlayUiContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)
            ?: (getSystemService(Context.WINDOW_SERVICE) as WindowManager)
        repository = ProfileRepository(applicationContext)
        injector = InputInjector(applicationContext)

        if (!startForegroundCompat()) {
            isServiceAlive = false
            stopSelf()
            return
        }

        if (!Settings.canDrawOverlays(this)) {
            isServiceAlive = false
            stopSelf()
            return
        }

        runCatching { displayManager?.registerDisplayListener(displayListener, mainHandler) }
        screenSizeState = currentScreenSize()
        virtualCursorPos = Offset(screenSizeState.first * 0.5f, screenSizeState.second * 0.5f)
        attachMenuChipWindow()

        serviceScope.launch {
            repository.settingsFlow.collectLatest { next ->
                val swipeChanged = settingsState.swipeableEnabled != next.swipeableEnabled
                val appChanged = settingsState.activeAppPackage != next.activeAppPackage ||
                    settingsState.selectedApps != next.selectedApps
                settingsState = next
                if (swipeChanged) {
                    syncOverlayModeWindows()
                }
                if (appChanged && isServiceAlive) {
                    updateNotificationText()
                }
            }
        }
        serviceScope.launch {
            repository.profilesFlow.collectLatest { list ->
                profilesState = list
                val targetId = preferredActiveProfileId ?: activeProfileState?.id
                activeProfileState = list.find { it.id == targetId } ?: list.firstOrNull()
                syncOverlayModeWindows()
            }
        }
        serviceScope.launch {
            repository.activeProfileIdFlow.collectLatest { id ->
                preferredActiveProfileId = id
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
        if (!startForegroundCompat() || !Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        screenSizeState = currentScreenSize()
        if (menuChipWindow == null) {
            attachMenuChipWindow()
        }
        syncOverlayModeWindows()
        // Re-check bounds shortly after launching a landscape game from portrait launcher
        mainHandler.postDelayed({ syncScreenDimensionsIfChanged() }, 350L)
        mainHandler.postDelayed({ syncScreenDimensionsIfChanged() }, 900L)
        return START_NOT_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!isServiceAlive) return
        syncScreenDimensionsIfChanged()
    }

    private fun syncScreenDimensionsIfChanged() {
        if (!isServiceAlive) return
        val updatedSize = currentScreenSize()
        if (updatedSize != screenSizeState && updatedSize.first > 0f && updatedSize.second > 0f) {
            screenSizeState = updatedSize
            virtualCursorPos = Offset(
                virtualCursorPos.x.coerceIn(0f, updatedSize.first),
                virtualCursorPos.y.coerceIn(0f, updatedSize.second)
            )
            syncOverlayModeWindows()
        }
    }

    override fun onDestroy() {
        isServiceAlive = false
        runCatching { displayManager?.unregisterDisplayListener(displayListener) }
        mainHandler.removeCallbacksAndMessages(null)
        saveProfileJob?.cancel()
        releaseAllActiveKeys()
        detachAllWindows()
        injector.release()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent): IBinder? {
        return super.onBind(intent)
    }

    private fun resolveOverlayUiContext(): Context {
        val dm = getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        val displayContext = if (display != null) {
            runCatching { createDisplayContext(display) }.getOrElse { this }
        } else {
            this
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                displayContext.createWindowContext(
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    null
                )
            }.getOrElse { displayContext }
        } else {
            displayContext
        }
    }

    private fun startForegroundCompat(): Boolean {
        val notification = runCatching { buildNotification() }.getOrNull() ?: return false
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        }.getOrDefault(false)
    }

    private fun currentScreenSize(): Pair<Float, Float> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = runCatching { windowManager.currentWindowMetrics.bounds }.getOrNull()
            if (bounds != null && bounds.width() > 0 && bounds.height() > 0) {
                return bounds.width().toFloat() to bounds.height().toFloat()
            }
        }
        val dm = overlayUiContext.resources.displayMetrics
        if (dm.widthPixels > 0 && dm.heightPixels > 0) {
            return dm.widthPixels.toFloat() to dm.heightPixels.toFloat()
        }
        val pt = Point()
        @Suppress("DEPRECATION")
        runCatching { windowManager.defaultDisplay?.getRealSize(pt) }
        return max(1, pt.x).toFloat() to max(1, pt.y).toFloat()
    }

    private fun attachMenuChipWindow() {
        if (!isServiceAlive || !Settings.canDrawOverlays(this)) return
        menuChipWindow?.let { detachComposeWindow(it) }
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
            gravity = Gravity.CENTER_VERTICAL or Gravity.END
            x = 8
            y = 0
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        val owner = OverlayViewTreeOwner().apply { attachAndResume() }
        val menuView = ComposeView(overlayUiContext).apply {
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

    private fun addNewButtonToActiveProfile() {
        val current = activeProfileState ?: return
        val newId = UUID.randomUUID().toString()
        val newBtn = ControlButtonData(
            id = newId,
            name = "Button ${current.buttons.size + 1}",
            label = "K${(current.buttons.size % 9) + 1}",
            keyCode = KeyEvent.KEYCODE_SPACE,
            xFraction = 0.44f,
            yFraction = 0.40f,
            widthDp = 64f,
            heightDp = 64f,
            cornerRadiusDp = 4f,
            bgOpacity = 0.55f,
            swipeable = true
        )
        val updated = current.copy(buttons = current.buttons + newBtn)
        activeProfileState = updated
        selectedButtonId = newId
        isEditMode = true
        scheduleProfileSave(updated)
        syncOverlayModeWindows()
    }

    private fun saveAndExitEditMode() {
        activeProfileState?.let { profile ->
            scheduleProfileSave(profile)
        }
        isEditMode = false
        selectedButtonId = null
        menuExpanded = false
        syncOverlayModeWindows()
    }

    private fun scheduleBringMenuToFront() {
        if (pendingBringMenuToFront || !isServiceAlive) return
        pendingBringMenuToFront = true
        mainHandler.post {
            pendingBringMenuToFront = false
            if (isServiceAlive && Settings.canDrawOverlays(this)) {
                attachMenuChipWindow()
            }
        }
    }

    private fun syncOverlayModeWindows() {
        if (!isServiceAlive || !Settings.canDrawOverlays(this)) return
        val profile = activeProfileState

        if (isEditMode) {
            detachPlayClusterWindows()
            detachVirtualCursorWindows()
            if (editorOverlayWindow == null && profile != null) {
                attachEditorOverlayWindow()
                scheduleBringMenuToFront()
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
        val editorView = ComposeView(overlayUiContext).apply {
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
        val densityScale = overlayUiContext.resources.displayMetrics.density.coerceAtLeast(1f)
        val swipeMaster = settingsState.swipeableEnabled
        val signature = buildString {
            append(profile.id).append('|')
            append(screenW.roundToInt()).append('x').append(screenH.roundToInt()).append('|')
            append(swipeMaster).append('|')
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
        val clusters = computeTouchClusters(
            buttons = profile.buttons,
            screenW = screenW,
            screenH = screenH,
            densityScale = densityScale,
            globalSwipeableEnabled = swipeMaster
        )

        var overlapsSideMenuBall = false
        val ballZoneLeft = screenW - 76f * densityScale
        val ballZoneTop = (screenH * 0.5f) - 48f * densityScale
        val ballZoneBottom = (screenH * 0.5f) + 48f * densityScale

        clusters.forEach { cluster ->
            val rawLeft = if (cluster.leftPx.isFinite()) cluster.leftPx else 0f
            val rawTop = if (cluster.topPx.isFinite()) cluster.topPx else 0f
            val rawRight = if (cluster.rightPx.isFinite()) cluster.rightPx else (rawLeft + 48f * densityScale)
            val rawBottom = if (cluster.bottomPx.isFinite()) cluster.bottomPx else (rawTop + 48f * densityScale)

            val leftInt = rawLeft.coerceIn(0f, max(0f, screenW - 1f)).roundToInt()
            val topInt = rawTop.coerceIn(0f, max(0f, screenH - 1f)).roundToInt()
            val leftPx = leftInt.toFloat()
            val topPx = topInt.toFloat()
            val widthPx = max(1, (rawRight - leftPx).roundToInt())
            val heightPx = max(1, (rawBottom - topPx).roundToInt())

            if (leftPx + widthPx >= ballZoneLeft && topPx <= ballZoneBottom && topPx + heightPx >= ballZoneTop) {
                overlapsSideMenuBall = true
            }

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

            val clusterView = ClusterCanvasTouchView(
                context = overlayUiContext,
                clusterButtons = cluster.buttons,
                clusterLeftPx = leftPx,
                clusterTopPx = topPx,
                screenW = screenW,
                screenH = screenH,
                densityScale = densityScale
            )

            if (runCatching { windowManager.addView(clusterView, params) }.isSuccess) {
                playClusterWindows.add(AttachedPlainWindow(clusterView, params))
            }
        }
        if (menuChipWindow == null || overlapsSideMenuBall) {
            scheduleBringMenuToFront()
        }
    }

    private fun invalidatePlayClusterViews() {
        playClusterWindows.forEach { it.view.invalidate() }
    }

    private fun syncVirtualCursorWindows() {
        if (!isServiceAlive || !isVirtualCursorEnabled || isEditMode || !isHudVisible) {
            detachVirtualCursorWindows()
            return
        }

        val density = overlayUiContext.resources.displayMetrics.density.coerceAtLeast(1f)
        if (cursorPointerWindow == null) {
            val sizePx = (settingsState.virtualCursorSizeDp * density)
                .roundToInt()
                .coerceIn(16, 96)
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
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
            val pointerView = View(overlayUiContext).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(0xD8F8FAFC.toInt())
                    setStroke((2f * density).roundToInt().coerceAtLeast(1), 0xFF0F172A.toInt())
                }
            }
            if (runCatching { windowManager.addView(pointerView, pointerParams) }.isSuccess) {
                cursorPointerWindow = AttachedPlainWindow(pointerView, pointerParams)
            }
        }

        if (cursorTrackpadWindow == null) {
            val (screenW, screenH) = screenSizeState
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
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
            val owner = OverlayViewTreeOwner().apply { attachAndResume() }
            val padView = ComposeView(overlayUiContext).apply {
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

    private fun detachComposeWindow(entry: AttachedComposeWindow) {
        runCatching { windowManager.removeViewImmediate(entry.view) }
            .onFailure { runCatching { windowManager.removeView(entry.view) } }
        entry.owner.destroy()
    }

    private fun detachPlainWindow(entry: AttachedPlainWindow) {
        runCatching { windowManager.removeViewImmediate(entry.view) }
            .onFailure { runCatching { windowManager.removeView(entry.view) } }
    }

    private fun detachPlayClusterWindows() {
        lastPlayLayoutSignature = null
        playClusterWindows.forEach { detachPlainWindow(it) }
        playClusterWindows.clear()
    }

    private fun detachEditorOverlayWindow() {
        editorOverlayWindow?.let { detachComposeWindow(it) }
        editorOverlayWindow = null
    }

    private fun detachVirtualCursorWindows() {
        cursorPointerWindow?.let { detachPlainWindow(it) }
        cursorPointerWindow = null
        cursorTrackpadWindow?.let { detachComposeWindow(it) }
        cursorTrackpadWindow = null
    }

    private fun detachAllWindows() {
        detachPlayClusterWindows()
        detachEditorOverlayWindow()
        detachVirtualCursorWindows()
        menuChipWindow?.let { detachComposeWindow(it) }
        menuChipWindow = null
    }

    private fun computeTouchClusters(
        buttons: List<ControlButtonData>,
        screenW: Float,
        screenH: Float,
        densityScale: Float,
        adjacencyGapDp: Float = 28f,
        globalSwipeableEnabled: Boolean = true
    ): List<TouchClusterWindow> {
        if (buttons.isEmpty() || screenW <= 0f || screenH <= 0f) return emptyList()
        val gapPx = adjacencyGapDp * densityScale

        data class RectBox(
            val btn: ControlButtonData,
            val left: Float,
            val top: Float,
            val right: Float,
            val bottom: Float
        )

        val boxes = buttons.map { btn ->
            val xFrac = if (btn.xFraction.isFinite()) btn.xFraction.coerceIn(0f, 0.98f) else 0.5f
            val yFrac = if (btn.yFraction.isFinite()) btn.yFraction.coerceIn(0f, 0.98f) else 0.5f
            val wDp = if (btn.widthDp.isFinite()) btn.widthDp.coerceIn(24f, 220f) else 58f
            val hDp = if (btn.heightDp.isFinite()) btn.heightDp.coerceIn(24f, 220f) else 56f
            val left = xFrac * screenW
            val top = yFrac * screenH
            RectBox(
                btn = btn,
                left = left,
                top = top,
                right = left + wDp * densityScale,
                bottom = top + hDp * densityScale
            )
        }

        val n = boxes.size
        val visited = BooleanArray(n)
        val clusters = mutableListOf<TouchClusterWindow>()

        fun canSwipeMerge(a: RectBox, b: RectBox): Boolean {
            if (!globalSwipeableEnabled) return false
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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End
        ) {
            AnimatedVisibility(visible = menuExpanded && !isEditMode) {
                Surface(
                    color = ComposeColor(0xF0131720),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .widthIn(min = 210.dp, max = 260.dp)
                        .heightIn(max = 310.dp)
                        .border(1.dp, ComposeColor(0x38FFFFFF), RoundedCornerShape(12.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    menuExpanded = false
                                    releaseAllActiveKeys()
                                    isEditMode = true
                                    syncOverlayModeWindows()
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = null,
                                tint = ComposeColor(0xFF38BDF8),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Edit Controls (Move/Resize)",
                                color = ComposeColor.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    menuExpanded = false
                                    releaseAllActiveKeys()
                                    addNewButtonToActiveProfile()
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = null,
                                tint = ComposeColor(0xFF22C55E),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Add New Button",
                                color = ComposeColor.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        HorizontalDivider(color = ComposeColor(0x22FFFFFF), modifier = Modifier.padding(vertical = 4.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val nextSwipe = !settingsState.swipeableEnabled
                                    releaseAllActiveKeys()
                                    serviceScope.launch {
                                        repository.saveSettings(settingsState.copy(swipeableEnabled = nextSwipe))
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.SwapHoriz,
                                    contentDescription = null,
                                    tint = if (settingsState.swipeableEnabled) ComposeColor(0xFF22C55E) else ComposeColor(0xFF94A3B8),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Swipeable Controls",
                                    color = ComposeColor.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Text(
                                text = if (settingsState.swipeableEnabled) "ON" else "OFF",
                                color = if (settingsState.swipeableEnabled) ComposeColor(0xFF22C55E) else ComposeColor(0xFFF87171),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    isVirtualCursorEnabled = !isVirtualCursorEnabled
                                    syncVirtualCursorWindows()
                                    invalidatePlayClusterViews()
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Mouse,
                                    contentDescription = null,
                                    tint = if (isVirtualCursorEnabled) ComposeColor(0xFF38BDF8) else ComposeColor(0xFF94A3B8),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Virtual Mouse",
                                    color = ComposeColor.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Text(
                                text = if (isVirtualCursorEnabled) "ON" else "OFF",
                                color = if (isVirtualCursorEnabled) ComposeColor(0xFF38BDF8) else ComposeColor(0xFF94A3B8),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    menuExpanded = false
                                    releaseAllActiveKeys()
                                    isHudVisible = !isHudVisible
                                    syncOverlayModeWindows()
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Icon(
                                if (isHudVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = null,
                                tint = ComposeColor.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isHudVisible) "Hide Overlay HUD" else "Show Overlay HUD",
                                color = ComposeColor.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        HorizontalDivider(color = ComposeColor(0x22FFFFFF), modifier = Modifier.padding(vertical = 4.dp))

                        if (settingsState.selectedApps.isNotEmpty()) {
                            Text(
                                text = "Switch App",
                                color = ComposeColor(0xFF94A3B8),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                            )
                            settingsState.selectedApps.forEach { app ->
                                val isCurrent = app.packageName == settingsState.activeAppPackage
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            menuExpanded = false
                                            releaseAllActiveKeys()
                                            serviceScope.launch {
                                                repository.saveSettings(settingsState.copy(activeAppPackage = app.packageName))
                                            }
                                            launchTargetAppFromService(app.packageName)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = app.label,
                                        color = if (isCurrent) ComposeColor(0xFF38BDF8) else ComposeColor.White,
                                        fontSize = 12.sp,
                                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                    Icon(
                                        Icons.Default.PlayArrow,
                                        contentDescription = "Launch",
                                        tint = ComposeColor(0xFF22C55E),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            HorizontalDivider(color = ComposeColor(0x22FFFFFF), modifier = Modifier.padding(vertical = 4.dp))
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { stopSelf() }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = null,
                                tint = ComposeColor(0xFFF87171),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Stop Overlay",
                                color = ComposeColor(0xFFF87171),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Floating Ball on the Side
            Surface(
                shape = CircleShape,
                color = if (isEditMode) ComposeColor(0xFF22C55E) else ComposeColor(0xEE1E2430),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .size(48.dp)
                    .border(
                        width = if (isEditMode) 2.dp else 1.5.dp,
                        color = if (isEditMode) ComposeColor.White else ComposeColor(0x8838BDF8),
                        shape = CircleShape
                    )
                    .clickable {
                        if (isEditMode) {
                            saveAndExitEditMode()
                        } else {
                            menuExpanded = !menuExpanded
                        }
                    }
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = if (isEditMode) Icons.Default.Check else Icons.Default.Edit,
                        contentDescription = if (isEditMode) "Save Changes & Return" else "Floating Control Ball",
                        tint = ComposeColor.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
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

            // Top Action Bar in Edit Mode
            Surface(
                color = ComposeColor(0xEE131720),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 10.dp)
                    .border(1.dp, ComposeColor(0x38FFFFFF), RoundedCornerShape(12.dp))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Edit Mode: Move · Resize · Add Buttons",
                        color = ComposeColor.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Button(
                        onClick = { addNewButtonToActiveProfile() },
                        colors = ButtonDefaults.buttonColors(containerColor = ComposeColor(0xFF334155)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Button", fontSize = 12.sp)
                    }
                    Button(
                        onClick = { saveAndExitEditMode() },
                        colors = ButtonDefaults.buttonColors(containerColor = ComposeColor(0xFF22C55E)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save & Return", fontSize = 12.sp, fontWeight = FontWeight.Bold)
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

                                    val safeW = max(1f, screenW)
                                    val safeH = max(1f, screenH)
                                    updateButtonInActiveProfile(btn.id) {
                                        it.copy(
                                            xFraction = snappedX / safeW,
                                            yFraction = snappedY / safeH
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

    /**
     * Lightweight native Canvas + multi-touch View for Play Mode clusters.
     * Avoids spawning multiple ComposeView Recomposer trees inside WindowManager overlays.
     */
    private inner class ClusterCanvasTouchView(
        context: Context,
        private val clusterButtons: List<ControlButtonData>,
        private val clusterLeftPx: Float,
        private val clusterTopPx: Float,
        private val screenW: Float,
        private val screenH: Float,
        private val densityScale: Float
    ) : View(context) {

        private val pointerMap = SparseArray<PointerTrack>()
        private val rectTmp = RectF()

        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = 12f * densityScale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val knobPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = 0xE0D1D5DB.toInt()
        }

        private fun applyAlpha(rgbColor: Int, alphaFrac: Float): Int {
            val alpha = (alphaFrac.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
            return (rgbColor and 0x00FFFFFF) or (alpha shl 24)
        }

        override fun onDraw(canvas: AndroidCanvas) {
            super.onDraw(canvas)
            runCatching {
                for (btn in clusterButtons) {
                    val left = btn.xFraction * screenW - clusterLeftPx
                    val top = btn.yFraction * screenH - clusterTopPx
                    val widthPx = btn.widthDp * densityScale
                    val heightPx = btn.heightDp * densityScale
                    rectTmp.set(left, top, left + widthPx, top + heightPx)

                    val isJoystick = btn.actionType == ActionType.JOYSTICK
                    val isPressed = activePressedIds[btn.id] == true || toggleLatchedIds[btn.id] == true
                    val baseRgb = runCatching { Color.parseColor(btn.bgColorHex) }.getOrDefault(0xFF22252A.toInt())
                    val strokeRgb = runCatching { Color.parseColor(btn.strokeColorHex) }.getOrDefault(0xFF525866.toInt())

                    fillPaint.color = if (isPressed && !isJoystick) {
                        0x48FFFFFF
                    } else {
                        applyAlpha(baseRgb, btn.bgOpacity)
                    }

                    strokePaint.color = applyAlpha(strokeRgb, 0.55f)
                    strokePaint.strokeWidth = max(1f, btn.strokeWidthDp * densityScale)

                    if (isJoystick) {
                        val cx = rectTmp.centerX()
                        val cy = rectTmp.centerY()
                        val radius = (min(widthPx, heightPx) / 2f).coerceAtLeast(8f)
                        canvas.drawCircle(cx, cy, radius, fillPaint)
                        canvas.drawCircle(cx, cy, radius, strokePaint)

                        val knobOffset = joystickOffsets[btn.id] ?: Offset.Zero
                        val knobRadius = (min(widthPx, heightPx) * 0.18f).coerceAtLeast(8f)
                        val kx = if (knobOffset.x.isFinite()) knobOffset.x else 0f
                        val ky = if (knobOffset.y.isFinite()) knobOffset.y else 0f
                        canvas.drawCircle(cx + kx, cy + ky, knobRadius, knobPaint)
                    } else {
                        val cornerPx = (btn.cornerRadiusDp * densityScale).coerceAtMost(min(widthPx, heightPx) / 2f)
                        canvas.drawRoundRect(rectTmp, cornerPx, cornerPx, fillPaint)
                        if (btn.strokeWidthDp > 0f) {
                            canvas.drawRoundRect(rectTmp, cornerPx, cornerPx, strokePaint)
                        }
                        val displayLabel = if (btn.actionType == ActionType.SPECIAL_CURSOR && btn.label.equals("Mouse", ignoreCase = true)) {
                            if (isVirtualCursorEnabled) "Mouse ON" else "Mouse OFF"
                        } else {
                            btn.label
                        }
                        val fontMetrics = textPaint.fontMetrics
                        val textY = rectTmp.centerY() - (fontMetrics.ascent + fontMetrics.descent) / 2f
                        canvas.drawText(displayLabel, rectTmp.centerX(), textY, textPaint)
                    }
                }
            }
        }

        override fun onDetachedFromWindow() {
            runCatching {
                val tracks = (0 until pointerMap.size()).mapNotNull { pointerMap.valueAt(it) }
                pointerMap.clear()
                tracks.forEach { releaseTrack(it) }
            }
            super.onDetachedFromWindow()
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            return runCatching {
                if (!isServiceAlive || event.pointerCount <= 0) return false
                val swipeMaster = settingsState.swipeableEnabled
                val swipeThresholdPx = (settingsState.swipeThresholdDp * densityScale).coerceAtLeast(4f)
                val actionMasked = event.actionMasked
                val actionIndex = event.actionIndex
                if (actionMasked != MotionEvent.ACTION_MOVE && (actionIndex < 0 || actionIndex >= event.pointerCount)) {
                    return false
                }
                val pointerId = if (actionMasked != MotionEvent.ACTION_MOVE) event.getPointerId(actionIndex) else -1

                when (actionMasked) {
                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                        val rawX = event.getX(actionIndex)
                        val rawY = event.getY(actionIndex)
                        if (!rawX.isFinite() || !rawY.isFinite()) return false
                        val globalX = clusterLeftPx + rawX
                        val globalY = clusterTopPx + rawY
                        val hit = hitTestButton(clusterButtons, globalX, globalY, screenW, screenH, densityScale)
                        if (hit != null) {
                            val isStick = hit.actionType == ActionType.JOYSTICK
                            pointerMap.put(
                                pointerId,
                                PointerTrack(
                                    startX = globalX,
                                    startY = globalY,
                                    activeButtonId = hit.id,
                                    hasSwiped = false,
                                    isJoystick = isStick,
                                    swipeChainActive = swipeMaster && hit.swipeable
                                )
                            )
                            if (isStick) {
                                updateJoystickMotion(hit, globalX, globalY, screenW, screenH, densityScale)
                            } else {
                                triggerButtonDown(hit)
                            }
                            invalidate()
                            return true
                        }
                        return pointerMap.size() > 0
                    }
                    MotionEvent.ACTION_MOVE -> {
                        var changed = false
                        for (i in 0 until event.pointerCount) {
                            val pid = event.getPointerId(i)
                            val track = pointerMap.get(pid) ?: continue
                            val rawX = event.getX(i)
                            val rawY = event.getY(i)
                            if (!rawX.isFinite() || !rawY.isFinite()) continue
                            val globalX = clusterLeftPx + rawX
                            val globalY = clusterTopPx + rawY
                            val currentBtn = track.activeButtonId?.let { id ->
                                clusterButtons.find { it.id == id }
                            }
                            if (track.isJoystick && currentBtn != null) {
                                updateJoystickMotion(currentBtn, globalX, globalY, screenW, screenH, densityScale)
                                changed = true
                                continue
                            }
                            if (!swipeMaster) {
                                // Swipeable disabled globally: stay latched cleanly to the initial button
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
                                        changed = true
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
                                changed = true
                            }
                        }
                        if (changed) invalidate()
                        return pointerMap.size() > 0
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                        if (actionMasked == MotionEvent.ACTION_CANCEL) {
                            val tracks = (0 until pointerMap.size()).map { pointerMap.valueAt(it) }
                            pointerMap.clear()
                            tracks.forEach { releaseTrack(it) }
                            invalidate()
                            return true
                        }
                        val track = pointerMap.get(pointerId)
                        if (track != null) {
                            pointerMap.remove(pointerId)
                            releaseTrack(track)
                            invalidate()
                            return true
                        }
                        return pointerMap.size() > 0
                    }
                }
                false
            }.getOrDefault(false)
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
        if (!pointerX.isFinite() || !pointerY.isFinite() || screenW <= 0f || screenH <= 0f) return
        val left = btn.xFraction * screenW
        val top = btn.yFraction * screenH
        val widthPx = (btn.widthDp * densityScale).coerceAtLeast(24f)
        val heightPx = (btn.heightDp * densityScale).coerceAtLeast(24f)
        val centerX = left + widthPx / 2f
        val centerY = top + heightPx / 2f
        val maxRadius = ((minOf(widthPx, heightPx) / 2f) * 0.65f).coerceAtLeast(12f)
        val rawDx = pointerX - centerX
        val rawDy = pointerY - centerY
        val distance = hypot(rawDx, rawDy)
        val clampedScale = if (distance > maxRadius && distance > 0f) maxRadius / distance else 1f
        val knobX = if ((rawDx * clampedScale).isFinite()) rawDx * clampedScale else 0f
        val knobY = if ((rawDy * clampedScale).isFinite()) rawDy * clampedScale else 0f
        joystickOffsets[btn.id] = Offset(knobX, knobY)

        val normX = (knobX / maxRadius).coerceIn(-1f, 1f)
        val normY = (knobY / maxRadius).coerceIn(-1f, 1f)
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
            invalidatePlayClusterViews()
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
        runCatching {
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
        invalidatePlayClusterViews()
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

    private fun launchTargetAppFromService(packageName: String) {
        if (packageName.isBlank()) return
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }
        if (launchIntent != null) {
            runCatching { startActivity(launchIntent) }
        }
    }

    private fun updateNotificationText() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        runCatching { nm.notify(NOTIFICATION_ID, buildNotification()) }
    }

    private fun buildNotification(): Notification {
        val channelId = "bedrockpad_overlay_channel"
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm != null) {
            val channel = NotificationChannel(
                channelId,
                "BedrockPad Overlay",
                NotificationManager.IMPORTANCE_LOW
            )
            nm.createNotificationChannel(channel)
        }

        val pendingFlags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            pendingFlags
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, OverlayForegroundService::class.java).apply { action = ACTION_STOP },
            pendingFlags
        )

        val activeLabel = settingsState.selectedApps
            .find { it.packageName == settingsState.activeAppPackage }
            ?.label
            ?: settingsState.activeAppPackage.takeIf { it.isNotBlank() }

        val contentText = if (activeLabel != null) {
            "Virtual controls running over $activeLabel"
        } else {
            "Floating virtual controls active"
        }

        return NotificationCompat.Builder(this, channelId)
            .setContentTitle("BedrockPad Overlay Active")
            .setContentText(contentText)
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
