package com.callfreeze.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.callfreeze.app.core.DevicePresetDetector
import com.callfreeze.app.core.PresetId
import com.callfreeze.app.util.AppLogger
import com.sachinmandawi.themes.AppThemePalette
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LogsScreen(
    selectedPreset: PresetId,
    presetIsAuto: Boolean,
    keep5gNr: Boolean,
    carrierOverride: Boolean,
    onSelectPreset: (PresetId?) -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = AppThemePalette
    val logs by AppLogger.logsFlow.collectAsState()
    val detected = remember { DevicePresetDetector.detectCurrent() }
    var expandedPreset by remember { mutableStateOf<PresetId?>(selectedPreset) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Detected device banner
        CallFreezeSectionTitle("Device & Preset")
        CallFreezeGroupCard {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${Build.MANUFACTURER} ${Build.MODEL}", color = c.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    CallFreezeBadge(if (presetIsAuto) "Auto" else "Manual", if (presetIsAuto) c.mint else c.accent)
                }
                Text("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · Auto match: ${detected.title}", color = c.muted, fontSize = 11.5.sp)
            }
            CallFreezeGroupDivider(startPadding = 14.dp)
            PresetId.entries.forEachIndexed { idx, preset ->
                val isSelected = selectedPreset == preset
                val isOpen = expandedPreset == preset
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            doVibrate(context, 18L)
                            expandedPreset = if (isOpen) null else preset
                            onSelectPreset(if (preset == detected) null else preset)
                        }
                        .padding(horizontal = 14.dp, vertical = 11.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                preset.title,
                                color = if (isSelected) c.accent else c.text,
                                fontSize = 13.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                            )
                            Text(preset.description, color = c.muted, fontSize = 11.sp, lineHeight = 14.sp)
                        }
                        CallFreezeBadge(
                            if (isSelected) "Active" else preset.badge,
                            if (isSelected) c.accent else c.muted
                        )
                    }
                    if (isOpen) {
                        Spacer(Modifier.height(8.dp))
                        val onCmds = DevicePresetDetector.previewOnCommands(preset, 0, keep5gNr, carrierOverride)
                        val offCmds = DevicePresetDetector.previewOffCommands(preset, 0)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0F172A))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text("ON (SIM 1)", color = Color(0xFF38BDF8), fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            onCmds.forEach { Text(it, color = Color(0xFFE2E8F0), fontSize = 10.sp, fontFamily = FontFamily.Monospace) }
                            Spacer(Modifier.height(4.dp))
                            Text("OFF / RESTORE", color = Color(0xFF34D399), fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            offCmds.forEach { Text(it, color = Color(0xFFE2E8F0), fontSize = 10.sp, fontFamily = FontFamily.Monospace) }
                        }
                    }
                }
                if (idx < PresetId.entries.lastIndex) CallFreezeGroupDivider(startPadding = 14.dp)
            }
        }

        // Command Log
        CallFreezeSectionTitle("Command & Restore Log (${logs.size})")
        CallFreezeGroupCard {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            scope.launch {
                                val report = AppLogger.getFormattedDiagnosticReport(context)
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("CallFreeze Diagnostics", report))
                                onToast("Diagnostic report copied")
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Copy Report", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            AppLogger.clearLogs()
                            onToast("Logs cleared")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = c.surface2, contentColor = c.text),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Clear", fontSize = 12.5.sp)
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF0F172A))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (logs.isEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Terminal, null, tint = Color(0xFF64748B), modifier = Modifier.size(15.dp))
                            Text("No shell commands run yet.", color = Color(0xFF94A3B8), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        }
                    } else {
                        val fmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
                        logs.asReversed().take(80).forEach { entry ->
                            val tint = when (entry.level) {
                                "ERROR" -> Color(0xFFFCA5A5)
                                "WARN" -> Color(0xFFFCD34D)
                                else -> Color(0xFFE2E8F0)
                            }
                            Text(
                                "[${fmt.format(Date(entry.timestamp))}] [${entry.tag}] ${entry.message}",
                                color = tint,
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}
