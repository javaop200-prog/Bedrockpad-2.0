package com.bedrockpad.overlay

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.bedrockpad.overlay.data.ProfileRepository
import com.bedrockpad.overlay.input.InputInjector
import com.bedrockpad.overlay.model.ControlJsonSerializer
import com.bedrockpad.overlay.model.ControlProfile
import com.bedrockpad.overlay.model.DefaultProfiles
import com.bedrockpad.overlay.model.GlobalSettings
import com.bedrockpad.overlay.service.BedrockAccessibilityService
import com.bedrockpad.overlay.service.OverlayForegroundService
import com.bedrockpad.overlay.ui.HomeDashboardScreen
import com.bedrockpad.overlay.ui.theme.BedrockPadTheme
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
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

                val tick = permissionRefreshTick
                val hasOverlay = remember(tick) { Settings.canDrawOverlays(this) }
                val shizukuAvailable = remember(tick) { InputInjector.isShizukuAvailable() }
                val shizukuGranted = remember(tick) { InputInjector.isShizukuGranted() }
                val accessibilityEnabled = remember(tick) { BedrockAccessibilityService.instance != null }

                HomeDashboardScreen(
                    hasOverlayPermission = hasOverlay,
                    isShizukuAvailable = shizukuAvailable,
                    isShizukuGranted = shizukuGranted,
                    isAccessibilityEnabled = accessibilityEnabled,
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
                    onLaunchOverlayAndMinecraft = { launchOverlayAndMinecraft() }
                )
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

    private fun launchOverlayAndMinecraft() {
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

        val mcIntent = packageManager.getLaunchIntentForPackage("com.mojang.minecraftpe")
        if (mcIntent != null) {
            mcIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { startActivity(mcIntent) }
                .onFailure {
                    Toast.makeText(this, "Overlay started; open Minecraft manually", Toast.LENGTH_LONG).show()
                }
        } else {
            Toast.makeText(this, "Overlay started (Minecraft Bedrock not installed)", Toast.LENGTH_LONG).show()
        }
    }
}
