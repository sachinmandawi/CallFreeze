package com.callfreeze.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.PhoneDisabled
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

        // Minimal icon-free Hero Card with full-width Reachable / Frozen slider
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

        // SIM Slot Selection
        CallFreezeSectionTitle("Target SIM")
        CallFreezeGroupCard {
            val sim1Present = simInfos.getOrNull(0)?.isPresent ?: true
            val sim2Present = simInfos.getOrNull(1)?.isPresent ?: true
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SimSlotMode.entries.forEach { mode ->
                    val isEnabled = when (mode) {
                        SimSlotMode.SIM_1 -> sim1Present
                        SimSlotMode.SIM_2 -> sim2Present
                        SimSlotMode.BOTH -> sim1Present && sim2Present
                    }
                    val selected = isEnabled && selectedSimMode == mode
                    val sub = when (mode) {
                        SimSlotMode.SIM_1 -> if (sim1Present) (simInfos.getOrNull(0)?.label ?: "Slot 1") else "No SIM"
                        SimSlotMode.SIM_2 -> if (sim2Present) (simInfos.getOrNull(1)?.label ?: "Slot 2") else "No SIM"
                        SimSlotMode.BOTH -> if (isEnabled) "All SIMs" else "2 SIMs req."
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .alpha(if (isEnabled) 1f else 0.40f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) c.pillActive else c.surface2)
                            .border(1.2.dp, if (selected) c.accent else Color.Transparent, RoundedCornerShape(14.dp))
                            .clickable(enabled = isEnabled) {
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
                                color = if (selected) c.accent else if (isEnabled) c.text else c.muted,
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
        CallFreezeSectionTitle("Auto-Off Timer")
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
    val lifecycleOwner = LocalLifecycleOwner.current

    // Frame-clock driven slider & snowfall so motion works smoothly even at animator_duration_scale = 0.
    var sliderPos by remember { mutableFloatStateOf(if (active) 1f else 0f) }
    var snowTimeSec by remember { mutableFloatStateOf(0f) }
    val snowParticles = remember { createSnowParticles() }

    LaunchedEffect(active) {
        val target = if (active) 1f else 0f
        if (abs(sliderPos - target) < 0.002f) {
            sliderPos = target
            return@LaunchedEffect
        }
        var lastNs = 0L
        while (abs(sliderPos - target) >= 0.002f) {
            withFrameNanos { nowNs ->
                if (lastNs != 0L) {
                    val dt = ((nowNs - lastNs).coerceIn(0L, 64_000_000L)) / 1_000_000_000f
                    val alpha = 1f - exp(-18f * dt)
                    sliderPos += (target - sliderPos) * alpha
                }
                lastNs = nowNs
            }
        }
        sliderPos = target
    }

    LaunchedEffect(lifecycleOwner, active, uiState.isBusy) {
        if (!active || uiState.isBusy) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var lastNs = 0L
            while (true) {
                withFrameNanos { nowNs ->
                    if (lastNs != 0L) {
                        val dtSec = (nowNs - lastNs).coerceIn(0L, 100_000_000L) / 1_000_000_000f
                        snowTimeSec += dtSec
                    }
                    lastNs = nowNs
                }
            }
        }
    }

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
            .border(1.dp, if (active) Color(0x4034D399) else c.lineSoft, RoundedCornerShape(26.dp))
    ) {
        if (active) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawSnowfall(particles = snowParticles, timeSec = snowTimeSec)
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
                    uiState.backendLabel == "No Access" -> "Tap Frozen to grant access"
                    else -> "Active · Data ready"
                },
                color = subColor,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(14.dp))

            // Full-width segmented slider toggle: Reachable | Frozen
            val trackBg = if (active) Color(0x17FFFFFF) else c.surface2
            val trackBorder = if (active) Color(0x26FFFFFF) else c.line
            val restingThumb = if (c.isDark) Color(0xFF2B374A) else Color.White
            val thumbStart = lerp(restingThumb, Color(0xFF10B981), sliderPos)
            val thumbEnd = lerp(restingThumb, Color(0xFF06B6D4), sliderPos)

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(trackBg)
                    .border(1.dp, trackBorder, RoundedCornerShape(16.dp))
                    .padding(4.dp)
            ) {
                val halfWidth = maxWidth / 2
                val halfWidthPx = with(density) { halfWidth.toPx() }

                Box(
                    modifier = Modifier
                        .width(halfWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            translationX = sliderPos * halfWidthPx
                        }
                        .shadow(
                            elevation = if (active) 4.dp else 3.dp,
                            shape = RoundedCornerShape(12.dp),
                            ambientColor = Color(0x22000000),
                            spotColor = Color(0x33000000)
                        )
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.linearGradient(listOf(thumbStart, thumbEnd)))
                )

                Row(modifier = Modifier.fillMaxSize()) {
                    val leftInteraction = remember { MutableInteractionSource() }
                    val rightInteraction = remember { MutableInteractionSource() }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                interactionSource = leftInteraction,
                                indication = null,
                                enabled = !uiState.isBusy && active
                            ) { onToggle() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Reachable",
                            color = if (!active) c.accent else Color(0xB3E2E8F0),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                interactionSource = rightInteraction,
                                indication = null,
                                enabled = !uiState.isBusy && !active
                            ) { onToggle() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Frozen",
                            color = if (active) Color.White else c.muted,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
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
