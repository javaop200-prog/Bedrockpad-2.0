package com.bedrockpad.overlay

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.bedrockpad.overlay.data.ProfileRepository
import com.bedrockpad.overlay.input.InputInjector
import com.bedrockpad.overlay.model.ControlJsonSerializer
import com.bedrockpad.overlay.model.ControlProfile
import com.bedrockpad.overlay.model.DefaultProfiles
import com.bedrockpad.overlay.model.GlobalSettings
import com.bedrockpad.overlay.model.LaunchAppTarget
import com.bedrockpad.overlay.service.BedrockAccessibilityService
import com.bedrockpad.overlay.service.OverlayForegroundService
import com.bedrockpad.overlay.ui.HomeDashboardScreen
import com.bedrockpad.overlay.ui.theme.BedrockPadTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

class MainActivity : ComponentActivity() {

    private lateinit var repository: ProfileRepository
    private var pendingExportJson: String? = null
    private var permissionRefreshTick by mutableIntStateOf(0)

    private val shizukuPermissionListener = Shizuku.OnRequestPermissionResultListener { _, grantResult ->
        permissionRefreshTick++
        if (grantResult != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Shizuku denied; Accessibility fallback active.", Toast.LENGTH_SHORT).show()
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        // Foreground service starts regardless; notification permission only makes status visible
    }

    private val importJsonLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri ?: return@registerForActivityResult
        val text = runCatching {
            contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull() ?: return@registerForActivityResult
        lifecycleScope.launch {
            repository.importProfileJson(text)
                .onSuccess { Toast.makeText(this@MainActivity, "Imported ${it.name}", Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(this@MainActivity, "Invalid JSON layout", Toast.LENGTH_SHORT).show() }
        }
    }

    private val exportJsonLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        val json = pendingExportJson ?: return@registerForActivityResult
        uri ?: return@registerForActivityResult
        runCatching {
            contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) }
            Toast.makeText(this, "Control layout exported", Toast.LENGTH_SHORT).show()
        }.onFailure {
            Toast.makeText(this, "Export failed", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        repository = ProfileRepository(applicationContext)
        runCatching { Shizuku.addRequestPermissionResultListener(shizukuPermissionListener) }

        setContent {
            BedrockPadTheme {
                val scope = rememberCoroutineScope()
                val profiles by repository.profilesFlow.collectAsState(initial = DefaultProfiles.presets())
                val activeProfileId by repository.activeProfileIdFlow.collectAsState(initial = DefaultProfiles.presets().first().id)
                val settings by repository.settingsFlow.collectAsState(initial = GlobalSettings())
                var installedApps by remember { mutableStateOf<List<LaunchAppTarget>>(emptyList()) }

                LaunchedEffect(Unit) {
                    installedApps = queryLaunchableApps()
                    handleOverlayActionIntent(intent)
                }

                val tick = permissionRefreshTick
                val hasOverlay = remember(tick) { Settings.canDrawOverlays(this) }
                val shizukuAvailable = remember(tick) { InputInjector.isShizukuAvailable() }
                val shizukuGranted = remember(tick) { InputInjector.isShizukuGranted() }
                val accessibilityEnabled = remember(tick) { BedrockAccessibilityService.instance != null }
                val batteryUnrestricted = remember(tick) {
                    runCatching {
                        (getSystemService(Context.POWER_SERVICE) as? PowerManager)
                            ?.isIgnoringBatteryOptimizations(packageName) == true
                    }.getOrDefault(false)
                }

                HomeDashboardScreen(
                    hasOverlayPermission = hasOverlay,
                    isShizukuAvailable = shizukuAvailable,
                    isShizukuGranted = shizukuGranted,
                    isAccessibilityEnabled = accessibilityEnabled,
                    isBatteryUnrestricted = batteryUnrestricted,
                    installedApps = installedApps,
                    profiles = profiles,
                    activeProfileId = activeProfileId,
                    settings = settings,
                    onRequestOverlayPermission = {
                        val targeted = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName")
                        )
                        val fallback = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
                        runCatching { startActivity(targeted) }
                            .onFailure {
                                runCatching { startActivity(fallback) }
                                    .onFailure {
                                        Toast.makeText(this, "Open Android Settings > Apps > BedrockPad > Display over other apps", Toast.LENGTH_LONG).show()
                                    }
                            }
                    },
                    onRequestShizukuPermission = {
                        if (InputInjector.isShizukuAvailable()) {
                            runCatching { Shizuku.requestPermission(1001) }
                                .onFailure { Toast.makeText(this, "Unable to request Shizuku permission", Toast.LENGTH_SHORT).show() }
                        } else {
                            Toast.makeText(this, "Start Shizuku app first or enable Accessibility.", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onOpenAccessibilitySettings = {
                        runCatching { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                            .onFailure { Toast.makeText(this, "Open Android Settings > Accessibility", Toast.LENGTH_SHORT).show() }
                    },
                    onRequestBatteryUnrestricted = {
                        val direct = Intent(
                            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            Uri.parse("package:$packageName")
                        )
                        val fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                        runCatching { startActivity(direct) }
                            .onFailure {
                                runCatching { startActivity(fallback) }
                                    .onFailure {
                                        Toast.makeText(this, "Open App Info > Battery > Unrestricted", Toast.LENGTH_LONG).show()
                                    }
                            }
                    },
                    onOpenAppInfoSettings = {
                        val infoIntent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:$packageName")
                        )
                        runCatching { startActivity(infoIntent) }
                            .onFailure {
                                Toast.makeText(this, "Open Android Settings > Apps > BedrockPad", Toast.LENGTH_SHORT).show()
                            }
                    },
                    onSelectProfile = { id -> scope.launch { repository.setActiveProfileId(id) } },
                    onCreateProfile = { scope.launch { repository.createProfile("Custom ${profiles.size + 1}") } },
                    onDuplicateProfile = { id -> scope.launch { repository.duplicateProfile(id) } },
                    onDeleteProfile = { id -> scope.launch { repository.deleteProfile(id) } },
                    onImportJson = {
                        runCatching { importJsonLauncher.launch(arrayOf("application/json", "*/*")) }
                            .onFailure { Toast.makeText(this, "File picker unavailable", Toast.LENGTH_SHORT).show() }
                    },
                    onExportJson = { profile: ControlProfile ->
                        pendingExportJson = ControlJsonSerializer.exportProfile(profile, settings)
                        runCatching {
                            exportJsonLauncher.launch("${profile.name.lowercase().replace(" ", "_")}.json")
                        }.onFailure {
                            Toast.makeText(this, "Could not open save dialog", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onUpdateSettings = { next -> scope.launch { repository.saveSettings(next) } },
                    onLaunchOverlayAndApp = { pkg -> launchOverlayAndApp(pkg) }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOverlayActionIntent(intent)
    }

    private fun handleOverlayActionIntent(intent: Intent?) {
        val action = intent?.getStringExtra(EXTRA_OVERLAY_ACTION) ?: return
        intent.removeExtra(EXTRA_OVERLAY_ACTION)
        when (action) {
            ACTION_IMPORT_JSON -> {
                runCatching { importJsonLauncher.launch(arrayOf("application/json", "*/*")) }
            }
            ACTION_EXPORT_JSON -> {
                val raw = intent.getStringExtra(EXTRA_EXPORT_JSON_PAYLOAD)
                val fileName = intent.getStringExtra(EXTRA_EXPORT_FILE_NAME) ?: "bedrockpad_layout.json"
                if (!raw.isNullOrBlank()) {
                    pendingExportJson = raw
                    runCatching { exportJsonLauncher.launch(fileName) }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        permissionRefreshTick++
    }

    override fun onDestroy() {
        runCatching { Shizuku.removeRequestPermissionResultListener(shizukuPermissionListener) }
        super.onDestroy()
    }

    private suspend fun queryLaunchableApps(): List<LaunchAppTarget> = withContext(Dispatchers.IO) {
        runCatching {
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                packageManager.queryIntentActivities(mainIntent, 0)
            }
            resolveInfos
                .mapNotNull { ri ->
                    val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
                    if (pkg == packageName) return@mapNotNull null
                    val label = ri.loadLabel(packageManager)?.toString()?.trim()?.ifBlank { pkg } ?: pkg
                    LaunchAppTarget(packageName = pkg, label = label)
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
        }.getOrDefault(emptyList())
    }

    private fun launchOverlayAndApp(targetPackage: String) {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Grant 'Display over other apps' first", Toast.LENGTH_SHORT).show()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            runCatching { notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
        }

        runCatching {
            val serviceIntent = Intent(this, OverlayForegroundService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ContextCompat.startForegroundService(this, serviceIntent)
            } else {
                startService(serviceIntent)
            }
        }.onFailure {
            Toast.makeText(this, "Could not start overlay service: ${it.message}", Toast.LENGTH_LONG).show()
            return
        }

        val pkg = targetPackage.trim()
        if (pkg.isBlank()) {
            Toast.makeText(this, "Overlay started — switch to any app", Toast.LENGTH_SHORT).show()
            return
        }

        val launchIntent = packageManager.getLaunchIntentForPackage(pkg)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            runCatching { startActivity(launchIntent) }
                .onFailure {
                    Toast.makeText(this, "Overlay started; open app manually", Toast.LENGTH_LONG).show()
                }
        } else {
            Toast.makeText(this, "Overlay started ($pkg not installed)", Toast.LENGTH_LONG).show()
        }
    }

    companion object {
        const val EXTRA_OVERLAY_ACTION = "com.bedrockpad.overlay.OVERLAY_ACTION"
        const val ACTION_IMPORT_JSON = "import_json"
        const val ACTION_EXPORT_JSON = "export_json"
        const val EXTRA_EXPORT_JSON_PAYLOAD = "export_json_payload"
        const val EXTRA_EXPORT_FILE_NAME = "export_file_name"
    }
}
