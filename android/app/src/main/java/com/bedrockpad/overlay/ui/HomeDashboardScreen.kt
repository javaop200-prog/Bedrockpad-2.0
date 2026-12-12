package com.bedrockpad.overlay.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bedrockpad.overlay.model.ControlProfile
import com.bedrockpad.overlay.model.GlobalSettings
import kotlin.math.roundToInt

@Composable
fun HomeDashboardScreen(
    hasOverlayPermission: Boolean,
    isShizukuAvailable: Boolean,
    isShizukuGranted: Boolean,
    isAccessibilityEnabled: Boolean,
    profiles: List<ControlProfile>,
    activeProfileId: String,
    settings: GlobalSettings,
    onRequestOverlayPermission: () -> Unit,
    onRequestShizukuPermission: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onSelectProfile: (String) -> Unit,
    onCreateProfile: () -> Unit,
    onDuplicateProfile: (String) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onImportJson: () -> Unit,
    onExportJson: (ControlProfile) -> Unit,
    onUpdateSettings: (GlobalSettings) -> Unit,
    onLaunchOverlayAndMinecraft: () -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Button(
                    onClick = onLaunchOverlayAndMinecraft,
                    enabled = hasOverlayPermission,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .height(52.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Launch Overlay & Open Minecraft", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 16.dp,
                bottom = innerPadding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Column {
                    Text(
                        text = "BedrockPad",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "PojavLauncher-style floating control overlay for Minecraft: Bedrock Edition",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Permission Setup Checklist
            item {
                SectionCard(title = "Permission Setup Checklist") {
                    PermissionRow(
                        title = "Display over other apps",
                        subtitle = "Required for floating WindowManager HUD",
                        granted = hasOverlayPermission,
                        actionLabel = if (hasOverlayPermission) "Granted" else "Grant",
                        onAction = onRequestOverlayPermission
                    )
                    Spacer(Modifier.height(10.dp))
                    PermissionRow(
                        title = "Shizuku Privileged Input",
                        subtitle = when {
                            isShizukuGranted -> "Connected for zero-root KeyEvent injection"
                            isShizukuAvailable -> "Shizuku running — permission needed"
                            else -> "Not running — Accessibility fallback available"
                        },
                        granted = isShizukuGranted,
                        actionLabel = if (isShizukuGranted) "Ready" else "Authorize",
                        onAction = onRequestShizukuPermission
                    )
                    Spacer(Modifier.height(10.dp))
                    PermissionRow(
                        title = "Accessibility Input Fallback",
                        subtitle = "Non-root gesture fallback when Shizuku is inactive",
                        granted = isAccessibilityEnabled,
                        actionLabel = if (isAccessibilityEnabled) "Enabled" else "Enable",
                        onAction = onOpenAccessibilitySettings
                    )
                }
            }

            // Sensitivity & Swipe Controls
            item {
                SectionCard(title = "Sensitivity & Touch Calibration") {
                    Text(
                        text = "Camera / Cursor Sensitivity: ${"%.1f".format(settings.cameraSensitivity)}x",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Slider(
                        value = settings.cameraSensitivity,
                        onValueChange = { onUpdateSettings(settings.copy(cameraSensitivity = it)) },
                        valueRange = 0.1f..5.0f
                    )
                    Text(
                        text = "X Multiplier: ${"%.2f".format(settings.axisMultiplierX)}x · Y Multiplier: ${"%.2f".format(settings.axisMultiplierY)}x",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Slider(
                            value = settings.axisMultiplierX,
                            onValueChange = { onUpdateSettings(settings.copy(axisMultiplierX = it)) },
                            valueRange = 0.3f..2.5f,
                            modifier = Modifier.weight(1f)
                        )
                        Slider(
                            value = settings.axisMultiplierY,
                            onValueChange = { onUpdateSettings(settings.copy(axisMultiplierY = it)) },
                            valueRange = 0.3f..2.5f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        text = "Swipe-to-Activate Threshold: ${settings.swipeThresholdDp.roundToInt()}dp",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Slider(
                        value = settings.swipeThresholdDp,
                        onValueChange = { onUpdateSettings(settings.copy(swipeThresholdDp = it)) },
                        valueRange = 4f..36f
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Grid Snapping in Edit Mode (${settings.gridSizeDp}dp)")
                        Switch(
                            checked = settings.gridSnapEnabled,
                            onCheckedChange = { onUpdateSettings(settings.copy(gridSnapEnabled = it)) }
                        )
                    }
                }
            }

            // Profile Manager Header
            item {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Control Profiles",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onImportJson) {
                            Icon(Icons.Default.UploadFile, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Import JSON")
                        }
                        Button(onClick = onCreateProfile) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("New")
                        }
                    }
                }
            }

            itemsIndexed(profiles, key = { index, profile -> "${profile.id}_$index" }) { _, profile ->
                val isActive = profile.id == activeProfileId
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        width = if (isActive) 1.5.dp else 1.dp,
                        color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    ),
                    onClick = { onSelectProfile(profile.id) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${profile.buttons.size} controls · ${profile.description}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row {
                            IconButton(onClick = { onDuplicateProfile(profile.id) }) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate ${profile.name}")
                            }
                            IconButton(onClick = { onExportJson(profile) }) {
                                Icon(Icons.Default.Download, contentDescription = "Export ${profile.name}")
                            }
                            if (profiles.size > 1) {
                                IconButton(onClick = { onDeleteProfile(profile.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete ${profile.name}")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null,
                tint = if (granted) Color(0xFF22C55E) else Color(0xFFF59E0B)
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(8.dp))
        OutlinedButton(onClick = onAction, enabled = !granted) {
            Text(actionLabel)
        }
    }
}
