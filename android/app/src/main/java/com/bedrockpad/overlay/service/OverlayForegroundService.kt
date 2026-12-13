package com.bedrockpad.overlay.service

import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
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
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.bedrockpad.overlay.model.ArgbColorUtil
import com.bedrockpad.overlay.model.ControlButtonData
import com.bedrockpad.overlay.model.ControlJsonSerializer
import com.bedrockpad.overlay.model.ControlProfile
import com.bedrockpad.overlay.model.GlobalSettings
import com.bedrockpad.overlay.model.MacroStepAction
import com.bedrockpad.overlay.model.TriggerMode
import com.bedrockpad.overlay.ui.AddControlTypeOverlayDialog
import com.bedrockpad.overlay.ui.ControlPropertiesOverlayDialog
import com.bedrockpad.overlay.ui.ExportJsonOverlayDialog
import com.bedrockpad.overlay.ui.ImportJsonOverlayDialog
import com.bedrockpad.overlay.ui.PojavTopEditorToolbar
import com.bedrockpad.overlay.ui.ProfilesManagerOverlayDialog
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
import java.util.concurrent.ConcurrentHashMap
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

    private data class PlayInteractiveControl(
        val control: ControlButtonData,
        val screenRect: RectF,
        val isDrawerChild: Boolean = false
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
    private var ballWindow: AttachedComposeWindow? = null
    private var ballMenuWindow: AttachedComposeWindow? = null

    private var ballSnapAnimator: ValueAnimator? = null
    private var isBallOnLeftEdge by mutableStateOf(false)
    private var isBallPressed by mutableStateOf(false)
    private var ballPosXPx = -1
    private var ballPosYPx = -1

    private var profilesState by mutableStateOf<List<ControlProfile>>(emptyList())
    private var activeProfileState by mutableStateOf<ControlProfile?>(null)
    private var settingsState by mutableStateOf(GlobalSettings())

    private var screenSizeState by mutableStateOf(1280f to 720f)
    private var isEditMode by mutableStateOf(false)
    private var isHudVisible by mutableStateOf(true)
    private var isVirtualCursorEnabled by mutableStateOf(false)
    private var selectedButtonId by mutableStateOf<String?>(null)
    private var menuExpanded by mutableStateOf(false)
    private var menuClosing by mutableStateOf(false)
    private var virtualCursorPos by mutableStateOf(Offset(640f, 360f))

    // PojavLauncher Edit Mode Toolbar & Dialog states
    private var isToolbarHidden by mutableStateOf(false)
    private var showProfilesDialog by mutableStateOf(false)
    private var showAddControlDialog by mutableStateOf(false)
    private var showImportDialog by mutableStateOf(false)
    private var showExportDialog by mutableStateOf(false)
    private var editingPropertiesButtonId by mutableStateOf<String?>(null)

    // Thread-safe runtime interaction maps
    private val activePressedIds = ConcurrentHashMap<String, Boolean>()
    private val toggleLatchedIds = ConcurrentHashMap<String, Boolean>()
    private val activeMacroJobs = ConcurrentHashMap<String, Job>()
    private val joystickOffsets = ConcurrentHashMap<String, Offset>()
    private val joystickWasdStates = ConcurrentHashMap<String, WasdDirectionState>()
    private val openDrawerIds = ConcurrentHashMap<String, Boolean>()

    private var lastPlayLayoutSignature: String? = null
    private var preferredActiveProfileId: String? = null
    private var saveProfileJob: Job? = null
    private var pendingBringBallToFront = false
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
        attachBallWindow()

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
        if (ballWindow == null) {
            attachBallWindow()
        }
        syncOverlayModeWindows()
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
            clampBallPositionToScreen()
            syncBallMenuWindow()
            syncOverlayModeWindows()
        }
    }

    override fun onDestroy() {
        isServiceAlive = false
        ballSnapAnimator?.cancel()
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

    private fun ballEdgeMarginPx(): Int {
        val density = overlayUiContext.resources.displayMetrics.density.coerceAtLeast(1f)
        return (10f * density).roundToInt()
    }

    private fun ballSizePx(): Int {
        val density = overlayUiContext.resources.displayMetrics.density.coerceAtLeast(1f)
        return (54f * density).roundToInt()
    }

    private fun clampBallPositionToScreen() {
        val win = ballWindow ?: return
        val (screenW, screenH) = screenSizeState
        val sizePx = ballSizePx()
        val marginPx = ballEdgeMarginPx()
        val maxX = max(marginPx, (screenW - sizePx - marginPx).roundToInt())
        val maxY = max(marginPx, (screenH - sizePx - marginPx).roundToInt())
        ballPosXPx = if (isBallOnLeftEdge) marginPx else maxX
        ballPosYPx = (if (ballPosYPx < 0) ((screenH - sizePx) * 0.48f).roundToInt() else ballPosYPx)
            .coerceIn(marginPx, maxY)
        win.params.x = ballPosXPx
        win.params.y = ballPosYPx
        runCatching { windowManager.updateViewLayout(win.view, win.params) }
    }

    /**
     * Fixed-size overlay window for the draggable Floating Ball.
     * Never resizes its WindowManager buffer, eliminating SurfaceFlinger stutter/lag.
     */
    private fun attachBallWindow() {
        if (!isServiceAlive || !Settings.canDrawOverlays(this)) return
        ballWindow?.let { detachComposeWindow(it) }
        ballWindow = null

        val (screenW, screenH) = screenSizeState
        val sizePx = ballSizePx()
        val marginPx = ballEdgeMarginPx()
        val maxX = max(marginPx, (screenW - sizePx - marginPx).roundToInt())
        val maxY = max(marginPx, (screenH - sizePx - marginPx).roundToInt())
        if (ballPosXPx < 0) {
            ballPosXPx = if (isBallOnLeftEdge) marginPx else maxX
        } else {
            ballPosXPx = ballPosXPx.coerceIn(marginPx, maxX)
        }
        if (ballPosYPx < 0) {
            ballPosYPx = ((screenH - sizePx) * 0.48f).roundToInt().coerceIn(marginPx, maxY)
        } else {
            ballPosYPx = ballPosYPx.coerceIn(marginPx, maxY)
        }

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_SPLIT_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = ballPosXPx
            y = ballPosYPx
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        val owner = OverlayViewTreeOwner().apply { attachAndResume() }
        val composeView = ComposeView(overlayUiContext).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setContent {
                BedrockPadTheme {
                    FloatingBallIcon()
                }
            }
        }

        val touchSlop = ViewConfiguration.get(overlayUiContext).scaledTouchSlop.toFloat()
        val container = object : FrameLayout(overlayUiContext) {
            private var downRawX = 0f
            private var downRawY = 0f
            private var startWinX = 0
            private var startWinY = 0
            private var dragging = false

            override fun onInterceptTouchEvent(ev: MotionEvent): Boolean = true

            override fun onTouchEvent(ev: MotionEvent): Boolean {
                if (!isServiceAlive) return false
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        ballSnapAnimator?.cancel()
                        downRawX = ev.rawX
                        downRawY = ev.rawY
                        startWinX = params.x
                        startWinY = params.y
                        dragging = false
                        isBallPressed = true
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = ev.rawX - downRawX
                        val dy = ev.rawY - downRawY
                        if (!dragging && hypot(dx, dy) > touchSlop) {
                            dragging = true
                            if (menuExpanded) {
                                closeFloatingMenu()
                            }
                        }
                        if (dragging) {
                            val (w, h) = screenSizeState
                            val bMargin = ballEdgeMarginPx()
                            val bSize = ballSizePx()
                            val nextX = (startWinX + dx).roundToInt()
                                .coerceIn(bMargin, max(bMargin, (w - bSize - bMargin).roundToInt()))
                            val nextY = (startWinY + dy).roundToInt()
                                .coerceIn(bMargin, max(bMargin, (h - bSize - bMargin).roundToInt()))
                            ballPosXPx = nextX
                            ballPosYPx = nextY
                            params.x = nextX
                            params.y = nextY
                            runCatching { windowManager.updateViewLayout(this, params) }
                        }
                        return true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        isBallPressed = false
                        if (dragging) {
                            snapBallToNearestEdge(this, params)
                        } else if (ev.actionMasked == MotionEvent.ACTION_UP) {
                            onFloatingBallTapped()
                        }
                        return true
                    }
                }
                return super.onTouchEvent(ev)
            }
        }
        container.addView(
            composeView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        val added = runCatching { windowManager.addView(container, params) }.isSuccess
        if (added) {
            ballWindow = AttachedComposeWindow(container, owner, params)
        } else {
            owner.destroy()
        }
    }

    private fun snapBallToNearestEdge(view: View, params: WindowManager.LayoutParams) {
        val (screenW, _) = screenSizeState
        val sizePx = ballSizePx()
        val marginPx = ballEdgeMarginPx()
        val rightEdgeX = max(marginPx, (screenW - sizePx - marginPx).roundToInt())
        val centerX = params.x + sizePx / 2f
        val snapLeft = centerX < screenW * 0.5f
        isBallOnLeftEdge = snapLeft
        val targetX = if (snapLeft) marginPx else rightEdgeX

        ballSnapAnimator?.cancel()
        ballSnapAnimator = ValueAnimator.ofInt(params.x, targetX).apply {
            duration = 220L
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener { anim ->
                if (!isServiceAlive) return@addUpdateListener
                val value = anim.animatedValue as Int
                ballPosXPx = value
                params.x = value
                runCatching { windowManager.updateViewLayout(view, params) }
            }
            start()
        }
    }

    private fun onFloatingBallTapped() {
        if (isEditMode) {
            saveAndExitEditMode()
        } else {
            if (menuExpanded) {
                closeFloatingMenu()
            } else {
                openFloatingMenu()
            }
        }
    }

    private fun openFloatingMenu() {
        if (isEditMode || !isServiceAlive) return
        menuClosing = false
        menuExpanded = true
        syncBallMenuWindow()
    }

    private fun closeFloatingMenu() {
        if (!menuExpanded) {
            detachBallMenuWindow()
            return
        }
        menuClosing = true
        menuExpanded = false
    }

    /**
     * Separate fixed-size window for the Floating Ball dropdown menu.
     * Animated smoothly via GPU graphicsLayer scale/alpha/translationX inside a non-resizing surface.
     */
    private fun syncBallMenuWindow() {
        if (!isServiceAlive || isEditMode || (!menuExpanded && !menuClosing)) {
            detachBallMenuWindow()
            return
        }

        val density = overlayUiContext.resources.displayMetrics.density.coerceAtLeast(1f)
        val (screenW, screenH) = screenSizeState
        val menuW = (244f * density).roundToInt()
        val menuH = min((336f * density).roundToInt(), max(220, (screenH - 24f * density).roundToInt()))
        val sizePx = ballSizePx()
        val gapPx = (8f * density).roundToInt()

        val rawX = if (isBallOnLeftEdge) {
            ballPosXPx + sizePx + gapPx
        } else {
            ballPosXPx - menuW - gapPx
        }
        val clampedX = rawX.coerceIn(8, max(8, (screenW - menuW - 8).roundToInt()))
        val rawY = (ballPosYPx + sizePx / 2f - menuH / 2f).roundToInt()
        val clampedY = rawY.coerceIn(8, max(8, (screenH - menuH - 8).roundToInt()))

        val existing = ballMenuWindow
        if (existing != null) {
            existing.params.x = clampedX
            existing.params.y = clampedY
            existing.params.width = menuW
            existing.params.height = menuH
            runCatching { windowManager.updateViewLayout(existing.view, existing.params) }
            return
        }

        val params = WindowManager.LayoutParams(
            menuW,
            menuH,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_SPLIT_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = clampedX
            y = clampedY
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
                    FloatingBallMenuPanel()
                }
            }
        }

        if (runCatching { windowManager.addView(menuView, params) }.isSuccess) {
            ballMenuWindow = AttachedComposeWindow(menuView, owner, params)
        } else {
            owner.destroy()
        }
    }

    private fun detachBallMenuWindow() {
        menuClosing = false
        ballMenuWindow?.let { detachComposeWindow(it) }
        ballMenuWindow = null
    }

    @Composable
    private fun FloatingBallIcon() {
        val scale by animateFloatAsState(
            targetValue = when {
                isBallPressed -> 0.90f
                menuExpanded || isEditMode -> 1.04f
                else -> 1f
            },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "ballScale"
        )
        val fillColor by animateColorAsState(
            targetValue = if (isEditMode) ComposeColor(0xFF22C55E) else ComposeColor(0xEE1E2430),
            animationSpec = tween(180),
            label = "ballColor"
        )
        val borderColor by animateColorAsState(
            targetValue = if (isEditMode) ComposeColor.White else ComposeColor(0x9938BDF8),
            animationSpec = tween(180),
            label = "ballBorder"
        )

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
        ) {
            Surface(
                shape = CircleShape,
                color = fillColor,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxSize()
                    .border(width = if (isEditMode) 2.dp else 1.5.dp, color = borderColor, shape = CircleShape)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = if (isEditMode) Icons.Default.Check else Icons.Default.Edit,
                        contentDescription = if (isEditMode) "Save & Exit Edit Mode" else "Control Ball",
                        tint = ComposeColor.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }

    @Composable
    private fun FloatingBallMenuPanel() {
        val progress by animateFloatAsState(
            targetValue = if (menuExpanded && !isEditMode) 1f else 0f,
            animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
            label = "ballMenuAnim"
        )

        LaunchedEffect(menuExpanded, progress) {
            if (!menuExpanded && progress <= 0.02f) {
                detachBallMenuWindow()
            }
        }

        val slideDir = if (isBallOnLeftEdge) -1f else 1f
        val density = LocalDensity.current
        val shiftPx = with(density) { 18.dp.toPx() }

        Box(
            contentAlignment = if (isBallOnLeftEdge) Alignment.CenterStart else Alignment.CenterEnd,
            modifier = Modifier.fillMaxSize()
        ) {
            Surface(
                color = ComposeColor(0xF5131720),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 330.dp)
                    .graphicsLayer {
                        alpha = progress
                        val sc = 0.90f + 0.10f * progress
                        scaleX = sc
                        scaleY = sc
                        translationX = (1f - progress) * slideDir * shiftPx
                    }
                    .border(1.dp, ComposeColor(0x3DFFFFFF), RoundedCornerShape(12.dp))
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
                                enterEditMode()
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
                            text = "Edit Controls (Pojav Editor)",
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
                                enterEditMode(openAdd = true)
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
                            text = "Add Control...",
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
                                closeFloatingMenu()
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
                                        closeFloatingMenu()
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
                                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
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
    }

    private fun enterEditMode(openAdd: Boolean = false) {
        menuExpanded = false
        detachBallMenuWindow()
        releaseAllActiveKeys()
        isToolbarHidden = false
        showProfilesDialog = false
        showImportDialog = false
        showExportDialog = false
        editingPropertiesButtonId = null
        showAddControlDialog = openAdd
        isEditMode = true
        syncOverlayModeWindows()
    }

    private fun addControlToActiveProfile(type: ActionType) {
        val current = activeProfileState ?: return
        val newId = UUID.randomUUID().toString()
        val count = current.buttons.size + 1
        val created = when (type) {
            ActionType.JOYSTICK -> ControlButtonData(
                id = newId,
                name = "Joystick $count",
                label = "STICK",
                actionType = ActionType.JOYSTICK,
                keyCode = 0,
                xFraction = 0.14f,
                yFraction = 0.48f,
                xExpression = "0.1400 * \${screen_width}",
                yExpression = "0.4800 * \${screen_height}",
                widthDp = 124f,
                heightDp = 124f,
                cornerRadiusDp = 999f,
                bgOpacity = 0.45f,
                bgColorHex = "#4D000000",
                strokeColorHex = "#FFFFFFFF"
            )
            ActionType.DRAWER -> ControlButtonData(
                id = newId,
                name = "Drawer $count",
                label = "Drawer",
                actionType = ActionType.DRAWER,
                keyCode = 0,
                xFraction = 0.78f,
                yFraction = 0.22f,
                xExpression = "0.7800 * \${screen_width}",
                yExpression = "0.2200 * \${screen_height}",
                widthDp = 66f,
                heightDp = 42f,
                cornerRadiusDp = 2f,
                bgOpacity = 0.52f,
                bgColorHex = "#4D000000",
                strokeColorHex = "#FFFFFFFF",
                drawerOrientation = "VERTICAL",
                drawerButtons = listOf(
                    ControlButtonData(
                        id = "${newId}_c1",
                        name = "PRI",
                        label = "PRI",
                        actionType = ActionType.MOUSE_BUTTON,
                        mouseButton = MotionEvent.BUTTON_PRIMARY,
                        keyCode = 0,
                        xFraction = 0f,
                        yFraction = 0f,
                        widthDp = 66f,
                        heightDp = 42f,
                        bgOpacity = 0.55f,
                        bgColorHex = "#4D000000",
                        strokeColorHex = "#FFFFFFFF",
                        swipeable = true
                    ),
                    ControlButtonData(
                        id = "${newId}_c2",
                        name = "SEC",
                        label = "SEC",
                        actionType = ActionType.MOUSE_BUTTON,
                        mouseButton = MotionEvent.BUTTON_SECONDARY,
                        keyCode = 0,
                        xFraction = 0f,
                        yFraction = 0f,
                        widthDp = 66f,
                        heightDp = 42f,
                        bgOpacity = 0.55f,
                        bgColorHex = "#4D000000",
                        strokeColorHex = "#FFFFFFFF",
                        swipeable = true
                    )
                )
            )
            else -> ControlButtonData(
                id = newId,
                name = "Button $count",
                label = "K${(count % 9) + 1}",
                actionType = ActionType.KEY,
                keyCode = KeyEvent.KEYCODE_SPACE,
                xFraction = 0.44f,
                yFraction = 0.40f,
                xExpression = "0.4400 * \${screen_width}",
                yExpression = "0.4000 * \${screen_height}",
                widthDp = 60f,
                heightDp = 52f,
                cornerRadiusDp = 2f,
                bgOpacity = 0.52f,
                bgColorHex = "#4D000000",
                strokeColorHex = "#FFFFFFFF",
                swipeable = true
            )
        }
        val updated = current.copy(buttons = current.buttons + created)
        activeProfileState = updated
        selectedButtonId = newId
        editingPropertiesButtonId = newId
        scheduleProfileSave(updated)
    }

    private fun saveAndExitEditMode() {
        activeProfileState?.let { profile ->
            scheduleProfileSave(profile)
        }
        isEditMode = false
        isToolbarHidden = false
        selectedButtonId = null
        editingPropertiesButtonId = null
        showProfilesDialog = false
        showAddControlDialog = false
        showImportDialog = false
        showExportDialog = false
        menuExpanded = false
        detachBallMenuWindow()
        syncOverlayModeWindows()
    }

    private fun scheduleBringBallToFront() {
        if (pendingBringBallToFront || !isServiceAlive) return
        pendingBringBallToFront = true
        mainHandler.post {
            pendingBringBallToFront = false
            if (isServiceAlive && Settings.canDrawOverlays(this)) {
                attachBallWindow()
                if (menuExpanded && !isEditMode) {
                    syncBallMenuWindow()
                }
            }
        }
    }

    private fun syncOverlayModeWindows() {
        if (!isServiceAlive || !Settings.canDrawOverlays(this)) return
        val profile = activeProfileState

        if (isEditMode) {
            detachPlayClusterWindows()
            detachVirtualCursorWindows()
            detachBallMenuWindow()
            if (editorOverlayWindow == null && profile != null) {
                attachEditorOverlayWindow()
                scheduleBringBallToFront()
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

    private fun updateEditorModalFocusability(hasOpenModal: Boolean) {
        val entry = editorOverlayWindow ?: return
        val nextFlags = if (hasOpenModal) {
            (entry.params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv())
        } else {
            (entry.params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
        }
        if (entry.params.flags != nextFlags) {
            entry.params.flags = nextFlags
            runCatching { windowManager.updateViewLayout(entry.view, entry.params) }
        }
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
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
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

    private fun resolveDrawerSubButtonRects(
        drawer: ControlButtonData,
        screenW: Float,
        screenH: Float,
        densityScale: Float
    ): List<Pair<ControlButtonData, RectF>> {
        if (drawer.actionType != ActionType.DRAWER || drawer.drawerButtons.isEmpty()) return emptyList()
        val headerLeft = drawer.xFraction * screenW
        val headerTop = drawer.yFraction * screenH
        val headerW = drawer.widthDp * densityScale
        val headerH = drawer.heightDp * densityScale
        val gapPx = 4f * densityScale
        val ori = drawer.drawerOrientation.uppercase()

        val result = mutableListOf<Pair<ControlButtonData, RectF>>()
        val isHorizontal = ori == "HORIZONTAL" || ori == "LEFT" || ori == "RIGHT"

        if (isHorizontal) {
            val totalChildrenW = drawer.drawerButtons.sumOf {
                (it.widthDp * densityScale + gapPx).toDouble()
            }.toFloat()
            val expandLeft = when (ori) {
                "LEFT" -> true
                "RIGHT" -> false
                else -> (headerLeft + headerW + totalChildrenW > screenW)
            }
            var cursorX = if (expandLeft) headerLeft - gapPx else headerLeft + headerW + gapPx
            drawer.drawerButtons.forEach { child ->
                val cw = child.widthDp * densityScale
                val ch = child.heightDp * densityScale
                val left = if (expandLeft) cursorX - cw else cursorX
                val clampedLeft = left.coerceIn(0f, max(0f, screenW - cw))
                val clampedTop = headerTop.coerceIn(0f, max(0f, screenH - ch))
                result.add(child to RectF(clampedLeft, clampedTop, clampedLeft + cw, clampedTop + ch))
                cursorX = if (expandLeft) clampedLeft - gapPx else clampedLeft + cw + gapPx
            }
        } else {
            val totalChildrenH = drawer.drawerButtons.sumOf {
                (it.heightDp * densityScale + gapPx).toDouble()
            }.toFloat()
            val expandUp = when (ori) {
                "UP" -> true
                "DOWN" -> false
                else -> (headerTop + headerH + totalChildrenH > screenH)
            }
            var cursorY = if (expandUp) headerTop - gapPx else headerTop + headerH + gapPx
            drawer.drawerButtons.forEach { child ->
                val cw = child.widthDp * densityScale
                val ch = child.heightDp * densityScale
                val top = if (expandUp) cursorY - ch else cursorY
                val clampedLeft = headerLeft.coerceIn(0f, max(0f, screenW - cw))
                val clampedTop = top.coerceIn(0f, max(0f, screenH - ch))
                result.add(child to RectF(clampedLeft, clampedTop, clampedLeft + cw, clampedTop + ch))
                cursorY = if (expandUp) clampedTop - gapPx else clampedTop + ch + gapPx
            }
        }
        return result
    }

    private fun rebuildPlayClusterWindows(profile: ControlProfile) {
        val (screenW, screenH) = screenSizeState
        val densityScale = overlayUiContext.resources.displayMetrics.density.coerceAtLeast(1f)
        val swipeMaster = settingsState.swipeableEnabled
        val openDrawersKey = openDrawerIds.entries.filter { it.value }.map { it.key }.sorted().joinToString(",")
        val signature = buildString {
            append(profile.id).append('|')
            append(screenW.roundToInt()).append('x').append(screenH.roundToInt()).append('|')
            append(swipeMaster).append('|').append(openDrawersKey).append('|')
            profile.buttons.forEach {
                append(it.id).append(':')
                append(it.label).append(',')
                append(it.xFraction).append(',').append(it.yFraction).append(',')
                append(it.widthDp).append(',').append(it.heightDp).append(',')
                append(it.bgColorHex).append(',').append(it.strokeColorHex).append(',')
                append(it.bgOpacity).append(',').append(it.cornerRadiusDp).append(',')
                append(it.swipeable).append(',').append(it.actionType).append(',')
                append(it.drawerOrientation).append(',').append(it.drawerButtons.size).append(';')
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
        val ballZoneLeft = ballPosXPx - 16f
        val ballZoneRight = ballPosXPx + ballSizePx() + 16f
        val ballZoneTop = ballPosYPx - 16f
        val ballZoneBottom = ballPosYPx + ballSizePx() + 16f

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

            if (leftPx + widthPx >= ballZoneLeft && leftPx <= ballZoneRight &&
                topPx <= ballZoneBottom && topPx + heightPx >= ballZoneTop
            ) {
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
        if (ballWindow == null || overlapsSideMenuBall) {
            scheduleBringBallToFront()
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
        detachBallMenuWindow()
        ballWindow?.let { detachComposeWindow(it) }
        ballWindow = null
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
            val wDp = if (btn.widthDp.isFinite()) btn.widthDp.coerceIn(20f, 280f) else 58f
            val hDp = if (btn.heightDp.isFinite()) btn.heightDp.coerceIn(20f, 280f) else 56f
            var left = xFrac * screenW
            var top = yFrac * screenH
            var right = left + wDp * densityScale
            var bottom = top + hDp * densityScale

            if (btn.actionType == ActionType.DRAWER && openDrawerIds[btn.id] == true) {
                resolveDrawerSubButtonRects(btn, screenW, screenH, densityScale).forEach { (_, r) ->
                    left = min(left, r.left)
                    top = min(top, r.top)
                    right = max(right, r.right)
                    bottom = max(bottom, r.bottom)
                }
            }

            RectBox(
                btn = btn,
                left = left,
                top = top,
                right = right,
                bottom = bottom
            )
        }

        val n = boxes.size
        val visited = BooleanArray(n)
        val clusters = mutableListOf<TouchClusterWindow>()

        fun canSwipeMerge(a: RectBox, b: RectBox): Boolean {
            if (!globalSwipeableEnabled) return false
            if (a.btn.actionType == ActionType.JOYSTICK || b.btn.actionType == ActionType.JOYSTICK) return false
            if (a.btn.actionType == ActionType.DRAWER || b.btn.actionType == ActionType.DRAWER) return false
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
    private fun EditModeOverlaySurface() {
        val profile = activeProfileState ?: return
        val density = LocalDensity.current
        val (screenW, screenH) = screenSizeState

        val hasOpenModalDialog = showProfilesDialog ||
            showAddControlDialog ||
            showImportDialog ||
            showExportDialog ||
            editingPropertiesButtonId != null

        LaunchedEffect(hasOpenModalDialog) {
            updateEditorModalFocusability(hasOpenModalDialog)
        }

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

            // Draggable controls canvas
            profile.buttons.forEach { btn ->
                val wPx = with(density) { btn.widthDp.dp.toPx() }
                val hPx = with(density) { btn.heightDp.dp.toPx() }
                val xPx = btn.xFraction * screenW
                val yPx = btn.yFraction * screenH
                val isSelected = selectedButtonId == btn.id || editingPropertiesButtonId == btn.id

                RenderButtonTile(
                    btn = btn,
                    isPressed = false,
                    isSelected = isSelected,
                    modifier = Modifier
                        .offset { IntOffset(xPx.roundToInt(), yPx.roundToInt()) }
                        .pointerInput(btn.id) {
                            detectTapGestures(
                                onTap = {
                                    selectedButtonId = btn.id
                                    editingPropertiesButtonId = btn.id
                                }
                            )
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
                                    val nextXFrac = (snappedX / safeW).coerceIn(0f, 0.98f)
                                    val nextYFrac = (snappedY / safeH).coerceIn(0f, 0.98f)
                                    updateButtonInActiveProfile(btn.id) {
                                        it.copy(
                                            xFraction = nextXFrac,
                                            yFraction = nextYFrac,
                                            xExpression = "${"%.4f".format(nextXFrac)} * \${screen_width}",
                                            yExpression = "${"%.4f".format(nextYFrac)} * \${screen_height}"
                                        )
                                    }
                                }
                            )
                        }
                )
            }

            // PojavLauncher Top Control Editor Toolbar (or compact Show Toolbar pill)
            PojavTopEditorToolbar(
                profiles = profilesState.ifEmpty { listOf(profile) },
                activeProfile = profile,
                isToolbarHidden = isToolbarHidden,
                onToggleHideToolbar = { isToolbarHidden = !isToolbarHidden },
                onSelectProfile = { profileId ->
                    preferredActiveProfileId = profileId
                    profilesState.find { it.id == profileId }?.let { activeProfileState = it }
                    selectedButtonId = null
                    editingPropertiesButtonId = null
                    serviceScope.launch { repository.setActiveProfileId(profileId) }
                },
                onOpenProfilesDialog = { showProfilesDialog = true },
                onOpenAddDialog = { showAddControlDialog = true },
                onSaveProfile = {
                    activeProfileState?.let { scheduleProfileSave(it) }
                    Toast.makeText(applicationContext, "Saved \"${profile.name}\"", Toast.LENGTH_SHORT).show()
                },
                onOpenImportDialog = { showImportDialog = true },
                onOpenExportDialog = { showExportDialog = true },
                onCloseEditMode = { saveAndExitEditMode() },
                modifier = Modifier.align(if (isToolbarHidden) Alignment.TopEnd else Alignment.TopCenter)
            )

            // Modal Dialogs inside Overlay Surface
            if (showProfilesDialog) {
                ProfilesManagerOverlayDialog(
                    profiles = profilesState.ifEmpty { listOf(profile) },
                    activeProfileId = profile.id,
                    onSelectProfile = { profileId ->
                        preferredActiveProfileId = profileId
                        profilesState.find { it.id == profileId }?.let { activeProfileState = it }
                        serviceScope.launch { repository.setActiveProfileId(profileId) }
                    },
                    onCreateProfile = { newName ->
                        serviceScope.launch {
                            val created = repository.createProfile(newName)
                            preferredActiveProfileId = created.id
                            activeProfileState = created
                        }
                    },
                    onDeleteProfile = { delId ->
                        serviceScope.launch { repository.deleteProfile(delId) }
                    },
                    onDismiss = { showProfilesDialog = false }
                )
            }

            if (showAddControlDialog) {
                AddControlTypeOverlayDialog(
                    onAddButton = {
                        showAddControlDialog = false
                        addControlToActiveProfile(ActionType.KEY)
                    },
                    onAddJoystick = {
                        showAddControlDialog = false
                        addControlToActiveProfile(ActionType.JOYSTICK)
                    },
                    onAddDrawer = {
                        showAddControlDialog = false
                        addControlToActiveProfile(ActionType.DRAWER)
                    },
                    onDismiss = { showAddControlDialog = false }
                )
            }

            if (showImportDialog) {
                ImportJsonOverlayDialog(
                    clipboardTextProvider = { readClipboardText() },
                    onImportRawJson = { raw ->
                        runCatching {
                            val parsed = ControlJsonSerializer.importProfile(raw)
                            preferredActiveProfileId = parsed.id
                            serviceScope.launch {
                                repository.importProfileJson(raw)
                            }
                            Toast.makeText(applicationContext, "Imported ${parsed.name}", Toast.LENGTH_SHORT).show()
                            true
                        }.getOrDefault(false)
                    },
                    onOpenSystemFilePicker = { launchMainActivityJsonAction(MainActivity.ACTION_IMPORT_JSON) },
                    onDismiss = { showImportDialog = false }
                )
            }

            if (showExportDialog) {
                val exportedPayload = ControlJsonSerializer.exportProfile(profile, settingsState)
                ExportJsonOverlayDialog(
                    exportedJson = exportedPayload,
                    onCopyToClipboard = { payload ->
                        copyTextToClipboard("Pojav Control Layout", payload)
                        Toast.makeText(applicationContext, "JSON copied to clipboard", Toast.LENGTH_SHORT).show()
                    },
                    onSaveToFile = {
                        launchMainActivityJsonAction(
                            action = MainActivity.ACTION_EXPORT_JSON,
                            exportPayload = exportedPayload,
                            exportFileName = "${profile.name.lowercase().replace(" ", "_")}.json"
                        )
                    },
                    onDismiss = { showExportDialog = false }
                )
            }

            val editingBtn = editingPropertiesButtonId?.let { id -> profile.buttons.find { it.id == id } }
            if (editingBtn != null) {
                ControlPropertiesOverlayDialog(
                    button = editingBtn,
                    screenW = screenW,
                    screenH = screenH,
                    onApply = { updatedBtn ->
                        updateButtonInActiveProfile(editingBtn.id) { updatedBtn }
                        editingPropertiesButtonId = null
                    },
                    onClone = { sourceBtn ->
                        cloneButtonInActiveProfile(sourceBtn)
                        editingPropertiesButtonId = null
                    },
                    onDelete = { deleteId ->
                        deleteButtonInActiveProfile(deleteId)
                        editingPropertiesButtonId = null
                    },
                    onDismiss = { editingPropertiesButtonId = null }
                )
            }
        }
    }

    private fun readClipboardText(): String? {
        return runCatching {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()
        }.getOrNull()
    }

    private fun copyTextToClipboard(label: String, text: String) {
        runCatching {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
            cm.setPrimaryClip(ClipData.newPlainText(label, text))
        }
    }

    private fun launchMainActivityJsonAction(
        action: String,
        exportPayload: String? = null,
        exportFileName: String? = null
    ) {
        saveAndExitEditMode()
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(MainActivity.EXTRA_OVERLAY_ACTION, action)
            if (exportPayload != null) {
                putExtra(MainActivity.EXTRA_EXPORT_JSON_PAYLOAD, exportPayload)
            }
            if (exportFileName != null) {
                putExtra(MainActivity.EXTRA_EXPORT_FILE_NAME, exportFileName)
            }
        }
        runCatching { startActivity(intent) }
    }

    @Composable
    private fun RenderButtonTile(
        btn: ControlButtonData,
        isPressed: Boolean,
        isSelected: Boolean,
        modifier: Modifier = Modifier
    ) {
        val bgInt = ArgbColorUtil.parseHexColor(btn.bgColorHex, 0x4D000000, btn.bgOpacity)
        val strokeInt = ArgbColorUtil.parseHexColor(btn.strokeColorHex, 0xFFFFFFFF.toInt())
        val isJoystick = btn.actionType == ActionType.JOYSTICK
        val isDrawer = btn.actionType == ActionType.DRAWER
        val shape = if (isJoystick) CircleShape else RoundedCornerShape(btn.cornerRadiusDp.dp)

        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .size(btn.widthDp.dp, btn.heightDp.dp)
                .clip(shape)
                .background(
                    if (isPressed && !isJoystick) ComposeColor.White.copy(alpha = 0.28f)
                    else ComposeColor(bgInt)
                )
                .border(
                    width = if (isSelected) 2.dp else btn.strokeWidthDp.dp,
                    color = if (isSelected) ComposeColor(0xFF38BDF8) else ComposeColor(strokeInt),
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
                val displayLabel = when {
                    btn.actionType == ActionType.SPECIAL_CURSOR && btn.label.equals("Mouse", ignoreCase = true) ->
                        if (isVirtualCursorEnabled) "Mouse ON" else "Mouse OFF"
                    isDrawer -> "${btn.label} (${btn.drawerButtons.size})"
                    else -> btn.label
                }
                Text(
                    text = displayLabel,
                    color = ComposeColor.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }

    /**
     * Lightweight native Canvas + multi-touch View for Play Mode clusters.
     * Supports regular buttons, Swipe-to-Activate, analog WASD Joysticks,
     * TOUCH_POINT targets, and collapsible PojavLauncher Drawers.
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
        private val interactiveItems: List<PlayInteractiveControl> = buildList {
            for (btn in clusterButtons) {
                val left = btn.xFraction * screenW
                val top = btn.yFraction * screenH
                val right = left + btn.widthDp * densityScale
                val bottom = top + btn.heightDp * densityScale
                add(PlayInteractiveControl(btn, RectF(left, top, right, bottom), isDrawerChild = false))
                if (btn.actionType == ActionType.DRAWER && openDrawerIds[btn.id] == true) {
                    resolveDrawerSubButtonRects(btn, screenW, screenH, densityScale).forEach { (child, rect) ->
                        add(PlayInteractiveControl(child, rect, isDrawerChild = true))
                    }
                }
            }
        }

        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = 11.5f * densityScale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val knobPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = 0xE0D1D5DB.toInt()
        }

        private fun drawControlItem(canvas: AndroidCanvas, item: PlayInteractiveControl) {
            val btn = item.control
            val r = item.screenRect
            rectTmp.set(
                r.left - clusterLeftPx,
                r.top - clusterTopPx,
                r.right - clusterLeftPx,
                r.bottom - clusterTopPx
            )
            val widthPx = rectTmp.width()
            val heightPx = rectTmp.height()

            val isJoystick = btn.actionType == ActionType.JOYSTICK
            val isDrawer = btn.actionType == ActionType.DRAWER
            val isDrawerOpen = isDrawer && openDrawerIds[btn.id] == true
            val isPressed = activePressedIds[btn.id] == true || toggleLatchedIds[btn.id] == true || isDrawerOpen

            val bgInt = ArgbColorUtil.parseHexColor(btn.bgColorHex, 0x4D000000, btn.bgOpacity)
            val strokeInt = ArgbColorUtil.parseHexColor(btn.strokeColorHex, 0xFFFFFFFF.toInt())

            fillPaint.color = if (isPressed && !isJoystick) {
                0x48FFFFFF
            } else {
                bgInt
            }
            strokePaint.color = strokeInt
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
                val displayLabel = when {
                    btn.actionType == ActionType.SPECIAL_CURSOR && btn.label.equals("Mouse", ignoreCase = true) ->
                        if (isVirtualCursorEnabled) "Mouse ON" else "Mouse OFF"
                    isDrawer -> if (isDrawerOpen) "${btn.label} ▲" else "${btn.label} ▼"
                    else -> btn.label
                }
                val fontMetrics = textPaint.fontMetrics
                val textY = rectTmp.centerY() - (fontMetrics.ascent + fontMetrics.descent) / 2f
                canvas.drawText(displayLabel, rectTmp.centerX(), textY, textPaint)
            }
        }

        override fun onDraw(canvas: AndroidCanvas) {
            super.onDraw(canvas)
            runCatching {
                for (item in interactiveItems) {
                    drawControlItem(canvas, item)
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
                        val hitItem = hitTestInteractiveItem(interactiveItems, globalX, globalY)
                        if (hitItem != null) {
                            val hit = hitItem.control
                            if (hit.actionType == ActionType.DRAWER) {
                                val nextOpen = !(openDrawerIds[hit.id] == true)
                                if (nextOpen) openDrawerIds[hit.id] = true else openDrawerIds.remove(hit.id)
                                mainHandler.post {
                                    if (isServiceAlive) {
                                        activeProfileState?.let { rebuildPlayClusterWindows(it) }
                                    }
                                }
                                return true
                            }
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
                                interactiveItems.find { it.control.id == id }?.control
                            }
                            if (track.isJoystick && currentBtn != null) {
                                updateJoystickMotion(currentBtn, globalX, globalY, screenW, screenH, densityScale)
                                changed = true
                                continue
                            }
                            if (!swipeMaster) continue
                            val dist = hypot(globalX - track.startX, globalY - track.startY)
                            if (dist >= swipeThresholdPx) {
                                track.hasSwiped = true
                            }
                            if (!track.hasSwiped) continue

                            val nextHitItem = hitTestInteractiveItem(interactiveItems, globalX, globalY)
                            val nextHit = nextHitItem?.control
                            if (nextHit == null || nextHit.actionType == ActionType.DRAWER) {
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
                interactiveItems.find { it.control.id == id }?.control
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

    private fun hitTestInteractiveItem(
        items: List<PlayInteractiveControl>,
        x: Float,
        y: Float
    ): PlayInteractiveControl? {
        for (i in items.indices.reversed()) {
            val item = items[i]
            if (item.screenRect.contains(x, y)) {
                return item
            }
        }
        return null
    }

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
            val (screenW, screenH) = screenSizeState
            val hasCustomTap = (btn.tapXFraction != 0.5f || btn.tapYFraction != 0.5f)
            val fallbackTapX = if (hasCustomTap) btn.tapXFraction * screenW else -1f
            val fallbackTapY = if (hasCustomTap) btn.tapYFraction * screenH else -1f

            when (btn.actionType) {
                ActionType.KEY -> injector.dispatchKey(
                    keyCode = btn.keyCode,
                    isDown = isDown,
                    preferShizuku = settingsState.preferShizuku,
                    fallbackTapX = fallbackTapX,
                    fallbackTapY = fallbackTapY
                )
                ActionType.MOUSE_BUTTON -> {
                    val targetX = if (isVirtualCursorEnabled) virtualCursorPos.x else screenW * 0.5f
                    val targetY = if (isVirtualCursorEnabled) virtualCursorPos.y else screenH * 0.5f
                    injector.dispatchMouseButton(
                        button = btn.mouseButton,
                        isDown = isDown,
                        screenX = targetX,
                        screenY = targetY,
                        preferShizuku = settingsState.preferShizuku
                    )
                }
                ActionType.TOUCH_POINT -> {
                    injector.dispatchTouchPoint(
                        id = btn.id,
                        isDown = isDown,
                        screenX = btn.tapXFraction * screenW,
                        screenY = btn.tapYFraction * screenH,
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
                ActionType.JOYSTICK, ActionType.DRAWER, ActionType.SPECIAL_CURSOR, ActionType.SPECIAL_MENU -> Unit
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
        val flatControls = buttons + buttons.flatMap { it.drawerButtons }
        activePressedIds.keys.toList().forEach { id ->
            flatControls.find { it.id == id }?.let { dispatchButtonInput(it, isDown = false) }
        }
        activePressedIds.clear()
        toggleLatchedIds.keys.toList().forEach { id ->
            flatControls.find { it.id == id }?.let { dispatchButtonInput(it, isDown = false) }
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

    private fun deleteButtonInActiveProfile(buttonId: String) {
        val current = activeProfileState ?: return
        val updated = current.copy(buttons = current.buttons.filterNot { it.id == buttonId })
        activeProfileState = updated
        if (selectedButtonId == buttonId) {
            selectedButtonId = updated.buttons.firstOrNull()?.id
        }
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
