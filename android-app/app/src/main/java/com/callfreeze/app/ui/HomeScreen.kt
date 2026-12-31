package com.callfreeze.app.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.Timer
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.callfreeze.app.R
import com.callfreeze.app.core.FreezeUiState
import com.callfreeze.app.core.SimInfo
import com.callfreeze.app.core.SimSlotMode
import com.callfreeze.app.util.ScheduleLogic
import com.sachinmandawi.themes.AppThemePalette
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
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
    @Suppress("UNUSED_PARAMETER") presetTitle: String,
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

        // Minimal CleanBar-style Hero Card (no top Shizuku / preset pills)
        FreezeHeroCard(
            uiState = uiState,
            elapsedText = elapsedText,
            countdownText = countdownText,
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
                    doVibrate(context, 24L)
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
                    doVibrate(context, 24L)
                    onToggleCarrierOverride(it)
                }
            )
            CallFreezeGroupDivider()
            CallFreezeActionRow(
                icon = Icons.Rounded.Shield,
                iconBg = iconTintBg(c.mint, c.isDark),
                iconTint = c.mint,
                title = "Restore Snapshot",
                subtitle = if (uiState.isActive) "Backup active" else "Auto-saved",
                badgeText = if (uiState.isActive) "Saved" else "Ready",
                badgeTint = c.mint,
                onClick = onOpenLogs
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
    val lifecycleOwner = LocalLifecycleOwner.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val latestPressed by rememberUpdatedState(pressed)

    // Frame-clock driven pulse & snowfall so it animates smoothly even when system animation scale is 0.
    var pulsePhase by remember { mutableFloatStateOf(0f) }
    var pressScale by remember { mutableFloatStateOf(1f) }
    var snowTimeSec by remember { mutableFloatStateOf(0f) }
    val snowParticles = remember { createSnowParticles() }
    LaunchedEffect(lifecycleOwner, active, uiState.isBusy) {
        if (uiState.isBusy) {
            pulsePhase = 0f
            pressScale = 1f
            return@LaunchedEffect
        }
        val periodNs = if (active) 2_100_000_000f else 2_200_000_000f
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var lastNs = 0L
            while (true) {
                withFrameNanos { nowNs ->
                    if (lastNs != 0L) {
                        val dtNs = (nowNs - lastNs).coerceIn(0L, 100_000_000L)
                        val dtSec = dtNs / 1_000_000_000f
                        pulsePhase = (pulsePhase + dtNs / periodNs) % 1f
                        if (active) {
                            snowTimeSec += dtSec
                        }
                        val target = if (latestPressed) 0.91f else 1f
                        val lerpFactor = (dtSec * 16f).coerceIn(0f, 1f)
                        pressScale += (target - pressScale) * lerpFactor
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
                .padding(horizontal = 18.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
        Box(modifier = Modifier.size(134.dp), contentAlignment = Alignment.Center) {
            if (!uiState.isBusy) {
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .graphicsLayer {
                            val p = pulsePhase
                            val rs = if (active) 0.85f + 0.80f * p else 1.0f + 0.44f * p
                            scaleX = rs
                            scaleY = rs
                            alpha = (if (active) 0.50f else 0.44f) * (1f - p)
                        }
                        .clip(CircleShape)
                        .border(2.dp, if (active) Color(0xFF34D399) else c.accent, CircleShape)
                )
            }
            Box(
                modifier = Modifier
                    .size(102.dp)
                    .graphicsLayer {
                        val breathe = if (!active && !uiState.isBusy && !latestPressed) {
                            1.0f + 0.045f * ((1f - cos(pulsePhase * 2f * PI.toFloat())) * 0.5f)
                        } else {
                            1f
                        }
                        val s = pressScale * breathe
                        scaleX = s
                        scaleY = s
                    }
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
                        painter = painterResource(R.drawable.ic_callfreeze_monochrome),
                        contentDescription = if (active) "Restore calls" else "Freeze calls",
                        tint = if (active) Color.White else c.accent,
                        modifier = Modifier.size(84.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = when {
                uiState.isBusy -> if (active) "Restoring…" else "Freezing…"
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
                active -> "Callers blocked · Data ON"
                uiState.backendLabel == "Checking..." -> "Checking access…"
                uiState.backendLabel == "No Access" -> "Access required"
                else -> "Calls active · Data ready"
            },
            color = subColor,
            fontSize = 12.5.sp,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(if (active) Color(0x22FFFFFF) else c.accent)
                .then(
                    if (!active && !uiState.isBusy) Modifier.clickable(onClick = onToggle) else Modifier
                )
                .padding(horizontal = if (active) 12.dp else 16.dp, vertical = if (active) 5.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (active && elapsedText.isNotBlank()) {
                Icon(Icons.Rounded.Timer, null, tint = Color(0xFF6EE7B7), modifier = Modifier.size(13.dp))
                val label = buildString {
                    append(uiState.activeReason.label)
                    append(" • ")
                    append(elapsedText)
                    if (countdownText.isNotBlank()) append(" • ").append(countdownText)
                }
                Text(label, color = Color(0xFF6EE7B7), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            } else if (active) {
                Text("Calls Frozen", color = Color(0xFF6EE7B7), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            } else {
                Text(
                    text = when {
                        uiState.isBusy -> "Freezing…"
                        uiState.backendLabel == "Checking..." -> "Checking…"
                        uiState.backendLabel == "No Access" -> "Tap to Allow"
                        else -> "Tap to Freeze"
                    },
                    color = c.onAccent,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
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
