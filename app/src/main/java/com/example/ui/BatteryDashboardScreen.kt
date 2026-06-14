package com.example.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ChargeHistory
import com.example.data.BatteryTrigger
import com.example.service.BatteryAlarmService
import com.example.ui.theme.MinimalBg
import com.example.ui.theme.PrimaryViolet
import com.example.ui.theme.VioletContainer
import com.example.ui.theme.DeepIndigoText
import com.example.ui.theme.ObsidianText
import com.example.ui.theme.MediumPurpleGray
import com.example.ui.theme.GrayTrack
import com.example.ui.theme.LavenderCard
import com.example.ui.theme.CardBorder
import com.example.ui.theme.WarningBg
import com.example.ui.theme.WarningText
import com.example.ui.theme.WarningBorder
import com.example.ui.theme.PureWhite
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatteryDashboardScreen(
    viewModel: BatteryViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val boundService by viewModel.boundService.collectAsState()
    val isServiceActive by viewModel.isServiceActive.collectAsState()
    val isAlarmRinging by viewModel.isAlarmRinging.collectAsState()

    // Battery state either from bound service or local fallback
    val batteryState = if (isServiceActive && boundService != null) {
        boundService!!.batteryStatus.collectAsState().value
    } else {
        viewModel.fallbackBatteryState.collectAsState().value
    }

    // Editable configurations
    val targetPercentage by viewModel.targetPercentage.collectAsState()
    val isRingtoneEnabled by viewModel.isRingtoneEnabled.collectAsState()
    val isVoiceEnabled by viewModel.isVoiceEnabled.collectAsState()
    val repeatAlarm by viewModel.repeatAlarm.collectAsState()
    val vibrateEnabled by viewModel.vibrateEnabled.collectAsState()
    val gradualVolume by viewModel.gradualVolume.collectAsState()
    val voiceLanguage by viewModel.voiceLanguage.collectAsState()
    val voiceVolume by viewModel.voiceVolume.collectAsState()
    val voiceText by viewModel.voiceText.collectAsState()
    val ringtoneTitle by viewModel.selectedRingtoneTitle.collectAsState()

    // History logs
    val historyLogs by viewModel.chargeHistory.collectAsState()
    val isTutorialCompleted by viewModel.isTutorialCompleted.collectAsState()

    // Sync title initially
    LaunchedEffect(Unit) {
        viewModel.resolveRingtoneTitle(viewModel.targetPercentage.value.toString(), context) // sync
        viewModel.syncServiceActiveState(context)
    }

    if (!isTutorialCompleted) {
        OnboardingTutorialDialog(
            onDismiss = { viewModel.setTutorialCompleted(true) }
        )
    }

    // Standard Android alarm picking launcher
    val ringtonePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = result.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            if (uri != null) {
                viewModel.setSelectedRingtone(uri.toString(), context)
            }
        }
    }

    Scaffold(
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MinimalBg)
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Text(
                            text = "Battery Shield",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = ObsidianText,
                                letterSpacing = (-0.5).sp
                            )
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (isServiceActive) Color(0xFF2E7D32) else MediumPurpleGray)
                            )
                            Text(
                                text = if (isServiceActive) "Monitoring Active" else "Monitoring Idle",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MediumPurpleGray,
                                    letterSpacing = 0.5.sp
                                )
                            )
                        }
                    }
                    // Row of Action buttons: help walkthrough + test alarm speaker
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { viewModel.setTutorialCompleted(false) },
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(50))
                                .background(VioletContainer)
                        ) {
                            Icon(
                                imageVector = Icons.Default.HelpOutline,
                                contentDescription = "View Help Tutorial",
                                tint = DeepIndigoText,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        IconButton(
                            onClick = { viewModel.triggerTestAlert() },
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(50))
                                .background(VioletContainer)
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = "Test Alert Output",
                                tint = DeepIndigoText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        },
        containerColor = MinimalBg,
        modifier = modifier.fillMaxSize()
    ) { paddingValues ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                top = paddingValues.calculateTopPadding() + 8.dp,
                end = 16.dp,
                bottom = 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {

            // 1. Live Visualizer Card
            item {
                LiveBatteryVisualizer(
                    state = batteryState,
                    isMonitoring = isServiceActive,
                    isAlarmRinging = isAlarmRinging,
                    onDismissAlarm = { viewModel.dismissActiveAlarm() }
                )
            }

            // Warning Alert Box for manufacturers battery restrictions
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = WarningBg),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, WarningBorder, RoundedCornerShape(20.dp))
                        .clickable {
                            try {
                                val intent = Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                // fallback gracefully
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Optimize Warning",
                            tint = WarningText,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Battery optimization active. Tap here to allow unrestricted background execution for 100% voice/alarm reliability.",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = WarningText,
                                lineHeight = 14.sp
                            )
                        }
                    }
                }
            }

            // 2. Monitoring Guard Start Controller
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = LavenderCard),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.border(1.dp, CardBorder, RoundedCornerShape(24.dp))
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Guard Monitoring Service",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ObsidianText
                                )
                                Text(
                                    text = if (isServiceActive) "Actively protecting your battery life" else "Service stopped. Background alert is idle.",
                                    fontSize = 12.sp,
                                    color = if (isServiceActive) PrimaryViolet else MediumPurpleGray
                                )
                            }
                            Switch(
                                checked = isServiceActive,
                                onCheckedChange = { viewModel.toggleMonitoringService(context) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = PureWhite,
                                    checkedTrackColor = PrimaryViolet,
                                    uncheckedThumbColor = MediumPurpleGray,
                                    uncheckedTrackColor = GrayTrack
                                ),
                                modifier = Modifier.testTag("guard_switch")
                            )
                        }
                    }
                }
            }

            // 3. Custom Advanced Battery Triggers Card
            item {
                val batteryTriggers by viewModel.batteryTriggers.collectAsState()
                var showAddTriggerDialog by remember { mutableStateOf(false) }

                Card(
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, CardBorder, RoundedCornerShape(24.dp))
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "CUSTOM MONITOR TRIGGERS",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = PrimaryViolet,
                                letterSpacing = 1.sp
                            )
                            IconButton(
                                onClick = { showAddTriggerDialog = true },
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(VioletContainer)
                            ) {
                                Icon(Icons.Default.Add, "Add Trigger", tint = PrimaryViolet, modifier = Modifier.size(18.dp))
                            }
                        }
                        
                        Text(
                            text = "Define multiple custom charge and drop limit warnings.",
                            fontSize = 11.sp,
                            color = MediumPurpleGray,
                            modifier = Modifier.padding(bottom = 10.dp)
                        )

                        if (batteryTriggers.isEmpty()) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp)
                            ) {
                                Text(
                                    text = "No custom thresholds set.",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MediumPurpleGray
                                )
                                Text(
                                    text = "Tap the [+] icon to configure threshold warnings.",
                                    fontSize = 10.sp,
                                    color = MediumPurpleGray
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                batteryTriggers.sortedWith(compareBy({ it.type }, { it.percentage })).forEach { trigger ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(MinimalBg)
                                            .border(1.dp, CardBorder, RoundedCornerShape(16.dp))
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Precise level circular badge
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(50))
                                                .background(if (trigger.type == "LOW_BATTERY") Color(0xFFFFEBEE) else Color(0xFFE3F2FD)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "${trigger.percentage}%",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = if (trigger.type == "LOW_BATTERY") Color(0xFFC62828) else Color(0xFF1565C0)
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(8.dp))

                                        // Left texts indicating Type & Config options
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = if (trigger.type == "LOW_BATTERY") Icons.Default.BatteryAlert else Icons.Default.BatteryChargingFull,
                                                    contentDescription = null,
                                                    tint = if (trigger.type == "LOW_BATTERY") Color(0xFFC62828) else Color(0xFF1565C0),
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = if (trigger.type == "LOW_BATTERY") "Low Battery drop" else "Charge limit rise",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = ObsidianText
                                                )
                                            }
                                            
                                            Text(
                                                text = buildString {
                                                    append("Alerts: ")
                                                    if (trigger.isVoiceEnabled) append("Voice")
                                                    if (trigger.isVoiceEnabled && trigger.isToneEnabled) append("+")
                                                    if (trigger.isToneEnabled) append("Sound")
                                                    if (!trigger.isVoiceEnabled && !trigger.isToneEnabled) append("None")
                                                },
                                                fontSize = 10.sp,
                                                color = MediumPurpleGray
                                            )
                                        }

                                        // Action controls: toggle individual Voice/Ringtone, toggle Switch, or delete trigger
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            // Voice speech switcher
                                            IconButton(
                                                onClick = { viewModel.updateTrigger(trigger.copy(isVoiceEnabled = !trigger.isVoiceEnabled)) },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.RecordVoiceOver,
                                                    contentDescription = "Voice speech trigger limit",
                                                    tint = if (trigger.isVoiceEnabled) PrimaryViolet else MediumPurpleGray.copy(alpha = 0.4f),
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }

                                            // Ringtone sound switcher
                                            IconButton(
                                                onClick = { viewModel.updateTrigger(trigger.copy(isToneEnabled = !trigger.isToneEnabled)) },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.MusicNote,
                                                    contentDescription = "Ringtone trigger limit override",
                                                    tint = if (trigger.isToneEnabled) PrimaryViolet else MediumPurpleGray.copy(alpha = 0.4f),
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }

                                            // Master trigger active state switcher
                                            Switch(
                                                checked = trigger.isEnabled,
                                                onCheckedChange = { viewModel.updateTrigger(trigger.copy(isEnabled = it)) },
                                                colors = SwitchDefaults.colors(
                                                    checkedThumbColor = PureWhite,
                                                    checkedTrackColor = PrimaryViolet,
                                                    uncheckedThumbColor = MediumPurpleGray,
                                                    uncheckedTrackColor = GrayTrack
                                                ),
                                                modifier = Modifier.scale(0.75f).testTag("trigger_switch_${trigger.id}")
                                            )

                                            // Delete button
                                            IconButton(
                                                onClick = { viewModel.deleteTrigger(trigger) },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.DeleteOutline,
                                                    contentDescription = "Delete custom trigger threshold",
                                                    tint = WarningText,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Inline dialog to add new threshold trigger
                if (showAddTriggerDialog) {
                    var inputPercentage by remember { mutableStateOf(80f) }
                    var selectedType by remember { mutableStateOf("HIGH_BATTERY") }

                    AlertDialog(
                        onDismissRequest = { showAddTriggerDialog = false },
                        title = {
                            Text(
                                "Add Threshold Trigger",
                                fontWeight = FontWeight.Bold,
                                color = ObsidianText,
                                fontSize = 16.sp
                            )
                        },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    "Trigger Alert at: ${inputPercentage.toInt()}%",
                                    fontWeight = FontWeight.SemiBold,
                                    color = ObsidianText,
                                    fontSize = 13.sp
                                )
                                Slider(
                                    value = inputPercentage,
                                    onValueChange = { inputPercentage = it },
                                    valueRange = 10f..95f,
                                    steps = 17,
                                    colors = SliderDefaults.colors(
                                        thumbColor = PrimaryViolet,
                                        activeTrackColor = PrimaryViolet,
                                        inactiveTrackColor = GrayTrack
                                    )
                                )

                                Text(
                                    "Trigger Type Condition:",
                                    fontWeight = FontWeight.SemiBold,
                                    color = ObsidianText,
                                    fontSize = 13.sp
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (selectedType == "HIGH_BATTERY") PrimaryViolet else VioletContainer)
                                            .clickable { selectedType = "HIGH_BATTERY" }
                                            .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(
                                                Icons.Default.BatteryChargingFull,
                                                null,
                                                tint = if (selectedType == "HIGH_BATTERY") PureWhite else DeepIndigoText,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                "Charging (Rise)",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (selectedType == "HIGH_BATTERY") PureWhite else DeepIndigoText
                                            )
                                        }
                                    }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (selectedType == "LOW_BATTERY") PrimaryViolet else VioletContainer)
                                            .clickable { selectedType = "LOW_BATTERY" }
                                            .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(
                                                Icons.Default.BatteryAlert,
                                                null,
                                                tint = if (selectedType == "LOW_BATTERY") PureWhite else DeepIndigoText,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                "Low Battery (Drop)",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (selectedType == "LOW_BATTERY") PureWhite else DeepIndigoText
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    viewModel.addTrigger(inputPercentage.toInt(), selectedType)
                                    showAddTriggerDialog = false
                                }
                            ) {
                                Text("Add Trigger", color = PrimaryViolet, fontWeight = FontWeight.Bold)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showAddTriggerDialog = false }) {
                                Text("Cancel", color = MediumPurpleGray)
                            }
                        },
                        shape = RoundedCornerShape(20.dp),
                        containerColor = PureWhite
                    )
                }
            }

            // 3. Settings Control Hub
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.border(1.dp, CardBorder, RoundedCornerShape(24.dp))
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = "ALARM OPTIONS",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryViolet,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        // Target Percentage Slider
                        Text(
                            text = "Target Charge Percentage: $targetPercentage%",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ObsidianText
                        )
                        Slider(
                            value = targetPercentage.toFloat(),
                            onValueChange = { viewModel.setTargetPercentage(it.toInt()) },
                            valueRange = 50f..100f,
                            steps = 50,
                            colors = SliderDefaults.colors(
                                thumbColor = PrimaryViolet,
                                activeTrackColor = PrimaryViolet,
                                inactiveTrackColor = GrayTrack
                            ),
                            modifier = Modifier.testTag("percentage_slider")
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        // Ringtone Alarm Sound Toggle
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(VioletContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.MusicNote, null, tint = DeepIndigoText, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("Ringtone Audio", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = ObsidianText)
                                    Text("Use audio files for alerts", fontSize = 11.sp, color = MediumPurpleGray)
                                }
                            }
                            Switch(
                                checked = isRingtoneEnabled,
                                onCheckedChange = { viewModel.setRingtoneEnabled(it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = PureWhite,
                                    checkedTrackColor = PrimaryViolet,
                                    uncheckedThumbColor = MediumPurpleGray,
                                    uncheckedTrackColor = GrayTrack
                                )
                            )
                        }

                        // Only show ringtone selection if ringtone sound is enabled
                        AnimatedVisibility(visible = isRingtoneEnabled) {
                            Column(modifier = Modifier.padding(start = 46.dp, top = 8.dp, bottom = 8.dp)) {
                                Button(
                                    onClick = {
                                        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Pick Alert Ringtone")
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                                        }
                                        ringtonePickerLauncher.launch(intent)
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = VioletContainer,
                                        contentColor = DeepIndigoText
                                    ),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.FolderOpen, null, tint = DeepIndigoText, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Change: $ringtoneTitle", color = DeepIndigoText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }

                        HorizontalDivider(color = GrayTrack, modifier = Modifier.padding(vertical = 12.dp))

                        // Voice/TTS Alarm Toggle
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(VioletContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.RecordVoiceOver, null, tint = DeepIndigoText, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("Voice Announcement", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = ObsidianText)
                                    Text("Announce via Text-to-Speech", fontSize = 11.sp, color = MediumPurpleGray)
                                }
                            }
                            Switch(
                                checked = isVoiceEnabled,
                                onCheckedChange = { viewModel.setVoiceEnabled(it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = PureWhite,
                                    checkedTrackColor = PrimaryViolet,
                                    uncheckedThumbColor = MediumPurpleGray,
                                    uncheckedTrackColor = GrayTrack
                                )
                            )
                        }

                        // Customize Voice / Language options
                        AnimatedVisibility(visible = isVoiceEnabled) {
                            Column(modifier = Modifier.padding(start = 46.dp, top = 12.dp)) {
                                OutlinedTextField(
                                    value = voiceText,
                                    onValueChange = { viewModel.setVoiceText(it) },
                                    label = { Text("TTS spoken sentence") },
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { keyboardController?.hide() }),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = PrimaryViolet,
                                        unfocusedBorderColor = CardBorder,
                                        focusedLabelColor = PrimaryViolet,
                                        cursorColor = PrimaryViolet
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                // Select TTS Language
                                Text("Speech Language:", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = ObsidianText)
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(vertical = 6.dp)
                                ) {
                                    val langOptions = listOf("en" to "English", "es" to "Spanish", "fr" to "French", "hi" to "Hindi")
                                    langOptions.forEach { (code, title) ->
                                        val isSel = voiceLanguage == code
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (isSel) PrimaryViolet else LavenderCard)
                                                .clickable { viewModel.setVoiceLanguage(code) }
                                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                text = title,
                                                color = if (isSel) PureWhite else ObsidianText,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // Voice volume control
                                Text("Speech Volume: ${(voiceVolume * 100).toInt()}%", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = ObsidianText)
                                Slider(
                                    value = voiceVolume,
                                    onValueChange = { viewModel.setVoiceVolume(it) },
                                    valueRange = 0.1f..1.0f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = PrimaryViolet,
                                        activeTrackColor = PrimaryViolet,
                                        inactiveTrackColor = GrayTrack
                                    )
                                )
                            }
                        }

                        HorizontalDivider(color = GrayTrack, modifier = Modifier.padding(vertical = 12.dp))

                        // Repeated & Vibrations Control
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Continuous repeating alerts", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = ObsidianText)
                            Checkbox(
                                checked = repeatAlarm,
                                onCheckedChange = { viewModel.setRepeatAlarm(it) },
                                colors = CheckboxDefaults.colors(checkedColor = PrimaryViolet, uncheckedColor = MediumPurpleGray)
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Vibrate along with ring", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = ObsidianText)
                            Checkbox(
                                checked = vibrateEnabled,
                                onCheckedChange = { viewModel.setVibrateEnabled(it) },
                                colors = CheckboxDefaults.colors(checkedColor = PrimaryViolet, uncheckedColor = MediumPurpleGray)
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Gradual / Fade-in alert volume", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = ObsidianText)
                            Checkbox(
                                checked = gradualVolume,
                                onCheckedChange = { viewModel.setGradualVolume(it) },
                                colors = CheckboxDefaults.colors(checkedColor = PrimaryViolet, uncheckedColor = MediumPurpleGray)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Test Audio Alert Button
                        Button(
                            onClick = { viewModel.triggerTestAlert() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PrimaryViolet,
                                contentColor = PureWhite
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("test_alert_button")
                        ) {
                            Icon(Icons.Default.VolumeUp, null, tint = PureWhite)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("TEST ALERT SPEAKER", color = PureWhite, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 4. Charge Logging Section
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "CHARGING EVENTS HISTORY",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryViolet,
                        letterSpacing = 1.sp
                    )
                    if (historyLogs.isNotEmpty()) {
                        Text(
                            text = "Clear logs",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WarningText,
                            modifier = Modifier
                                .clickable { viewModel.clearLogHistory() }
                                .padding(4.dp)
                        )
                    }
                }
            }

            if (historyLogs.isEmpty()) {
                item {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = "Empty History",
                            tint = MediumPurpleGray,
                            modifier = Modifier.size(50.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "No charging records yet.\nPlug in your charger to register a session.",
                            fontSize = 13.sp,
                            color = MediumPurpleGray,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                items(historyLogs.take(15)) { log ->
                    HistoryLogItem(log = log)
                }
            }
        }
    }
}

@Composable
fun LiveBatteryVisualizer(
    state: BatteryAlarmService.BatteryState,
    isMonitoring: Boolean,
    isAlarmRinging: Boolean,
    onDismissAlarm: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = if (isAlarmRinging) 1.0f else 1.0f,
        targetValue = if (isAlarmRinging) 1.15f else 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = PerfectWhitePlaceholderFix),
        shape = RoundedCornerShape(28.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CardBorder, RoundedCornerShape(28.dp))
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(20.dp)
        ) {
            val statusLabel = if (isAlarmRinging) "⚠️ ALARM RINGING" else if (isMonitoring) "MONITORING ACTIVE" else "MONITORING PAUSED"
            val statusColor = if (isAlarmRinging) WarningText else if (isMonitoring) Color(0xFF2E7D32) else MediumPurpleGray
            
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(statusColor.copy(alpha = 0.12f))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = statusLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = statusColor,
                    letterSpacing = 1.sp,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            
            Spacer(modifier = Modifier.height(20.dp))

            // Pulse graphic around the ring
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .size(195.dp)
                        .alpha(if (isAlarmRinging) pulseScale else 1f)
                ) {
                    val strokePx = 14.dp.toPx()
                    // Track circle background
                    drawCircle(
                        color = GrayTrack,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                    // Progress active path
                    drawArc(
                        color = if (isAlarmRinging) Color(0xFFD32F2F) else if (state.isPlugged) Color(0xFF2E7D32) else PrimaryViolet,
                        startAngle = -90f,
                        sweepAngle = (state.percentage / 100f) * 360f,
                        useCenter = false,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }

                // Inner Stats Layer - Clean text stack matching html
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(16.dp)
                ) {
                    val formattedPct = buildAnnotatedString {
                        withStyle(style = SpanStyle(fontWeight = FontWeight.Bold, fontSize = 54.sp, color = ObsidianText, letterSpacing = (-1.5).sp)) {
                            append("${state.percentage}")
                        }
                        withStyle(style = SpanStyle(fontWeight = FontWeight.Medium, fontSize = 24.sp, color = MediumPurpleGray)) {
                            append("%")
                        }
                    }
                    Text(text = formattedPct)

                    Spacer(modifier = Modifier.height(2.dp))

                    // Real-time metrics
                    val currentText = if (state.isPlugged) {
                        val sign = if (state.currentNowMa >= 0) "+" else ""
                        "$sign${state.currentNowMa} mA"
                    } else {
                        "${state.currentNowMa} mA"
                    }
                    val currentTint = if (state.isPlugged) Color(0xFF2E7D32) else Color(0xFFC62828)

                    Text(
                        text = "$currentText (${String.format(Locale.getDefault(), "%.1f", state.watts)}W)",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = currentTint
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = state.status.lowercase(Locale.getDefault())
                            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MediumPurpleGray,
                        fontStyle = FontStyle.Italic
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Highlight Charging Speed & Estimated time remaining
            if (state.isPlugged) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = VioletContainer.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.FlashOn,
                            contentDescription = "Charge Time Estimation",
                            tint = PrimaryViolet,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        
                        val chargeTimeDisplay = if (state.chargeTimeRemainingMs > 0) {
                            val hours = state.chargeTimeRemainingMs / (1000 * 60 * 60)
                            val minutes = (state.chargeTimeRemainingMs / (1000 * 60)) % 60
                            if (hours > 0) {
                                "~${hours}h ${minutes}m remaining to full"
                            } else {
                                "~${minutes} mins remaining to full"
                            }
                        } else {
                            "Calculating charging speed..."
                        }

                        Text(
                            text = chargeTimeDisplay,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = DeepIndigoText
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            // Condensed parameters grid
            Row(
                horizontalArrangement = Arrangement.SpaceAround,
                modifier = Modifier.fillMaxWidth()
            ) {
                ParamColumn(title = "TEMP", value = "${state.temperatureCelsius}°C", icon = Icons.Default.Thermostat)
                ParamColumn(title = "VOLTAGE", value = "${String.format(Locale.getDefault(), "%.2f", state.voltageVolts)}V", icon = Icons.Default.OfflineBolt)
                ParamColumn(title = "SOURCE", value = state.chargingSource, icon = Icons.Default.FlashOn)
            }

            // Dismiss critical action button
            AnimatedVisibility(visible = isAlarmRinging) {
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onDismissAlarm,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WarningBg,
                        contentColor = WarningText
                    ),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, WarningBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("dismiss_alarm_button")
                ) {
                    Icon(Icons.Default.AlarmOff, null, tint = WarningText)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "DISMISS ALARM",
                        color = WarningText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

private val PerfectWhitePlaceholderFix = Color(0xFFFFFFFF)

@Composable
fun ParamColumn(title: String, value: String, icon: ImageVector) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = PrimaryViolet, modifier = Modifier.size(13.dp))
            Spacer(modifier = Modifier.width(3.dp))
            Text(title, fontSize = 11.sp, color = MediumPurpleGray, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(value, fontSize = 14.sp, color = ObsidianText, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun HistoryLogItem(log: ChargeHistory) {
    Card(
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CardBorder, RoundedCornerShape(16.dp))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
        ) {
            val pair = when (log.eventType) {
                "CONNECTED" -> Icons.Default.Power to Color(0xFF2E7D32)
                "DISCONNECTED" -> Icons.Default.PowerOff to MediumPurpleGray
                else -> Icons.Default.Warning to WarningText
            }
            val icon = pair.first
            val color = pair.second

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(color.copy(alpha = 0.12f))
                    .padding(8.dp)
            ) {
                Icon(imageVector = icon, contentDescription = log.eventType, tint = color, modifier = Modifier.size(16.dp))
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = log.details,
                    fontSize = 13.sp,
                    color = ObsidianText,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = SimpleDateFormat("MMM dd, HH:mm:ss", Locale.getDefault()).format(Date(log.timestamp)),
                    fontSize = 11.sp,
                    color = MediumPurpleGray
                )
            }

            Text(
                text = "${log.batteryLevel}%",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = color
            )
        }
    }
}

@Composable
fun OnboardingTutorialDialog(
    onDismiss: () -> Unit
) {
    var currentPage by remember { mutableStateOf(0) }
    val totalPages = 4

    AlertDialog(
        onDismissRequest = onDismiss,
        title = null,
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header badge
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(50))
                        .background(VioletContainer),
                    contentAlignment = Alignment.Center
                ) {
                    val icon = when (currentPage) {
                        0 -> Icons.Default.Shield
                        1 -> Icons.Default.BatteryAlert
                        2 -> Icons.Default.RecordVoiceOver
                        else -> Icons.Default.Security
                    }
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = PrimaryViolet,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Page Contents
                when (currentPage) {
                    0 -> {
                        Text(
                            text = "Welcome to Battery Shield!",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = ObsidianText,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Protect your device's lifespan seamlessly. This tool runs 100% offline, guaranteeing your battery telemetry remains completely private to you.",
                            fontSize = 13.sp,
                            color = MediumPurpleGray,
                            textAlign = TextAlign.Center,
                            lineHeight = 18.sp
                        )
                    }
                    1 -> {
                        Text(
                            text = "Configure Alert Thresholds",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = ObsidianText,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Set multiple custom targets. We recommend 20% for Low Battery drop alerts, and 85% for High Charging limit rise alarms to maximize long-term lithium cell health.",
                            fontSize = 13.sp,
                            color = MediumPurpleGray,
                            textAlign = TextAlign.Center,
                            lineHeight = 18.sp
                        )
                    }
                    2 -> {
                        Text(
                            text = "Customize Audio Feedback",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = ObsidianText,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Adjust speech volume, formulate customized voice announcements, or enable continuous ringtones with vibration feedback. You are in total control of the Shield output.",
                            fontSize = 13.sp,
                            color = MediumPurpleGray,
                            textAlign = TextAlign.Center,
                            lineHeight = 18.sp
                        )
                    }
                    3 -> {
                        Text(
                            text = "Keep Shield Online",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = ObsidianText,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Android background system rules can delay or prevent background monitors. Grant unrestricted background battery exemption priority in system settings, enabling 100% stable alerts.",
                            fontSize = 13.sp,
                            color = MediumPurpleGray,
                            textAlign = TextAlign.Center,
                            lineHeight = 18.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Progress Indicators Dot row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (i in 0 until totalPages) {
                        Box(
                            modifier = Modifier
                                .size(width = if (currentPage == i) 16.dp else 6.dp, height = 6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (currentPage == i) PrimaryViolet else GrayTrack)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (currentPage < totalPages - 1) {
                        currentPage++
                    } else {
                        onDismiss()
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryViolet,
                    contentColor = PureWhite
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(if (currentPage < totalPages - 1) "Next" else "Let's Protect!")
            }
        },
        dismissButton = {
            if (currentPage > 0) {
                TextButton(onClick = { currentPage-- }) {
                    Text("Back", color = MediumPurpleGray)
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("Skip", color = MediumPurpleGray)
                }
            }
        },
        shape = RoundedCornerShape(24.dp),
        containerColor = PureWhite
    )
}
