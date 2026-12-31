package com.callfreeze.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.callfreeze.app.R
import com.callfreeze.app.core.DevicePresetDetector
import com.callfreeze.app.core.PresetId
import com.callfreeze.app.util.AppLogger
import com.sachinmandawi.themes.AppThemePalette
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class PresetsSegment { PRESETS, LOGS }

@Composable
fun PresetsScreen(
    selectedPreset: PresetId,
    presetIsAuto: Boolean,
    keep5gNr: Boolean,
    carrierOverride: Boolean,
    openLogsSeq: Int = 0,
    logsOpenedFromHome: Boolean = false,
    onBackToHomeFromLogs: () -> Unit = {},
    onSelectPreset: (PresetId?) -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = AppThemePalette
    val logs by AppLogger.logsFlow.collectAsState()
    val detected = remember { DevicePresetDetector.detectCurrent() }
    var segment by remember { mutableStateOf(if (openLogsSeq > 0) PresetsSegment.LOGS else PresetsSegment.PRESETS) }
    var expandedPreset by remember { mutableStateOf<PresetId?>(null) }

    LaunchedEffect(openLogsSeq) {
        if (openLogsSeq > 0) segment = PresetsSegment.LOGS
    }

    BackHandler(enabled = segment == PresetsSegment.LOGS || expandedPreset != null) {
        if (segment == PresetsSegment.LOGS) {
            doVibrate(context, 16L)
            if (logsOpenedFromHome) onBackToHomeFromLogs()
            else segment = PresetsSegment.PRESETS
        } else if (expandedPreset != null) {
            doVibrate(context, 14L)
            expandedPreset = null
        }
    }

    val deviceTitle = remember {
        val mfg = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        if (mfg.isBlank() || model.startsWith(mfg, ignoreCase = true)) model
        else "${mfg.replaceFirstChar { it.uppercase() }} $model"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hero Auto-Matched Device Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(themeCardBg())
                .border(1.2.dp, c.accent.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(c.pillActive),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhoneAndroid,
                        contentDescription = null,
                        tint = c.accent,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        text = deviceTitle,
                        color = c.text,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                        color = c.muted,
                        fontSize = 11.5.sp
                    )
                }
                CallFreezeBadge(
                    text = if (presetIsAuto) "Auto Match" else "Manual",
                    tint = if (presetIsAuto) c.mint else c.accent
                )
            }

            Spacer(Modifier.height(10.dp))
            CallFreezeGroupDivider(startPadding = 0.dp, endPadding = 0.dp)
            Spacer(Modifier.height(9.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(modifier = Modifier.weight(1f)) {
                    Text("Active: ", color = c.muted, fontSize = 11.5.sp)
                    Text(
                        text = selectedPreset.title,
                        color = c.text,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                if (presetIsAuto) {
                    Text(
                        text = "Safe",
                        color = c.mint,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(c.pillActive)
                            .clickable {
                                doVibrate(context, 20L)
                                onSelectPreset(null)
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Reset Auto",
                            color = c.accent,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Clean Segmented Switch: Presets | Activity Log (N)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(themeCardBg())
                .border(1.dp, c.lineSoft, RoundedCornerShape(16.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SegmentButton(
                label = "Presets",
                selected = segment == PresetsSegment.PRESETS,
                onClick = {
                    doVibrate(context, 16L)
                    segment = PresetsSegment.PRESETS
                },
                modifier = Modifier.weight(1f)
            )
            SegmentButton(
                label = "Logs (${logs.size})",
                selected = segment == PresetsSegment.LOGS,
                onClick = {
                    doVibrate(context, 16L)
                    segment = PresetsSegment.LOGS
                },
                modifier = Modifier.weight(1f)
            )
        }

        if (segment == PresetsSegment.PRESETS) {
            CallFreezeSectionTitle("Device Presets")
            CallFreezeGroupCard {
                PresetId.entries.forEachIndexed { idx, preset ->
                    val isSelected = selectedPreset == preset
                    val isExpanded = expandedPreset == preset
                    val badgeTint = when (preset) {
                        PresetId.XIAOMI_HYPEROS -> c.mint
                        PresetId.STOCK_PIXEL -> c.cyan
                        PresetId.SAMSUNG_ONE_UI -> c.amber
                        PresetId.ONEPLUS_OXYGENOS, PresetId.VIVO_ORIGINOS -> c.violet
                        PresetId.UNIVERSAL -> c.accent
                        PresetId.LEGACY_ANDROID_9_11 -> c.muted
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isSelected) c.pillActive.copy(alpha = if (c.isDark) 0.42f else 0.55f) else Color.Transparent)
                            .clickable {
                                doVibrate(context, 20L)
                                onSelectPreset(if (preset == detected) null else preset)
                            }
                            .padding(horizontal = 14.dp, vertical = 13.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            PresetBrandLogo(preset = preset)
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = preset.title,
                                    color = c.text,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = preset.description,
                                    color = c.muted,
                                    fontSize = 11.5.sp,
                                    lineHeight = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(7.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(iconTintBg(badgeTint, c.isDark))
                                            .padding(horizontal = 9.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = preset.badge,
                                            color = badgeTint,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(c.surface2)
                                            .border(1.dp, c.lineSoft, CircleShape)
                                            .clickable {
                                                doVibrate(context, 14L)
                                                expandedPreset = if (isExpanded) null else preset
                                            }
                                            .padding(horizontal = 9.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = if (isExpanded) "Hide commands" else "Commands",
                                            color = c.muted,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                        Icon(
                                            imageVector = if (isExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                            contentDescription = null,
                                            tint = c.muted,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                            // Radio check circle centered cleanly on every card
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) c.accent else Color.Transparent)
                                    .border(
                                        width = if (isSelected) 0.dp else 1.8.dp,
                                        color = if (isSelected) Color.Transparent else c.line,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = c.onAccent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }

                        if (isExpanded) {
                            Spacer(Modifier.height(10.dp))
                            val onCmds = DevicePresetDetector.previewOnCommands(preset, 0, keep5gNr, carrierOverride)
                            val offCmds = DevicePresetDetector.previewOffCommands(preset, 0)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(Color(0xFF0F172A))
                                    .horizontalScroll(rememberScrollState())
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    "ON COMMANDS (SIM 1)",
                                    color = Color(0xFF38BDF8),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    softWrap = false
                                )
                                onCmds.forEach {
                                    Text(it, color = Color(0xFFE2E8F0), fontSize = 10.5.sp, fontFamily = FontFamily.Monospace, softWrap = false)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "OFF / RESTORE",
                                    color = Color(0xFF34D399),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    softWrap = false
                                )
                                offCmds.forEach {
                                    Text(it, color = Color(0xFFE2E8F0), fontSize = 10.5.sp, fontFamily = FontFamily.Monospace, softWrap = false)
                                }
                            }
                        }
                    }
                    if (idx < PresetId.entries.lastIndex) CallFreezeGroupDivider(startPadding = 68.dp)
                }
            }
        } else {
            CallFreezeSectionTitle("Activity Logs")
            CallFreezeGroupCard {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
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
                            .clip(RoundedCornerShape(15.dp))
                            .background(Color(0xFF0B1220))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (logs.isEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Terminal, null, tint = Color(0xFF64748B), modifier = Modifier.size(15.dp))
                                Text(
                                    "No logs yet",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace
                                )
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
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun SegmentButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = AppThemePalette
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) c.pillActive else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) c.accent else c.muted,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PresetBrandLogo(preset: PresetId) {
    if (preset == PresetId.XIAOMI_HYPEROS) {
        Box(
            modifier = Modifier.size(42.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(29.dp)
                    .height(20.dp)
                    .background(Color.White)
            )
            Icon(
                painter = painterResource(R.drawable.ic_brand_xiaomi),
                contentDescription = "Xiaomi",
                tint = Color(0xFFFF6900),
                modifier = Modifier.fillMaxSize()
            )
        }
        return
    }

    val (resId, bgColor, logoWidth) = when (preset) {
        PresetId.STOCK_PIXEL -> Triple(R.drawable.ic_brand_google, Color(0xFF4285F4), 23.dp)
        PresetId.SAMSUNG_ONE_UI -> Triple(R.drawable.ic_brand_samsung, Color(0xFF1428A0), 36.dp)
        PresetId.ONEPLUS_OXYGENOS -> Triple(R.drawable.ic_brand_oneplus, Color(0xFFF50514), 25.dp)
        PresetId.VIVO_ORIGINOS -> Triple(R.drawable.ic_brand_vivo, Color(0xFF415FFF), 35.dp)
        PresetId.UNIVERSAL -> Triple(R.drawable.ic_brand_android, Color(0xFF1EA85B), 27.dp)
        PresetId.LEGACY_ANDROID_9_11 -> Triple(R.drawable.ic_brand_android, Color(0xFF64748B), 27.dp)
        PresetId.XIAOMI_HYPEROS -> Triple(R.drawable.ic_brand_xiaomi, Color(0xFFFF6900), 42.dp)
    }

    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(resId),
            contentDescription = preset.title,
            colorFilter = ColorFilter.tint(Color.White),
            contentScale = ContentScale.Fit,
            modifier = Modifier.width(logoWidth)
        )
    }
}
