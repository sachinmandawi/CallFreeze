package com.callfreeze.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhoneDisabled
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.callfreeze.app.core.FreezeUiState
import com.callfreeze.app.core.SimInfo
import com.callfreeze.app.core.SimSlotMode
import com.callfreeze.app.util.ScheduleLogic
import com.sachinmandawi.themes.AppThemePalette
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun HomeScreen(
    uiState: FreezeUiState,
    simInfos: List<SimInfo>,
    selectedSimMode: SimSlotMode,
    timerMinutes: Int,
    keep5gNr: Boolean,
    carrierOverride: Boolean,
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
    var showCustomTimerDialog by remember { mutableStateOf(false) }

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
            val hrs = secs / 3600L
            val mins = (secs % 3600L) / 60L
            val rem = secs % 60L
            if (hrs > 0L) String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, rem)
            else String.format(Locale.US, "%02d:%02d", mins, rem)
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
                    Text("Restarted while active", color = c.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("Tap to restore", color = c.muted, fontSize = 11.5.sp)
                }
                Icon(Icons.Rounded.Refresh, null, tint = c.amber, modifier = Modifier.size(18.dp))
            }
        }

        val simBadgeLabel = when (selectedSimMode) {
            SimSlotMode.SIM_1 -> "SIM 1"
            SimSlotMode.SIM_2 -> "SIM 2"
            SimSlotMode.BOTH -> "SIM 1 + 2"
        }

        // Icon-free Hero Card with animated Slide to Freeze / Slide to Restore track
        FreezeHeroCard(
            uiState = uiState,
            elapsedText = elapsedText,
            countdownText = countdownText,
            simSummary = simBadgeLabel,
            keep5gPreview = keep5gNr,
            onToggle = {
                if (uiState.backendLabel == "Checking...") return@FreezeHeroCard
                doVibrate(context, 40L)
                if (uiState.backendLabel == "No Access") onOpenPermissions() else onToggleFreeze()
            }
        )

        // Cardless inline rows: SIM & Custom Timer
        val sim1Present = simInfos.getOrNull(0)?.isPresent ?: true
        val sim2Present = simInfos.getOrNull(1)?.isPresent ?: true
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "SIM",
                    color = c.muted,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.widthIn(min = 46.dp)
                )
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SimSlotMode.entries.forEach { mode ->
                        val isEnabled = when (mode) {
                            SimSlotMode.SIM_1 -> sim1Present
                            SimSlotMode.SIM_2 -> sim2Present
                            SimSlotMode.BOTH -> sim1Present && sim2Present
                        }
                        val selected = isEnabled && selectedSimMode == mode
                        val label = when (mode) {
                            SimSlotMode.SIM_1 -> {
                                val carrier = simInfos.getOrNull(0)?.label?.takeIf { sim1Present && it.isNotBlank() && it != "SIM 1" }
                                if (carrier != null) "1 · ${carrier.take(10)}" else "SIM 1"
                            }
                            SimSlotMode.SIM_2 -> {
                                val carrier = simInfos.getOrNull(1)?.label?.takeIf { sim2Present && it.isNotBlank() && it != "SIM 2" }
                                if (carrier != null) "2 · ${carrier.take(10)}" else "SIM 2"
                            }
                            SimSlotMode.BOTH -> "Both"
                        }
                        Box(
                            modifier = Modifier
                                .alpha(if (isEnabled) 1f else 0.38f)
                                .clip(CircleShape)
                                .background(if (selected) c.pillActive else Color.Transparent)
                                .border(
                                    width = 1.2.dp,
                                    color = if (selected) c.accent else c.line,
                                    shape = CircleShape
                                )
                                .clickable(enabled = isEnabled) { onSelectSimMode(mode) }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (selected) c.accent else c.muted,
                                fontSize = 11.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = c.lineSoft, thickness = 0.8.dp)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "TIMER",
                    color = c.muted,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.widthIn(min = 46.dp)
                )
                val timerActive = timerMinutes > 0
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (timerActive) c.pillActive else Color.Transparent)
                        .border(
                            width = 1.2.dp,
                            color = if (timerActive) c.accent else c.line,
                            shape = CircleShape
                        )
                        .clickable { showCustomTimerDialog = true }
                        .padding(horizontal = 13.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = if (timerActive) "Custom · ${formatAutoOffDuration(timerMinutes)}" else "Custom · Off",
                        color = if (timerActive) c.accent else c.muted,
                        fontSize = 11.5.sp,
                        fontWeight = if (timerActive) FontWeight.Bold else FontWeight.SemiBold,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit custom timer",
                        tint = if (timerActive) c.accent else c.muted,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }

        // Combined Radio & Safety card (3 clean rows in 1 card)
        CallFreezeSectionTitle("Radio & Safety")
        CallFreezeGroupCard {
            CallFreezeSwitchRow(
                icon = Icons.Rounded.Bolt,
                iconBg = iconTintBg(c.cyan, c.isDark),
                iconTint = c.cyan,
                title = "Keep 5G NR",
                subtitle = "Experimental 5G mask",
                checked = keep5gNr,
                onCheckedChange = {
                    onToggleKeep5gNr(it)
                }
            )
            CallFreezeGroupDivider()
            CallFreezeSwitchRow(
                icon = Icons.Rounded.PhoneDisabled,
                iconBg = iconTintBg(c.amber, c.isDark),
                iconTint = c.amber,
                title = "IMS Override",
                subtitle = "Carrier fallback",
                checked = carrierOverride,
                onCheckedChange = {
                    onToggleCarrierOverride(it)
                }
            )
            CallFreezeGroupDivider()
            CallFreezeActionRow(
                icon = Icons.Rounded.Shield,
                iconBg = iconTintBg(c.mint, c.isDark),
                iconTint = c.mint,
                title = "Restore Snapshot",
                subtitle = if (uiState.isActive) "Backup active · Tap for logs" else "Auto-saved · Tap for logs",
                badgeText = if (uiState.isActive) "Saved" else "Ready",
                badgeTint = c.mint,
                onClick = onOpenLogs
            )
        }

        Spacer(Modifier.navigationBarsPadding().height(92.dp))
    }

    if (showCustomTimerDialog) {
        CustomTimerDurationDialog(
            currentMinutes = timerMinutes,
            onDismiss = { showCustomTimerDialog = false },
            onConfirm = { mins ->
                showCustomTimerDialog = false
                onSelectTimerMinutes(mins)
            }
        )
    }
}

internal fun formatAutoOffDuration(minutes: Int): String = when {
    minutes <= 0 -> "Off"
    minutes < 60 -> "${minutes}m"
    minutes % 60 == 0 -> "${minutes / 60}h"
    else -> "${minutes / 60}h ${minutes % 60}m"
}

@Composable
private fun FreezeHeroCard(
    uiState: FreezeUiState,
    elapsedText: String,
    countdownText: String,
    simSummary: String,
    keep5gPreview: Boolean,
    onToggle: () -> Unit
) {
    val c = AppThemePalette
    val density = LocalDensity.current
    val active = uiState.isActive
    val latestOnToggle by rememberUpdatedState(onToggle)
    val lifecycleOwner = LocalLifecycleOwner.current

    // Frame-clock driven motion so every animation works even when animator_duration_scale = 0.
    var idleSec by remember { mutableFloatStateOf(0f) }
    var snowTimeSec by remember { mutableFloatStateOf(0f) }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var fxProgress by remember { mutableFloatStateOf(1f) }
    var lastActive by remember { mutableStateOf(active) }
    val snowParticles = remember { createSnowParticles() }

    LaunchedEffect(active) {
        if (active != lastActive) {
            lastActive = active
            fxProgress = 0f
            var lastNs = 0L
            while (fxProgress < 1f) {
                withFrameNanos { nowNs ->
                    if (lastNs != 0L) {
                        val dtSec = (nowNs - lastNs).coerceIn(0L, 64_000_000L) / 1_000_000_000f
                        fxProgress = (fxProgress + dtSec / 0.55f).coerceAtMost(1f)
                    }
                    lastNs = nowNs
                }
            }
        }
    }

    LaunchedEffect(isDragging, uiState.isBusy) {
        if (isDragging || dragOffsetPx <= 0.5f) return@LaunchedEffect
        var lastNs = 0L
        while (!isDragging && dragOffsetPx > 0.5f) {
            withFrameNanos { nowNs ->
                if (lastNs != 0L) {
                    val dt = (nowNs - lastNs).coerceIn(0L, 64_000_000L) / 1_000_000_000f
                    val k = 1f - exp(-15f * dt)
                    dragOffsetPx *= (1f - k)
                }
                lastNs = nowNs
            }
        }
        if (!isDragging) dragOffsetPx = 0f
    }

    LaunchedEffect(lifecycleOwner, active, uiState.isBusy) {
        if (uiState.isBusy) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var lastNs = 0L
            while (true) {
                withFrameNanos { nowNs ->
                    if (lastNs != 0L) {
                        val dtSec = (nowNs - lastNs).coerceIn(0L, 100_000_000L) / 1_000_000_000f
                        idleSec += dtSec
                        if (active) snowTimeSec += dtSec
                    }
                    lastNs = nowNs
                }
            }
        }
    }

    // Idle double-nudge (every 2.3s) + expanding halo ring
    val nudgeCycle = idleSec % 2.3f
    val idleNudgeDp = if (!isDragging && !uiState.isBusy && dragOffsetPx < 1f) {
        when {
            nudgeCycle in 1.42f..1.65f -> 7.5f * sin(((nudgeCycle - 1.42f) / 0.23f) * PI.toFloat())
            nudgeCycle in 1.76f..1.98f -> 3.8f * sin(((nudgeCycle - 1.76f) / 0.22f) * PI.toFloat())
            else -> 0f
        }
    } else 0f
    val haloCycle = (idleSec % 2.3f) / 1.25f
    val haloScale = if (!isDragging && !uiState.isBusy && haloCycle <= 1f) 1f + 0.42f * haloCycle else 1f
    val haloAlpha = if (!isDragging && !uiState.isBusy && haloCycle <= 1f) 0.55f * (1f - haloCycle) else 0f
    val dotPulse = 1f + 0.28f * ((1f - sin((idleSec % 1.8f) / 1.8f * 2f * PI.toFloat())) * 0.5f)
    val shimmerPhase = (idleSec % 2.1f) / 2.1f
    val chevCycle = (idleSec % 1.35f) / 1.35f

    val bgBrush = if (active) {
        Brush.linearGradient(listOf(Color(0xFF0C1E35), Color(0xFF0E3D4B)))
    } else {
        Brush.linearGradient(listOf(themeCardBg(), themeCardBg()))
    }
    val titleColor = if (active) Color.White else c.text
    val subColor = if (active) Color(0xFFCBD5E1) else c.muted

    val badgeText = when {
        uiState.isBusy -> if (active) "Restoring…" else "Freezing…"
        active && elapsedText.isNotBlank() -> buildString {
            append(uiState.activeReason.label)
            append(" • ")
            append(elapsedText)
            if (countdownText.isNotBlank()) append(" • ").append(countdownText)
        }
        active -> "Calls Frozen"
        uiState.backendLabel == "Checking..." -> "Checking…"
        uiState.backendLabel == "No Access" -> "Access required"
        else -> "$simSummary · Ready"
    }

    val dotColor = when {
        active -> Color(0xFF34D399)
        uiState.backendLabel == "No Access" -> c.amber
        uiState.backendLabel == "Checking..." -> c.muted
        else -> c.mint
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(bgBrush)
            .border(1.dp, if (active) Color(0x4534D399) else c.lineSoft, RoundedCornerShape(26.dp))
    ) {
        if (active) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawSnowfall(particles = snowParticles, timeSec = snowTimeSec)
            }
        }
        if (fxProgress < 1f) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val radius = size.maxDimension * (0.35f + 0.85f * fxProgress)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF34D399).copy(alpha = 0.42f * (1f - fxProgress)),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.78f, size.height * 0.58f),
                        radius = radius
                    ),
                    radius = radius,
                    center = Offset(size.width * 0.78f, size.height * 0.58f)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top status badge
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (active) Color(0x24FFFFFF) else c.pillActive)
                    .then(
                        if (!active && !uiState.isBusy && uiState.backendLabel == "No Access") {
                            Modifier.clickable(onClick = onToggle)
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (uiState.isBusy) {
                    CircularProgressIndicator(
                        color = if (active) Color(0xFF6EE7B7) else c.accent,
                        strokeWidth = 1.8.dp,
                        modifier = Modifier.size(11.dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .graphicsLayer {
                                scaleX = dotPulse
                                scaleY = dotPulse
                            }
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
                Text(
                    text = badgeText,
                    color = if (active) Color(0xFF6EE7B7) else c.accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = when {
                    uiState.isBusy -> if (active) "Restoring…" else "Freezing…"
                    active -> "Calls Frozen"
                    else -> "Calls Reachable"
                },
                color = titleColor,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.4).sp
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = when {
                    active -> "Callers blocked · Data ON"
                    uiState.backendLabel == "Checking..." -> "Checking access…"
                    uiState.backendLabel == "No Access" -> "Slide right to grant access"
                    else -> "Active · Data ready"
                },
                color = subColor,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(14.dp))

            // Option 1: Animated Slide to Freeze / Slide to Restore track
            val trackPad = 5.dp
            val thumbSize = 46.dp
            val padPx = with(density) { trackPad.toPx() }
            val thumbPx = with(density) { thumbSize.toPx() }
            val grabZonePx = with(density) { 82.dp.toPx() }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                val trackW = with(density) { maxWidth.toPx() }
                val maxDragPx = (trackW - padPx * 2f - thumbPx).coerceAtLeast(1f)
                val safeDragPx = dragOffsetPx.coerceIn(0f, maxDragPx)
                val progress = (safeDragPx / maxDragPx).coerceIn(0f, 1f)
                val armed = progress >= 0.72f

                val trackBg = if (active) Color(0x1AFFFFFF) else c.surface2
                val trackBorder = when {
                    armed -> Color(0xFF10B981)
                    active -> Color(0x556EE7B7)
                    else -> c.line
                }
                val fillBrush = if (active || armed) {
                    Brush.horizontalGradient(listOf(Color(0x3D10B981), Color(0x7A06B6D4)))
                } else {
                    Brush.horizontalGradient(listOf(c.accent.copy(alpha = 0.14f), c.accent.copy(alpha = 0.34f)))
                }
                val thumbBrush = when {
                    active || armed -> Brush.linearGradient(listOf(Color(0xFF10B981), Color(0xFF06B6D4)))
                    else -> Brush.linearGradient(listOf(c.accent, c.accent))
                }
                val cueAlpha = (1f - progress * 1.45f).coerceIn(0f, 1f)
                val shimmerSpan = with(density) { 180.dp.toPx() }
                val shimmerHalf = with(density) { 46.dp.toPx() }
                val shimmerCenter = shimmerSpan * (shimmerPhase * 1.5f - 0.25f)
                val shimmerBrush = if (active) {
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF94A3B8), Color.White, Color(0xFF6EE7B7), Color(0xFF94A3B8)),
                        start = Offset(shimmerCenter - shimmerHalf, 0f),
                        end = Offset(shimmerCenter + shimmerHalf, 0f)
                    )
                } else {
                    Brush.linearGradient(
                        colors = listOf(c.muted, c.text, c.accent, c.muted),
                        start = Offset(shimmerCenter - shimmerHalf, 0f),
                        end = Offset(shimmerCenter + shimmerHalf, 0f)
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(trackBg)
                        .border(if (armed) 2.dp else 1.5.dp, trackBorder, CircleShape)
                        .pointerInput(uiState.isBusy, active, maxDragPx) {
                            if (uiState.isBusy) return@pointerInput
                            var canDrag = false
                            detectHorizontalDragGestures(
                                onDragStart = { start ->
                                    canDrag = start.x <= grabZonePx + dragOffsetPx
                                    if (canDrag) isDragging = true
                                },
                                onDragEnd = {
                                    if (canDrag && dragOffsetPx >= maxDragPx * 0.72f) {
                                        latestOnToggle()
                                    }
                                    canDrag = false
                                    isDragging = false
                                },
                                onDragCancel = {
                                    canDrag = false
                                    isDragging = false
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    if (!canDrag) return@detectHorizontalDragGestures
                                    change.consume()
                                    dragOffsetPx = (dragOffsetPx + dragAmount).coerceIn(0f, maxDragPx)
                                }
                            )
                        }
                ) {
                    // Trailing live fill
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(with(density) { (safeDragPx + thumbPx + padPx * 2f).toDp() })
                            .clip(CircleShape)
                            .background(fillBrush)
                    )

                    // Completion track ripple
                    if (fxProgress < 1f) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            drawCircle(
                                color = Color(0xFF34D399).copy(alpha = 0.45f * (1f - fxProgress)),
                                radius = size.width * (0.1f + 0.9f * fxProgress),
                                center = Offset(size.width - padPx - thumbPx / 2f, size.height / 2f)
                            )
                        }
                    }

                    // Shimmer cue text + triple chevron wave
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 42.dp)
                            .graphicsLayer { alpha = cueAlpha },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when {
                                uiState.isBusy -> if (active) "Restoring…" else "Freezing…"
                                active -> "Slide to Restore"
                                else -> "Slide to Freeze"
                            },
                            style = TextStyle(
                                brush = shimmerBrush,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.2.sp
                            ),
                            maxLines = 1
                        )
                        if (!uiState.isBusy) {
                            Spacer(Modifier.width(5.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val chevColor = if (active) Color(0xFF6EE7B7) else c.accent
                                for (i in 0 until 3) {
                                    val phaseDist = abs(((chevCycle - i * 0.16f + 1f) % 1f) - 0.3f)
                                    val wave = (1f - (phaseDist / 0.3f).coerceIn(0f, 1f))
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = chevColor.copy(alpha = 0.22f + 0.78f * wave),
                                        modifier = Modifier
                                            .size(13.dp)
                                            .offset(x = (i * -5).dp + (wave * 2f).dp)
                                    )
                                }
                            }
                        }
                    }

                    // Draggable thumb + idle halo ring + double nudge
                    val thumbShiftPx = safeDragPx + with(density) { idleNudgeDp.dp.toPx() }
                    Box(
                        modifier = Modifier
                            .padding(start = trackPad, top = trackPad)
                            .size(thumbSize)
                            .graphicsLayer { translationX = thumbShiftPx },
                        contentAlignment = Alignment.Center
                    ) {
                        if (haloAlpha > 0.01f) {
                            Box(
                                modifier = Modifier
                                    .size(thumbSize)
                                    .graphicsLayer {
                                        scaleX = haloScale
                                        scaleY = haloScale
                                        alpha = haloAlpha
                                    }
                                    .clip(CircleShape)
                                    .border(2.dp, if (active) Color(0xFF34D399) else c.accent, CircleShape)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(thumbSize)
                                .graphicsLayer {
                                    val s = 1f + progress * 0.08f
                                    scaleX = s
                                    scaleY = s
                                }
                                .shadow(
                                    elevation = if (armed) 8.dp else 5.dp,
                                    shape = CircleShape,
                                    ambientColor = if (armed) Color(0x8810B981) else Color(0x33000000),
                                    spotColor = if (armed) Color(0xAA06B6D4) else Color(0x44000000)
                                )
                                .clip(CircleShape)
                                .background(thumbBrush),
                            contentAlignment = Alignment.Center
                        ) {
                            if (uiState.isBusy) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.2.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = if (armed) Icons.Rounded.Check else Icons.Rounded.ChevronRight,
                                    contentDescription = if (active) "Slide to restore" else "Slide to freeze",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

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
                    value = if (active) (if (uiState.keep5gNrActive) "5G + LTE" else "LTE+ ON") else "5G / LTE",
                    valueColor = if (active) Color(0xFF38BDF8) else c.cyan,
                    onDark = active,
                    modifier = Modifier.weight(1f)
                )
                HeroMetricTile(
                    label = "Mask",
                    value = if (if (active) uiState.keep5gNrActive else keep5gPreview) "LTE+NR" else "LTE+",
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
}

/** Custom Auto-Off duration dialog matching CleanBar ModernTimeInputDialog dimensions exactly. */
@Composable
private fun CustomTimerDurationDialog(
    currentMinutes: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val c = AppThemePalette
    val keyboardController = LocalSoftwareKeyboardController.current
    val minuteFocusRequester = remember { FocusRequester() }

    val initHours = (currentMinutes / 60).coerceIn(0, 23)
    val initMins = (currentMinutes % 60).coerceIn(0, 59)

    var hourText by remember(currentMinutes) {
        mutableStateOf(String.format(Locale.US, "%02d", initHours))
    }
    var minuteText by remember(currentMinutes) {
        mutableStateOf(String.format(Locale.US, "%02d", initMins))
    }
    var hourFocused by remember { mutableStateOf(false) }
    var minFocused by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    fun submit() {
        val h = if (hourText.isBlank()) 0 else hourText.toIntOrNull()
        val m = if (minuteText.isBlank()) 0 else minuteText.toIntOrNull()
        when {
            h == null || h !in 0..23 -> errorText = "Enter hours 0–23"
            m == null || m !in 0..59 -> errorText = "Enter minutes 0–59"
            else -> {
                keyboardController?.hide()
                onConfirm(h * 60 + m)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .widthIn(max = 248.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(c.surface)
                .border(1.dp, c.line, RoundedCornerShape(18.dp))
                .padding(14.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Auto-Off Timer",
                    color = c.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    DurationDigitBox(
                        value = hourText,
                        label = "HR",
                        focused = hourFocused,
                        imeAction = ImeAction.Next,
                        keyboardActions = KeyboardActions(onNext = { minuteFocusRequester.requestFocus() }),
                        onFocusChange = { hourFocused = it },
                        onValueChange = { raw ->
                            hourText = raw.filter { it.isDigit() }.take(2)
                            errorText = null
                        },
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = ":",
                        color = c.text,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .padding(horizontal = 6.dp)
                            .padding(bottom = 15.dp)
                    )
                    DurationDigitBox(
                        value = minuteText,
                        label = "MIN",
                        focused = minFocused,
                        imeAction = ImeAction.Done,
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        onFocusChange = { minFocused = it },
                        onValueChange = { raw ->
                            minuteText = raw.filter { it.isDigit() }.take(2)
                            errorText = null
                        },
                        modifier = Modifier.weight(1f),
                        fieldModifier = Modifier.focusRequester(minuteFocusRequester)
                    )
                }

                if (errorText != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = errorText!!,
                        color = c.coral,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Button(
                        onClick = {
                            if (currentMinutes > 0) {
                                keyboardController?.hide()
                                onConfirm(0)
                            } else {
                                onDismiss()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = c.surface2,
                            contentColor = c.muted
                        ),
                        border = BorderStroke(1.dp, c.line),
                        shape = RoundedCornerShape(9.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(32.dp)
                    ) {
                        Text(if (currentMinutes > 0) "Off" else "Cancel", fontSize = 11.5.sp, maxLines = 1)
                    }

                    Button(
                        onClick = { submit() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = c.accent,
                            contentColor = c.onAccent
                        ),
                        shape = RoundedCornerShape(9.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1.15f)
                            .height(32.dp)
                    ) {
                        Text("Set", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun DurationDigitBox(
    value: String,
    label: String,
    focused: Boolean,
    imeAction: ImeAction,
    keyboardActions: KeyboardActions,
    onFocusChange: (Boolean) -> Unit,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    fieldModifier: Modifier = Modifier
) {
    val c = AppThemePalette
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (focused) iconTintBg(c.accent, c.isDark) else c.bg)
                .border(
                    width = if (focused) 1.5.dp else 1.dp,
                    color = if (focused) c.accent else c.line,
                    shape = RoundedCornerShape(12.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = if (focused) c.accent else c.text,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                ),
                cursorBrush = SolidColor(c.accent),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = imeAction
                ),
                keyboardActions = keyboardActions,
                modifier = fieldModifier
                    .fillMaxWidth()
                    .onFocusChanged { onFocusChange(it.isFocused) }
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = c.muted,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.5.sp
        )
    }
}

private data class SnowParticle(
    val xNorm: Float,
    val yNormStart: Float,
    val radiusDp: Float,
    val speedNormPerSec: Float,
    val swayAmpDp: Float,
    val swayFreq: Float,
    val swayPhase: Float,
    val baseRotDeg: Float,
    val rotDegPerSec: Float,
    val alpha: Float,
    val isCrystal: Boolean,
    val color: Color
)

private fun createSnowParticles(): List<SnowParticle> {
    val rng = Random(42)
    return List(30) { idx ->
        val isCrystal = idx < 8
        SnowParticle(
            xNorm = rng.nextFloat(),
            yNormStart = rng.nextFloat() * 1.12f,
            radiusDp = if (isCrystal) 4.8f + rng.nextFloat() * 3.4f else 1.5f + rng.nextFloat() * 2.6f,
            speedNormPerSec = if (isCrystal) 0.055f + rng.nextFloat() * 0.04f else 0.065f + rng.nextFloat() * 0.075f,
            swayAmpDp = if (isCrystal) 9f + rng.nextFloat() * 8f else 5f + rng.nextFloat() * 9f,
            swayFreq = 0.55f + rng.nextFloat() * 0.9f,
            swayPhase = rng.nextFloat() * (2f * PI.toFloat()),
            baseRotDeg = rng.nextFloat() * 180f,
            rotDegPerSec = (rng.nextFloat() - 0.5f) * 38f,
            alpha = if (isCrystal) 0.34f + rng.nextFloat() * 0.24f else 0.28f + rng.nextFloat() * 0.40f,
            isCrystal = isCrystal,
            color = if (rng.nextBoolean()) Color(0xFFE0F2FE) else Color.White
        )
    }
}

private fun DrawScope.drawSnowfall(particles: List<SnowParticle>, timeSec: Float) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    val d = density
    particles.forEach { p ->
        val wrappedY = ((p.yNormStart + timeSec * p.speedNormPerSec) % 1.12f) - 0.06f
        val y = wrappedY * h
        val x = p.xNorm * w + sin(timeSec * p.swayFreq + p.swayPhase) * (p.swayAmpDp * d)
        val r = p.radiusDp * d
        val c = p.color.copy(alpha = p.alpha)
        if (p.isCrystal) {
            val rot = p.baseRotDeg + timeSec * p.rotDegPerSec
            val stroke = (1.15f * d).coerceAtLeast(1f)
            withTransform({
                translate(left = x, top = y)
                rotate(degrees = rot, pivot = Offset.Zero)
            }) {
                for (arm in 0 until 6) {
                    val angle = arm * 60f
                    withTransform({ rotate(degrees = angle, pivot = Offset.Zero) }) {
                        drawLine(c, Offset.Zero, Offset(0f, -r), strokeWidth = stroke, cap = StrokeCap.Round)
                        drawLine(c, Offset(0f, -r * 0.58f), Offset(-r * 0.26f, -r * 0.80f), strokeWidth = stroke, cap = StrokeCap.Round)
                        drawLine(c, Offset(0f, -r * 0.58f), Offset(r * 0.26f, -r * 0.80f), strokeWidth = stroke, cap = StrokeCap.Round)
                    }
                }
            }
        } else {
            drawCircle(color = c, radius = r, center = Offset(x, y))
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
