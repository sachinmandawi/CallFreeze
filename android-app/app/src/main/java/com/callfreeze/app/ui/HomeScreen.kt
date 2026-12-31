package com.callfreeze.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PhoneDisabled
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.callfreeze.app.core.FreezeUiState
import com.callfreeze.app.core.SimInfo
import com.callfreeze.app.core.SimSlotMode
import com.callfreeze.app.util.ScheduleLogic
import com.sachinmandawi.themes.AppThemePalette
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    uiState: FreezeUiState,
    simInfos: List<SimInfo>,
    selectedSimMode: SimSlotMode,
    timerMinutes: Int,
    keep5gNr: Boolean,
    carrierOverride: Boolean,
    presetTitle: String,
    onToggleFreeze: () -> Unit,
    onSelectSimMode: (SimSlotMode) -> Unit,
    onSelectTimerMinutes: (Int) -> Unit,
    onToggleKeep5gNr: (Boolean) -> Unit,
    onToggleCarrierOverride: (Boolean) -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenLogs: () -> Unit,
    onForceRestore: () -> Unit
) {
    val context = LocalContext.current
    val c = AppThemePalette

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(uiState.isActive, uiState.autoOffAtMillis) {
        if (uiState.isActive) {
            while (true) {
                nowMs = System.currentTimeMillis()
                delay(1000L)
            }
        }
    }

    val elapsedText = remember(uiState.isActive, uiState.startedAtMillis, nowMs) {
        if (!uiState.isActive || uiState.startedAtMillis <= 0L) ""
        else {
            val secs = ((nowMs - uiState.startedAtMillis).coerceAtLeast(0L)) / 1000L
            String.format("%02d:%02d", secs / 60L, secs % 60L)
        }
    }
    val countdownText = remember(uiState.isActive, uiState.autoOffAtMillis, nowMs) {
        val left = uiState.autoOffAtMillis - nowMs
        if (!uiState.isActive || uiState.autoOffAtMillis <= 0L || left <= 0L) ""
        else ScheduleLogic.formatRemainingDuration(left)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Reboot restore warning banner if snapshot survived restart
        if (uiState.needsRebootRestore) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(iconTintBg(c.amber, c.isDark))
                    .border(1.dp, c.amber.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .clickable { onForceRestore() }
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.Warning, null, tint = c.amber, modifier = Modifier.size(20.dp))
                Column(Modifier.weight(1f)) {
                    Text("Phone restarted while active", color = c.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("Tap to restore your exact original network & VoLTE.", color = c.muted, fontSize = 11.5.sp)
                }
                Icon(Icons.Rounded.Refresh, null, tint = c.amber, modifier = Modifier.size(18.dp))
            }
        }

        // CleanBar-style Hero Card
        FreezeHeroCard(
            uiState = uiState,
            elapsedText = elapsedText,
            countdownText = countdownText,
            keep5gPreview = keep5gNr,
            onToggle = {
                doVibrate(context, 40L)
                if (uiState.backendLabel == "No Access") onOpenPermissions() else onToggleFreeze()
            }
        )

        // SIM Slot Selection
        CallFreezeSectionTitle("Target SIM")
        CallFreezeGroupCard {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SimSlotMode.entries.forEach { mode ->
                    val selected = selectedSimMode == mode
                    val sub = when (mode) {
                        SimSlotMode.SIM_1 -> simInfos.getOrNull(0)?.label ?: "Slot 0"
                        SimSlotMode.SIM_2 -> simInfos.getOrNull(1)?.label ?: "Slot 1"
                        SimSlotMode.BOTH -> "Full freeze"
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) c.pillActive else c.surface2)
                            .border(1.2.dp, if (selected) c.accent else Color.Transparent, RoundedCornerShape(14.dp))
                            .clickable {
                                doVibrate(context, 24L)
                                onSelectSimMode(mode)
                            }
                            .padding(vertical = 10.dp, horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Rounded.SimCard,
                                contentDescription = null,
                                tint = if (selected) c.accent else c.muted,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                mode.label,
                                color = if (selected) c.accent else c.text,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Text(
                                sub,
                                color = if (selected) c.accent.copy(alpha = 0.8f) else c.muted,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Auto-Off Timer
        CallFreezeSectionTitle("Auto Turn-Off Timer")
        CallFreezeGroupCard {
            val options = listOf(0 to "Off", 15 to "15m", 30 to "30m", 60 to "1h", 120 to "2h", 240 to "4h")
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                options.forEach { (mins, label) ->
                    val selected = timerMinutes == mins
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (selected) c.pillActive else c.surface2)
                            .border(1.dp, if (selected) c.accent else Color.Transparent, RoundedCornerShape(11.dp))
                            .clickable {
                                doVibrate(context, 20L)
                                onSelectTimerMinutes(mins)
                            }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            label,
                            color = if (selected) c.accent else c.text,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // 5G & Radio Options
        CallFreezeSectionTitle("Radio & Compatibility")
        CallFreezeGroupCard {
            CallFreezeSwitchRow(
                icon = Icons.Rounded.Bolt,
                iconBg = iconTintBg(c.cyan, c.isDark),
                iconTint = c.cyan,
                title = "Keep 5G NR (Experimental)",
                subtitle = "Uses LTE+LTE_CA+NR mask instead of LTE-only",
                checked = keep5gNr,
                onCheckedChange = {
                    doVibrate(context, 24L)
                    onToggleKeep5gNr(it)
                }
            )
            CallFreezeGroupDivider()
            CallFreezeSwitchRow(
                icon = Icons.Rounded.PhoneDisabled,
                iconBg = iconTintBg(c.amber, c.isDark),
                iconTint = c.amber,
                title = "Carrier IMS Override Fallback",
                subtitle = "Enable only if calls still ring on your carrier",
                checked = carrierOverride,
                onCheckedChange = {
                    doVibrate(context, 24L)
                    onToggleCarrierOverride(it)
                }
            )
        }

        // Snapshot & Engine summary
        CallFreezeSectionTitle("Safety & Engine")
        CallFreezeGroupCard {
            CallFreezeActionRow(
                icon = Icons.Rounded.Shield,
                iconBg = iconTintBg(c.mint, c.isDark),
                iconTint = c.mint,
                title = "Exact Restore Snapshot",
                subtitle = if (uiState.isActive) "Saved: ${uiState.savedMaskSummary ?: "Ready"}" else "Auto-saved before every freeze",
                badgeText = if (uiState.isActive) "Saved" else "Idle",
                badgeTint = if (uiState.isActive) c.mint else c.muted,
                showChevron = true,
                onClick = onOpenLogs
            )
            CallFreezeGroupDivider()
            CallFreezeActionRow(
                icon = Icons.Rounded.NetworkCheck,
                iconBg = iconTintBg(c.accent, c.isDark),
                iconTint = c.accent,
                title = "Device Preset",
                subtitle = presetTitle,
                badgeText = uiState.backendLabel,
                badgeTint = if (uiState.backendLabel == "No Access") c.coral else c.mint,
                showChevron = true,
                onClick = if (uiState.backendLabel == "No Access") onOpenPermissions else onOpenLogs
            )
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun FreezeHeroCard(
    uiState: FreezeUiState,
    elapsedText: String,
    countdownText: String,
    keep5gPreview: Boolean,
    onToggle: () -> Unit
) {
    val c = AppThemePalette
    val active = uiState.isActive
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val btnScale by animateFloatAsState(if (pressed) 0.93f else 1f, tween(150), label = "heroBtnScale")

    val inf = rememberInfiniteTransition(label = "radar")
    val ringScale by inf.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.9f,
        animationSpec = infiniteRepeatable(tween(2100, easing = LinearEasing), RepeatMode.Restart),
        label = "ringScale"
    )
    val ringAlpha by inf.animateFloat(
        initialValue = 0.5f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(2100, easing = LinearEasing), RepeatMode.Restart),
        label = "ringAlpha"
    )

    val bgBrush = if (active) {
        Brush.linearGradient(listOf(Color(0xFF0C1E35), Color(0xFF0E3D4B)))
    } else {
        Brush.linearGradient(listOf(themeCardBg(), themeCardBg()))
    }
    val titleColor = if (active) Color.White else c.text
    val subColor = if (active) Color(0xFFCBD5E1) else c.muted

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(bgBrush)
            .border(1.dp, if (active) Color(0x4034D399) else c.lineSoft, RoundedCornerShape(26.dp))
            .padding(horizontal = 18.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.size(124.dp), contentAlignment = Alignment.Center) {
            if (active) {
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .scale(ringScale)
                        .alpha(ringAlpha)
                        .clip(CircleShape)
                        .border(2.dp, Color(0xFF34D399), CircleShape)
                )
            }
            Box(
                modifier = Modifier
                    .size(102.dp)
                    .scale(btnScale)
                    .clip(CircleShape)
                    .background(
                        if (active) Brush.linearGradient(listOf(Color(0xFF10B981), Color(0xFF06B6D4)))
                        else Brush.linearGradient(listOf(c.pillActive, c.pillActive))
                    )
                    .border(
                        width = 6.dp,
                        color = if (active) Color(0x3334D399) else c.accent.copy(alpha = 0.14f),
                        shape = CircleShape
                    )
                    .clickable(interactionSource = interaction, indication = null, enabled = !uiState.isBusy) {
                        onToggle()
                    },
                contentAlignment = Alignment.Center
            ) {
                if (uiState.isBusy) {
                    CircularProgressIndicator(
                        color = if (active) Color.White else c.accent,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(34.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.AirplanemodeActive,
                        contentDescription = if (active) "Restore calls" else "Freeze calls",
                        tint = if (active) Color.White else c.accent,
                        modifier = Modifier.size(44.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = when {
                uiState.isBusy -> if (active) "Restoring network…" else "Freezing calls…"
                active -> "Calls Frozen"
                else -> "Calls Reachable"
            },
            color = titleColor,
            fontSize = 21.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = when {
                active -> "Callers hear unavailable · ${if (uiState.keep5gNrActive) "5G NR + LTE" else "LTE+"} data active"
                uiState.backendLabel == "No Access" -> "Tap to grant Shizuku or Root access"
                else -> "Tap airplane to freeze calls while keeping data ON"
            },
            color = subColor,
            fontSize = 12.5.sp,
            textAlign = TextAlign.Center
        )

        if (active && elapsedText.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0x22FFFFFF))
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.Timer, null, tint = Color(0xFF6EE7B7), modifier = Modifier.size(13.dp))
                val label = buildString {
                    append(uiState.activeReason.label)
                    append(" • ")
                    append(elapsedText)
                    if (countdownText.isNotBlank()) append(" • Off in ").append(countdownText)
                }
                Text(label, color = Color(0xFF6EE7B7), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(Modifier.height(16.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HeroMetricTile(
                label = "Calls",
                value = if (active) "Blocked" else "Active",
                valueColor = if (active) Color(0xFFFCA5A5) else c.mint,
                onDark = active,
                modifier = Modifier.weight(1f)
            )
            HeroMetricTile(
                label = "Data",
                value = if (active) (if (uiState.keep5gNrActive) "5G + LTE" else "LTE+ ON") else "ON",
                valueColor = if (active) Color(0xFF38BDF8) else c.accent,
                onDark = active,
                modifier = Modifier.weight(1f)
            )
            HeroMetricTile(
                label = "Mask",
                value = if (if (active) uiState.keep5gNrActive else keep5gPreview) "LTE+NR" else "LTE",
                valueColor = if (active) Color(0xFF6EE7B7) else c.text,
                onDark = active,
                modifier = Modifier.weight(1f)
            )
        }

        if (!uiState.lastError.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = uiState.lastError,
                color = if (active) Color(0xFFFECACA) else c.coral,
                fontSize = 11.5.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (active) Color(0x33EF4444) else iconTintBg(c.coral, c.isDark))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun HeroMetricTile(
    label: String,
    value: String,
    valueColor: Color,
    onDark: Boolean,
    modifier: Modifier = Modifier
) {
    val c = AppThemePalette
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (onDark) Color(0x19FFFFFF) else c.surface2)
            .padding(vertical = 9.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, color = if (onDark) Color(0xFF94A3B8) else c.muted, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(2.dp))
        Text(value, color = valueColor, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
    }
}
