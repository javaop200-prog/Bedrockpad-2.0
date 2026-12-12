package com.bedrockpad.overlay.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bedrockpad.overlay.model.ControlProfile
import com.bedrockpad.overlay.model.GlobalSettings
import com.bedrockpad.overlay.model.LaunchAppTarget
import kotlin.math.roundToInt

@Composable
fun HomeDashboardScreen(
    hasOverlayPermission: Boolean,
    isShizukuAvailable: Boolean,
    isShizukuGranted: Boolean,
    isAccessibilityEnabled: Boolean,
    isBatteryUnrestricted: Boolean,
    installedApps: List<LaunchAppTarget>,
    profiles: List<ControlProfile>,
    activeProfileId: String,
    settings: GlobalSettings,
    onRequestOverlayPermission: () -> Unit,
    onRequestShizukuPermission: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onRequestBatteryUnrestricted: () -> Unit,
    onOpenAppInfoSettings: () -> Unit,
    onSelectProfile: (String) -> Unit,
    onCreateProfile: () -> Unit,
    onDuplicateProfile: (String) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onImportJson: () -> Unit,
    onExportJson: (ControlProfile) -> Unit,
    onUpdateSettings: (GlobalSettings) -> Unit,
    onLaunchOverlayAndApp: (String) -> Unit
) {
    var showAppPickerDialog by remember { mutableStateOf(false) }

    val activeAppTarget = settings.selectedApps.find { it.packageName == settings.activeAppPackage }
    val primaryLaunchLabel = when {
        settings.activeAppPackage.isBlank() -> "Start Floating Overlay Only"
        activeAppTarget != null -> "Launch Overlay & Open ${activeAppTarget.label}"
        else -> "Launch Overlay & Open App"
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Button(
                    onClick = { onLaunchOverlayAndApp(settings.activeAppPackage) },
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
                    Text(primaryLaunchLabel, fontWeight = FontWeight.SemiBold)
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
                        text = "PojavLauncher-style floating control overlay for games and apps",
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
                        onAction = onOpenAccessibilitySettings,
                        allowActionWhenGranted = true
                    )
                    if (!isAccessibilityEnabled) {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Blocked on Android 13–16? Open App Info > ⋮ > Allow restricted settings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            TextButton(onClick = onOpenAppInfoSettings) {
                                Text("App Info")
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    PermissionRow(
                        title = "Unrestricted Battery",
                        subtitle = "Prevents OS from disabling Accessibility when switching apps",
                        granted = isBatteryUnrestricted,
                        actionLabel = if (isBatteryUnrestricted) "Unrestricted" else "Allow",
                        onAction = onRequestBatteryUnrestricted
                    )
                }
            }

            // Target Apps & Multi-App Launcher
            item {
                SectionCard(title = "Target Apps & Multi-App Launcher") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Select apps to launch with the overlay",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = { showAppPickerDialog = true }) {
                            Icon(Icons.Default.Apps, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Select Apps")
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    settings.selectedApps.forEach { app ->
                        val isPrimary = app.packageName == settings.activeAppPackage
                        Surface(
                            color = if (isPrimary) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            } else {
                                MaterialTheme.colorScheme.background.copy(alpha = 0.45f)
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = if (isPrimary) 1.5.dp else 1.dp,
                                color = if (isPrimary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable {
                                    onUpdateSettings(settings.copy(activeAppPackage = app.packageName))
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                RadioButton(
                                    selected = isPrimary,
                                    onClick = {
                                        onUpdateSettings(settings.copy(activeAppPackage = app.packageName))
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = app.packageName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        onUpdateSettings(settings.copy(activeAppPackage = app.packageName))
                                        onLaunchOverlayAndApp(app.packageName)
                                    },
                                    enabled = hasOverlayPermission
                                ) {
                                    Icon(
                                        Icons.Default.PlayArrow,
                                        contentDescription = "Launch ${app.label}",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val remaining = settings.selectedApps.filterNot { it.packageName == app.packageName }
                                        val nextActive = if (settings.activeAppPackage == app.packageName) {
                                            remaining.firstOrNull()?.packageName ?: ""
                                        } else {
                                            settings.activeAppPackage
                                        }
                                        onUpdateSettings(
                                            settings.copy(
                                                selectedApps = remaining,
                                                activeAppPackage = nextActive
                                            )
                                        )
                                    }
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Remove ${app.label}",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Overlay-Only Option
                    val isOverlayOnly = settings.activeAppPackage.isBlank()
                    Surface(
                        color = if (isOverlayOnly) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        } else {
                            MaterialTheme.colorScheme.background.copy(alpha = 0.35f)
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = if (isOverlayOnly) 1.5.dp else 1.dp,
                            color = if (isOverlayOnly) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .clickable {
                                onUpdateSettings(settings.copy(activeAppPackage = ""))
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            RadioButton(
                                selected = isOverlayOnly,
                                onClick = {
                                    onUpdateSettings(settings.copy(activeAppPackage = ""))
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Overlay Only (No Auto-Launch)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Start floating buttons and switch manually",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Sensitivity & Swipe Controls
            item {
                SectionCard(title = "Sensitivity & Touch Calibration") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Swipeable Controls (Slide-to-Activate)", fontWeight = FontWeight.Medium)
                            Text(
                                text = "Disable to lock touches strictly to the button you pressed",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = settings.swipeableEnabled,
                            onCheckedChange = { onUpdateSettings(settings.copy(swipeableEnabled = it)) }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    Spacer(Modifier.height(10.dp))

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
                        enabled = settings.swipeableEnabled,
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

    if (showAppPickerDialog) {
        AppPickerDialog(
            installedApps = installedApps,
            selectedApps = settings.selectedApps,
            onToggleApp = { target ->
                val exists = settings.selectedApps.any { it.packageName == target.packageName }
                val updatedList = if (exists) {
                    settings.selectedApps.filterNot { it.packageName == target.packageName }
                } else {
                    settings.selectedApps + target
                }
                val nextActive = when {
                    exists && settings.activeAppPackage == target.packageName ->
                        updatedList.firstOrNull()?.packageName ?: ""
                    !exists && settings.activeAppPackage.isBlank() ->
                        target.packageName
                    else -> settings.activeAppPackage
                }
                onUpdateSettings(
                    settings.copy(
                        selectedApps = updatedList,
                        activeAppPackage = nextActive
                    )
                )
            },
            onDismiss = { showAppPickerDialog = false }
        )
    }
}

@Composable
private fun AppPickerDialog(
    installedApps: List<LaunchAppTarget>,
    selectedApps: List<LaunchAppTarget>,
    onToggleApp: (LaunchAppTarget) -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var customPkg by remember { mutableStateOf("") }
    var customLabel by remember { mutableStateOf("") }

    val filtered = remember(installedApps, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) installedApps
        else installedApps.filter {
            it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Target Apps", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search installed apps...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = customPkg,
                        onValueChange = { customPkg = it },
                        placeholder = { Text("com.example.game") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = customLabel,
                        onValueChange = { customLabel = it },
                        placeholder = { Text("Label") },
                        singleLine = true,
                        modifier = Modifier.weight(0.65f)
                    )
                    IconButton(
                        onClick = {
                            val pkg = customPkg.trim()
                            if (pkg.isNotBlank()) {
                                val label = customLabel.trim().ifBlank { pkg.substringAfterLast('.') }
                                if (selectedApps.none { it.packageName == pkg }) {
                                    onToggleApp(LaunchAppTarget(pkg, label))
                                }
                                customPkg = ""
                                customLabel = ""
                            }
                        }
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add package")
                    }
                }

                Spacer(Modifier.height(8.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 140.dp, max = 300.dp)
                ) {
                    if (filtered.isEmpty()) {
                        item {
                            Text(
                                text = "No matching launchable apps found. Add a package name above.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        }
                    } else {
                        items(filtered, key = { it.packageName }) { app ->
                            val isSelected = selectedApps.any { it.packageName == app.packageName }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggleApp(app) }
                                    .padding(vertical = 6.dp)
                            ) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { onToggleApp(app) }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(app.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text(
                                        app.packageName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Done (${selectedApps.size} selected)")
            }
        }
    )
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
    onAction: () -> Unit,
    allowActionWhenGranted: Boolean = false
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
        OutlinedButton(onClick = onAction, enabled = !granted || allowActionWhenGranted) {
            Text(actionLabel)
        }
    }
}
