package com.bedrockpad.overlay.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bedrockpad.overlay.model.ActionType
import com.bedrockpad.overlay.model.ArgbColorUtil
import com.bedrockpad.overlay.model.ControlButtonData
import com.bedrockpad.overlay.model.ControlProfile
import com.bedrockpad.overlay.model.KeyCategory
import com.bedrockpad.overlay.model.KeyCodeCatalog
import com.bedrockpad.overlay.model.KeyPickerScope
import com.bedrockpad.overlay.model.MacroStep
import com.bedrockpad.overlay.model.MacroStepAction
import com.bedrockpad.overlay.model.PojavJsonCodec
import com.bedrockpad.overlay.model.TriggerMode
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun PojavTopEditorToolbar(
    profiles: List<ControlProfile>,
    activeProfile: ControlProfile,
    isToolbarHidden: Boolean,
    onToggleHideToolbar: () -> Unit,
    onSelectProfile: (String) -> Unit,
    onOpenProfilesDialog: () -> Unit,
    onOpenAddDialog: () -> Unit,
    onSaveProfile: () -> Unit,
    onOpenImportDialog: () -> Unit,
    onOpenExportDialog: () -> Unit,
    onCloseEditMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showProfileDropdown by remember { mutableStateOf(false) }

    if (isToolbarHidden) {
        Surface(
            color = Color(0xCC131720),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, Color(0x44FFFFFF)),
            modifier = modifier
                .padding(top = 8.dp, end = 12.dp)
                .clickable { onToggleHideToolbar() }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(
                    Icons.Default.Visibility,
                    contentDescription = "Show Toolbar",
                    tint = Color(0xFF38BDF8),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Show Toolbar",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        return
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.padding(top = 8.dp, start = 8.dp, end = 8.dp)
    ) {
        Surface(
            color = Color(0xEE131720),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, Color(0x38FFFFFF))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                // Active Profile Selector Dropdown Button
                Surface(
                    color = Color(0xFF1E293B),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, Color(0x33FFFFFF)),
                    modifier = Modifier
                        .height(30.dp)
                        .clickable { showProfileDropdown = !showProfileDropdown }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) {
                        Text(
                            text = activeProfile.name,
                            color = Color(0xFF38BDF8),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            Icons.Default.ArrowDropDown,
                            contentDescription = "Select Profile",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                ToolbarChipButton(label = "Profiles", onClick = onOpenProfilesDialog)
                ToolbarChipButton(
                    label = "Hide",
                    icon = {
                        Icon(
                            Icons.Default.VisibilityOff,
                            contentDescription = null,
                            tint = Color(0xFFCBD5E1),
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    onClick = onToggleHideToolbar
                )
                ToolbarChipButton(
                    label = "Add",
                    containerColor = Color(0xFF1E3A2F),
                    contentColor = Color(0xFF4ADE80),
                    icon = {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = null,
                            tint = Color(0xFF4ADE80),
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    onClick = onOpenAddDialog
                )
                ToolbarChipButton(
                    label = "Save",
                    containerColor = Color(0xFF22C55E),
                    contentColor = Color(0xFF052E16),
                    onClick = onSaveProfile
                )
                ToolbarChipButton(
                    label = "Import",
                    icon = {
                        Icon(
                            Icons.Default.UploadFile,
                            contentDescription = null,
                            tint = Color(0xFFCBD5E1),
                            modifier = Modifier.size(13.dp)
                        )
                    },
                    onClick = onOpenImportDialog
                )
                ToolbarChipButton(
                    label = "Export",
                    icon = {
                        Icon(
                            Icons.Default.Download,
                            contentDescription = null,
                            tint = Color(0xFFCBD5E1),
                            modifier = Modifier.size(13.dp)
                        )
                    },
                    onClick = onOpenExportDialog
                )
                ToolbarChipButton(
                    label = "Close",
                    containerColor = Color(0xFF7F1D1D),
                    contentColor = Color(0xFFFECACA),
                    icon = {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = null,
                            tint = Color(0xFFFECACA),
                            modifier = Modifier.size(13.dp)
                        )
                    },
                    onClick = onCloseEditMode
                )
            }
        }

        if (showProfileDropdown) {
            Spacer(Modifier.height(4.dp))
            Surface(
                color = Color(0xF5111827),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, Color(0x44FFFFFF)),
                modifier = Modifier.widthIn(min = 180.dp, max = 260.dp)
            ) {
                Column(
                    modifier = Modifier
                        .heightIn(max = 200.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 4.dp)
                ) {
                    profiles.forEach { profile ->
                        val isSelected = profile.id == activeProfile.id
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showProfileDropdown = false
                                    onSelectProfile(profile.id)
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = profile.name,
                                color = if (isSelected) Color(0xFF38BDF8) else Color.White,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                            if (isSelected) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color(0xFF38BDF8),
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolbarChipButton(
    label: String,
    containerColor: Color = Color(0xFF1E293B),
    contentColor: Color = Color(0xFFF1F5F9),
    icon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier
            .height(30.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 9.dp)
        ) {
            if (icon != null) {
                icon()
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = label,
                color = contentColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun OverlayModalBackdrop(
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99000000))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onDismiss
            )
    ) {
        Box(
            modifier = Modifier.clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = {}
            )
        ) {
            content()
        }
    }
}

@Composable
fun ProfilesManagerOverlayDialog(
    profiles: List<ControlProfile>,
    activeProfileId: String,
    onSelectProfile: (String) -> Unit,
    onCreateProfile: (String) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var newName by remember { mutableStateOf("") }

    OverlayModalBackdrop(onDismiss = onDismiss) {
        Surface(
            color = Color(0xF8131720),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, Color(0x38FFFFFF)),
            modifier = Modifier
                .widthIn(min = 300.dp, max = 420.dp)
                .fillMaxWidth(0.86f)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Control Profiles",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("New profile name", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val trimmed = newName.trim()
                            if (trimmed.isNotEmpty()) {
                                onCreateProfile(trimmed)
                                newName = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22C55E))
                    ) {
                        Text("New profile", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = Color(0x22FFFFFF))
                Spacer(Modifier.height(8.dp))

                Column(
                    modifier = Modifier
                        .heightIn(max = 200.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    profiles.forEach { profile ->
                        val isActive = profile.id == activeProfileId
                        Surface(
                            color = if (isActive) Color(0x2438BDF8) else Color(0xFF1A202C),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isActive) Color(0xFF38BDF8) else Color(0x22FFFFFF)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectProfile(profile.id) }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = profile.name,
                                        color = if (isActive) Color(0xFF38BDF8) else Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${profile.buttons.size} controls",
                                        color = Color(0xFF94A3B8),
                                        fontSize = 11.sp
                                    )
                                }
                                if (profiles.size > 1) {
                                    IconButton(onClick = { onDeleteProfile(profile.id) }) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Delete ${profile.name}",
                                            tint = Color(0xFFF87171)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = Color(0xFF38BDF8))
                    }
                }
            }
        }
    }
}

@Composable
fun AddControlTypeOverlayDialog(
    onAddButton: () -> Unit,
    onAddJoystick: () -> Unit,
    onAddDrawer: () -> Unit,
    onDismiss: () -> Unit
) {
    OverlayModalBackdrop(onDismiss = onDismiss) {
        Surface(
            color = Color(0xF8131720),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, Color(0x38FFFFFF)),
            modifier = Modifier.widthIn(min = 270.dp, max = 340.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    text = "Add Control",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Choose a PojavLauncher control type to place on screen:",
                    color = Color(0xFF94A3B8),
                    fontSize = 12.sp
                )
                Button(
                    onClick = onAddButton,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Button (Key / Mouse / Touch)", color = Color.White)
                }
                Button(
                    onClick = onAddJoystick,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Joystick (Analog WASD)", color = Color.White)
                }
                Button(
                    onClick = onAddDrawer,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Drawer (Collapsible Stack)", color = Color.White)
                }
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("CANCEL", color = Color(0xFF94A3B8))
                    }
                }
            }
        }
    }
}

@Composable
fun ImportJsonOverlayDialog(
    clipboardTextProvider: () -> String?,
    onImportRawJson: (String) -> Boolean,
    onOpenSystemFilePicker: () -> Unit,
    onDismiss: () -> Unit
) {
    var jsonText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    OverlayModalBackdrop(onDismiss = onDismiss) {
        Surface(
            color = Color(0xF8131720),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, Color(0x38FFFFFF)),
            modifier = Modifier
                .widthIn(min = 300.dp, max = 460.dp)
                .fillMaxWidth(0.88f)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    text = "Import Pojav / BedrockPad JSON",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val clip = clipboardTextProvider()
                            if (!clip.isNullOrBlank()) {
                                jsonText = clip
                                errorMsg = null
                            } else {
                                errorMsg = "Clipboard is empty"
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Paste Clipboard", fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenSystemFilePicker()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Pick .json File", fontSize = 11.sp)
                    }
                }
                OutlinedTextField(
                    value = jsonText,
                    onValueChange = {
                        jsonText = it
                        errorMsg = null
                    },
                    label = { Text("JSON payload", fontSize = 11.sp) },
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, color = Color(0xFFF87171), fontSize = 11.sp)
                }
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("CANCEL", color = Color(0xFF94A3B8))
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (jsonText.isBlank()) {
                                errorMsg = "Paste JSON or pick a file"
                            } else if (onImportRawJson(jsonText)) {
                                onDismiss()
                            } else {
                                errorMsg = "Invalid PojavLauncher or BedrockPad JSON"
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22C55E))
                    ) {
                        Text("IMPORT", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun ExportJsonOverlayDialog(
    exportedJson: String,
    onCopyToClipboard: (String) -> Unit,
    onSaveToFile: () -> Unit,
    onDismiss: () -> Unit
) {
    OverlayModalBackdrop(onDismiss = onDismiss) {
        Surface(
            color = Color(0xF8131720),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, Color(0x38FFFFFF)),
            modifier = Modifier
                .widthIn(min = 300.dp, max = 460.dp)
                .fillMaxWidth(0.88f)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    text = "Export PojavLauncher JSON",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    color = Color(0xFF0B0E14),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, Color(0x22FFFFFF)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 150.dp)
                ) {
                    Text(
                        text = exportedJson.take(1600),
                        color = Color(0xFFCBD5E1),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(8.dp)
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = { onCopyToClipboard(exportedJson) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy JSON", fontSize = 11.sp)
                    }
                    Button(
                        onClick = {
                            onDismiss()
                            onSaveToFile()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22C55E)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save .json File", fontSize = 11.sp)
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("CLOSE", color = Color(0xFF94A3B8))
                    }
                }
            }
        }
    }
}

@Composable
fun ControlPropertiesOverlayDialog(
    button: ControlButtonData,
    screenW: Float,
    screenH: Float,
    isDrawerChild: Boolean = false,
    onApply: (ControlButtonData) -> Unit,
    onClone: (ControlButtonData) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val defaultXExpr = remember(button.id, button.xFraction, button.xExpression) {
        button.xExpression.ifBlank { "${"%.4f".format(button.xFraction)} * \${screen_width}" }
    }
    val defaultYExpr = remember(button.id, button.yFraction, button.yExpression) {
        button.yExpression.ifBlank { "${"%.4f".format(button.yFraction)} * \${screen_height}" }
    }

    var nameText by remember(button.id) { mutableStateOf(button.label) }
    var actionType by remember(button.id) { mutableStateOf(button.actionType) }
    var keyCode by remember(button.id) { mutableStateOf(button.keyCode) }
    var mouseButton by remember(button.id) { mutableStateOf(button.mouseButton) }
    var xExpr by remember(button.id) { mutableStateOf(defaultXExpr) }
    var yExpr by remember(button.id) { mutableStateOf(defaultYExpr) }
    var widthText by remember(button.id) { mutableStateOf(button.widthDp.roundToInt().toString()) }
    var heightText by remember(button.id) { mutableStateOf(button.heightDp.roundToInt().toString()) }
    var opacityText by remember(button.id) {
        mutableStateOf((button.bgOpacity * 100f).roundToInt().coerceIn(0, 100).toString())
    }
    var bgArgbText by remember(button.id) {
        mutableStateOf(
            ArgbColorUtil.normalizeToArgbHex(button.bgColorHex, button.bgOpacity, "#4D000000")
        )
    }
    var strokeArgbText by remember(button.id) {
        mutableStateOf(
            ArgbColorUtil.normalizeToArgbHex(button.strokeColorHex, 1f, "#FFFFFFFF")
        )
    }
    var cornerText by remember(button.id) { mutableStateOf(button.cornerRadiusDp.roundToInt().toString()) }
    var strokeWidthText by remember(button.id) { mutableStateOf(button.strokeWidthDp.roundToInt().toString()) }
    var isToggle by remember(button.id) { mutableStateOf(button.triggerMode == TriggerMode.TOGGLE) }
    var isSwipeable by remember(button.id) { mutableStateOf(button.swipeable) }
    var drawerOrientation by remember(button.id) { mutableStateOf(button.drawerOrientation) }
    var drawerChildren by remember(button.id) { mutableStateOf(button.drawerButtons) }
    var tapXPctText by remember(button.id) { mutableStateOf((button.tapXFraction * 100f).roundToInt().toString()) }
    var tapYPctText by remember(button.id) { mutableStateOf((button.tapYFraction * 100f).roundToInt().toString()) }

    var macroSteps by remember(button.id) { mutableStateOf(button.macroSteps) }

    var showKeyPicker by remember { mutableStateOf(false) }
    var isRecordingKey by remember { mutableStateOf(false) }
    var editingDrawerChildIndex by remember { mutableStateOf<Int?>(null) }
    var editingMacroStepId by remember { mutableStateOf<String?>(null) }

    val draftSnapshot = ControlButtonData(
        id = button.id,
        name = nameText.ifBlank { button.name },
        label = nameText.ifBlank { button.label },
        actionType = actionType,
        keyCode = keyCode,
        mouseButton = mouseButton,
        xFraction = button.xFraction,
        yFraction = button.yFraction,
        xExpression = xExpr,
        yExpression = yExpr,
        widthDp = (widthText.toFloatOrNull() ?: button.widthDp).coerceIn(20f, 280f),
        heightDp = (heightText.toFloatOrNull() ?: button.heightDp).coerceIn(20f, 280f),
        cornerRadiusDp = (cornerText.toFloatOrNull() ?: button.cornerRadiusDp).coerceIn(0f, 999f),
        bgOpacity = ((opacityText.toFloatOrNull() ?: (button.bgOpacity * 100f)) / 100f).coerceIn(0f, 1f),
        bgColorHex = ArgbColorUtil.normalizeToArgbHex(bgArgbText, button.bgOpacity, "#4D000000"),
        strokeWidthDp = (strokeWidthText.toFloatOrNull() ?: button.strokeWidthDp).coerceIn(0f, 8f),
        strokeColorHex = ArgbColorUtil.normalizeToArgbHex(strokeArgbText, 1f, "#FFFFFFFF"),
        textColorHex = button.textColorHex,
        triggerMode = if (isToggle) TriggerMode.TOGGLE else TriggerMode.MOMENTARY,
        swipeable = isSwipeable,
        swipeGroup = button.swipeGroup,
        passThrough = button.passThrough,
        macroSteps = macroSteps,
        macroLoopWhileHeld = button.macroLoopWhileHeld,
        drawerOrientation = drawerOrientation,
        drawerButtons = drawerChildren,
        tapXFraction = ((tapXPctText.toFloatOrNull() ?: 50f) / 100f).coerceIn(0f, 1f),
        tapYFraction = ((tapYPctText.toFloatOrNull() ?: 50f) / 100f).coerceIn(0f, 1f)
    )

    OverlayModalBackdrop(onDismiss = onDismiss) {
        Surface(
            color = Color(0xF8131720),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, Color(0x44FFFFFF)),
            modifier = Modifier
                .widthIn(min = 320.dp, max = 500.dp)
                .fillMaxWidth(0.92f)
                .heightIn(max = 360.dp)
                .onPreviewKeyEvent { keyEvent ->
                    if (isRecordingKey && keyEvent.type == KeyEventType.KeyDown) {
                        val nativeCode = keyEvent.nativeKeyEvent.keyCode
                        if (nativeCode > 0) {
                            actionType = ActionType.KEY
                            keyCode = nativeCode
                            mouseButton = 0
                            if (KeyCodeCatalog.shouldAutoFillLabel(nameText)) {
                                nameText = KeyCodeCatalog.labelForKeyCode(nativeCode)
                            }
                            isRecordingKey = false
                            return@onPreviewKeyEvent true
                        }
                    }
                    false
                }
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                // Header Row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Control properties",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = { onClone(draftSnapshot) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                Icons.Default.ContentCopy,
                                contentDescription = "Clone control",
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(
                            onClick = { onDelete(button.id) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Delete control",
                                tint = Color(0xFFF87171),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    // 1. Name
                    OutlinedTextField(
                        value = nameText,
                        onValueChange = { nameText = it },
                        label = { Text("Name", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // 2. Key Mapping (Selector + Recorder)
                    if (actionType != ActionType.JOYSTICK && actionType != ActionType.DRAWER) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = {
                                    isRecordingKey = false
                                    showKeyPicker = true
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "Mapping: ${KeyCodeCatalog.describeControl(draftSnapshot)}",
                                    fontSize = 11.sp,
                                    color = Color.White
                                )
                            }
                            OutlinedButton(
                                onClick = { isRecordingKey = !isRecordingKey },
                                border = BorderStroke(
                                    1.dp,
                                    if (isRecordingKey) Color(0xFF22C55E) else Color(0x44FFFFFF)
                                )
                            ) {
                                Icon(Icons.Default.Keyboard, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (isRecordingKey) "Press key..." else "Record",
                                    fontSize = 11.sp,
                                    color = if (isRecordingKey) Color(0xFF4ADE80) else Color.White
                                )
                            }
                        }
                    }

                    // Screen Touch Coordinate target (for TOUCH_POINT or Accessibility touch fallback)
                    if (actionType == ActionType.TOUCH_POINT || actionType == ActionType.KEY) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = tapXPctText,
                                onValueChange = { tapXPctText = it },
                                label = {
                                    Text(
                                        if (actionType == ActionType.TOUCH_POINT) "Touch X (%)" else "Fallback Tap X (%)",
                                        fontSize = 10.sp
                                    )
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = tapYPctText,
                                onValueChange = { tapYPctText = it },
                                label = {
                                    Text(
                                        if (actionType == ActionType.TOUCH_POINT) "Touch Y (%)" else "Fallback Tap Y (%)",
                                        fontSize = 10.sp
                                    )
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // 3. X expression & Y expression
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = xExpr,
                            onValueChange = { xExpr = it },
                            label = { Text("X expression", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = yExpr,
                            onValueChange = { yExpr = it },
                            label = { Text("Y expression", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // 4. Width (dp) & Height (dp)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = widthText,
                            onValueChange = { widthText = it },
                            label = { Text("Width (dp)", fontSize = 11.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = heightText,
                            onValueChange = { heightText = it },
                            label = { Text("Height (dp)", fontSize = 11.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // 5. Opacity (0-100)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = opacityText,
                            onValueChange = { opacityText = it },
                            label = { Text("Opacity (0–100)", fontSize = 11.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.width(120.dp)
                        )
                        Slider(
                            value = (opacityText.toFloatOrNull() ?: 52f).coerceIn(0f, 100f),
                            onValueChange = { opacityText = it.roundToInt().toString() },
                            valueRange = 0f..100f,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // 6. Background ARGB & Stroke ARGB
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(ArgbColorUtil.parseHexColor(bgArgbText, 0x4D000000)))
                                    .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
                            )
                            Spacer(Modifier.width(6.dp))
                            OutlinedTextField(
                                value = bgArgbText,
                                onValueChange = { bgArgbText = it.uppercase() },
                                label = { Text("Background ARGB", fontSize = 10.sp) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(ArgbColorUtil.parseHexColor(strokeArgbText, 0xFFFFFFFF.toInt())))
                                    .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
                            )
                            Spacer(Modifier.width(6.dp))
                            OutlinedTextField(
                                value = strokeArgbText,
                                onValueChange = { strokeArgbText = it.uppercase() },
                                label = { Text("Stroke ARGB", fontSize = 10.sp) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Corner & Stroke Width + Toggles
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = cornerText,
                            onValueChange = { cornerText = it },
                            label = { Text("Corner (dp)", fontSize = 10.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = strokeWidthText,
                            onValueChange = { strokeWidthText = it },
                            label = { Text("Stroke (dp)", fontSize = 10.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (actionType != ActionType.JOYSTICK && actionType != ActionType.DRAWER) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Toggle Latch", color = Color.White, fontSize = 12.sp)
                                Spacer(Modifier.width(6.dp))
                                Switch(checked = isToggle, onCheckedChange = { isToggle = it })
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Swipeable", color = Color.White, fontSize = 12.sp)
                                Spacer(Modifier.width(6.dp))
                                Switch(checked = isSwipeable, onCheckedChange = { isSwipeable = it })
                            }
                        }
                    }

                    // Drawer Specific Section
                    if (actionType == ActionType.DRAWER) {
                        HorizontalDivider(color = Color(0x22FFFFFF))
                        Text(
                            text = "Drawer Orientation & Sub-Buttons (${drawerChildren.size})",
                            color = Color(0xFF38BDF8),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            listOf("VERTICAL", "HORIZONTAL", "UP", "DOWN", "LEFT", "RIGHT").forEach { ori ->
                                val selected = drawerOrientation.equals(ori, ignoreCase = true)
                                Surface(
                                    color = if (selected) Color(0xFF38BDF8) else Color(0xFF1E293B),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.clickable { drawerOrientation = ori }
                                ) {
                                    Text(
                                        text = ori,
                                        color = if (selected) Color(0xFF0F172A) else Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                        drawerChildren.forEachIndexed { idx, child ->
                            Surface(
                                color = Color(0xFF1A202C),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = "${child.label} · ${KeyCodeCatalog.describeControl(child)}",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { editingDrawerChildIndex = idx },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit item", tint = Color(0xFF38BDF8), modifier = Modifier.size(15.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            drawerChildren = drawerChildren.filterIndexed { i, _ -> i != idx }
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove item", tint = Color(0xFFF87171), modifier = Modifier.size(15.dp))
                                    }
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val nextChild = ControlButtonData(
                                    id = "drw_${System.currentTimeMillis()}_${drawerChildren.size}",
                                    name = "Sub ${drawerChildren.size + 1}",
                                    label = "K${drawerChildren.size + 1}",
                                    keyCode = android.view.KeyEvent.KEYCODE_SPACE,
                                    xFraction = 0f,
                                    yFraction = 0f,
                                    widthDp = draftSnapshot.widthDp,
                                    heightDp = 42f,
                                    bgColorHex = "#55000000",
                                    strokeColorHex = "#FFFFFFFF"
                                )
                                drawerChildren = drawerChildren + nextChild
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Drawer Button", fontSize = 11.sp)
                        }
                    }

                    // Macro Steps Editor
                    if (actionType == ActionType.MACRO) {
                        HorizontalDivider(color = Color(0x22FFFFFF))
                        Text(
                            text = "Macro Steps (${macroSteps.size})",
                            color = Color(0xFFC084FC),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        macroSteps.forEachIndexed { idx, step ->
                            Surface(
                                color = Color(0xFF1A202C),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = "${idx + 1}. ${step.action.name}",
                                        color = Color(0xFFC084FC),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable {
                                            val nextAct = when (step.action) {
                                                MacroStepAction.TAP -> MacroStepAction.DOWN
                                                MacroStepAction.DOWN -> MacroStepAction.UP
                                                MacroStepAction.UP -> MacroStepAction.DELAY
                                                MacroStepAction.DELAY -> MacroStepAction.TAP
                                            }
                                            macroSteps = macroSteps.map {
                                                if (it.id == step.id) it.copy(action = nextAct) else it
                                            }
                                        }
                                    )
                                    if (step.action != MacroStepAction.DELAY) {
                                        OutlinedButton(
                                            onClick = { editingMacroStepId = step.id },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            modifier = Modifier.weight(1f).height(30.dp)
                                        ) {
                                            val desc = if (step.targetType == ActionType.MOUSE_BUTTON) {
                                                when (step.mouseButton) {
                                                    android.view.MotionEvent.BUTTON_SECONDARY -> "SEC / RMB"
                                                    android.view.MotionEvent.BUTTON_TERTIARY -> "MMB"
                                                    else -> "PRI / LMB"
                                                }
                                            } else {
                                                KeyCodeCatalog.labelForKeyCode(step.keyCode)
                                            }
                                            Text(desc, color = Color.White, fontSize = 11.sp, maxLines = 1)
                                        }
                                    } else {
                                        Text("${step.delayMs}ms wait", color = Color(0xFF94A3B8), fontSize = 11.sp, modifier = Modifier.weight(1f))
                                    }
                                    IconButton(
                                        onClick = {
                                            macroSteps = macroSteps.filterNot { it.id == step.id }
                                        },
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove step", tint = Color(0xFFF87171), modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                macroSteps = macroSteps + MacroStep(
                                    action = MacroStepAction.TAP,
                                    targetType = ActionType.KEY,
                                    keyCode = android.view.KeyEvent.KEYCODE_SPACE,
                                    label = "SPACE",
                                    delayMs = 45L
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Macro Step", fontSize = 11.sp)
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                // CANCEL and OK buttons
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("CANCEL", color = Color(0xFF94A3B8), fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val safeW = max(1f, screenW)
                            val safeH = max(1f, screenH)
                            val wDp = draftSnapshot.widthDp
                            val hDp = draftSnapshot.heightDp
                            val evalX = PojavJsonCodec.evaluateDynamicExpression(
                                xExpr,
                                safeW,
                                safeH,
                                wDp,
                                hDp,
                                1f
                            )
                            val evalY = PojavJsonCodec.evaluateDynamicExpression(
                                yExpr,
                                safeW,
                                safeH,
                                wDp,
                                hDp,
                                1f
                            )
                            val nextXFrac = if (xExpr.isNotBlank()) (evalX / safeW).coerceIn(0f, 0.96f) else button.xFraction
                            val nextYFrac = if (yExpr.isNotBlank()) (evalY / safeH).coerceIn(0f, 0.96f) else button.yFraction
                            onApply(
                                draftSnapshot.copy(
                                    xFraction = nextXFrac,
                                    yFraction = nextYFrac
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22C55E))
                    ) {
                        Text("OK", color = Color(0xFF052E16), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showKeyPicker) {
        KeyMappingPickerDialog(
            scope = if (isDrawerChild) KeyPickerScope.DRAWER_CHILD else KeyPickerScope.ALL,
            onSelect = { opt ->
                actionType = opt.actionType
                keyCode = opt.keyCode
                mouseButton = opt.mouseButton
                if (KeyCodeCatalog.shouldAutoFillLabel(nameText)) {
                    nameText = opt.shortLabel
                }
                showKeyPicker = false
            },
            onDismiss = { showKeyPicker = false }
        )
    }

    val macroStepTargetId = editingMacroStepId
    if (macroStepTargetId != null) {
        KeyMappingPickerDialog(
            scope = KeyPickerScope.KEY_OR_MOUSE,
            onSelect = { opt ->
                macroSteps = macroSteps.map { step ->
                    if (step.id == macroStepTargetId) {
                        step.copy(
                            targetType = opt.actionType,
                            keyCode = opt.keyCode,
                            mouseButton = opt.mouseButton,
                            label = opt.shortLabel
                        )
                    } else {
                        step
                    }
                }
                editingMacroStepId = null
            },
            onDismiss = { editingMacroStepId = null }
        )
    }

    val childIdx = editingDrawerChildIndex
    if (childIdx != null && childIdx in drawerChildren.indices) {
        ControlPropertiesOverlayDialog(
            button = drawerChildren[childIdx],
            screenW = screenW,
            screenH = screenH,
            isDrawerChild = true,
            onApply = { updatedChild ->
                drawerChildren = drawerChildren.mapIndexed { i, c -> if (i == childIdx) updatedChild else c }
                editingDrawerChildIndex = null
            },
            onClone = { clonedChild ->
                drawerChildren = drawerChildren + clonedChild.copy(
                    id = "drw_${System.currentTimeMillis()}",
                    name = "${clonedChild.name} Copy"
                )
                editingDrawerChildIndex = null
            },
            onDelete = { _ ->
                drawerChildren = drawerChildren.filterIndexed { i, _ -> i != childIdx }
                editingDrawerChildIndex = null
            },
            onDismiss = { editingDrawerChildIndex = null }
        )
    }
}

@Composable
private fun KeyMappingPickerDialog(
    scope: KeyPickerScope = KeyPickerScope.ALL,
    onSelect: (KeyCodeCatalog.KeyOption) -> Unit,
    onDismiss: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<KeyCategory?>(null) }
    val filtered = remember(search, selectedCategory, scope) {
        KeyCodeCatalog.filter(search, selectedCategory, scope)
    }

    OverlayModalBackdrop(onDismiss = onDismiss) {
        Surface(
            color = Color(0xF8131720),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, Color(0x44FFFFFF)),
            modifier = Modifier
                .widthIn(min = 300.dp, max = 460.dp)
                .fillMaxWidth(0.90f)
                .heightIn(max = 360.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "Select Key / Action Mapping",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search (e.g. Numpad 7, RCTRL, F12, Insert, [)...", fontSize = 11.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    val allSelected = selectedCategory == null
                    Surface(
                        color = if (allSelected) Color(0xFF22C55E) else Color(0xFF1E293B),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.clickable { selectedCategory = null }
                    ) {
                        Text(
                            text = "All",
                            color = if (allSelected) Color(0xFF052E16) else Color(0xFFCBD5E1),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                    KeyCategory.entries.forEach { cat ->
                        val active = selectedCategory == cat
                        Surface(
                            color = if (active) Color(0xFF22C55E) else Color(0xFF1E293B),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.clickable { selectedCategory = cat }
                        ) {
                            Text(
                                text = cat.label,
                                color = if (active) Color(0xFF052E16) else Color(0xFFCBD5E1),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (filtered.isEmpty()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp)
                        ) {
                            Text(
                                text = "No matching keys found",
                                color = Color(0xFF94A3B8),
                                fontSize = 12.sp
                            )
                            TextButton(onClick = {
                                search = ""
                                selectedCategory = null
                            }) {
                                Text("Reset filters", color = Color(0xFF38BDF8), fontSize = 11.sp)
                            }
                        }
                    } else {
                        filtered.forEach { opt ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelect(opt) }
                                    .padding(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = opt.label,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = opt.keyCodeName,
                                    color = Color(0xFF94A3B8),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp
                                )
                            }
                            HorizontalDivider(color = Color(0x16FFFFFF))
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("CANCEL", color = Color(0xFF94A3B8))
                    }
                }
            }
        }
    }
}
