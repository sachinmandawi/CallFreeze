package com.callfreeze.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.callfreeze.app.util.AppLogger
import com.sachinmandawi.themes.AppThemeMeta
import com.sachinmandawi.themes.AppThemePalette
import com.sachinmandawi.themes.themeScreenWallpaper

/** Shared CleanBar design system components adapted directly for CallFreeze. */

fun doVibrate(context: Context, durationMs: Long = 30L) {
    try {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator != null && vibrator.hasVibrator()) {
            val safe = durationMs.coerceIn(10L, 100L)
            vibrator.vibrate(VibrationEffect.createOneShot(safe, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    } catch (e: Exception) {
        AppLogger.w("CallFreezeUI", "Vibration failed", e)
    }
}

@Composable
fun themeCardBg(): Color {
    val c = AppThemePalette
    return if (AppThemeMeta.hasArt) c.surface.copy(alpha = 0.90f) else c.surface
}

@Composable
fun tintedInsetBg(): Color {
    val c = AppThemePalette
    return if (c.isDark) lerp(c.bg, Color.Black, 0.28f) else lerp(c.bg, c.line, 0.42f)
}

fun iconTintBg(color: Color, isDark: Boolean): Color =
    color.copy(alpha = if (isDark) 0.16f else 0.13f)

fun readableOn(color: Color): Color =
    if (color.luminance() > 0.45f) Color(0xFF191919) else Color.White

@Composable
fun CallFreezeCircleBackButton(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val c = AppThemePalette
    val cardBg = themeCardBg()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.88f else 1f, tween(150), label = "backScale")

    Box(
        modifier = modifier
            .size(38.dp)
            .scale(scale)
            .clip(CircleShape)
            .background(cardBg)
            .border(1.dp, c.line, CircleShape)
            .clickable(interactionSource = interaction, indication = null) {
                doVibrate(context)
                onBack()
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = c.text, modifier = Modifier.size(18.dp))
    }
}

@Composable
fun CallFreezeSubpageScaffold(
    title: String,
    onBack: () -> Unit,
    toastMessage: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val context = LocalContext.current
    val c = AppThemePalette
    val meta = AppThemeMeta
    val backdrop = tintedInsetBg()
    val wallpaperMod = if (meta.hasArt) Modifier.themeScreenWallpaper(meta.themeId, backdrop) else Modifier

    BackHandler {
        doVibrate(context)
        onBack()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backdrop)
            .then(wallpaperMod)
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CallFreezeCircleBackButton(onBack = onBack)
                Spacer(Modifier.width(14.dp))
                Text(
                    text = title,
                    color = c.text,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            content()
            Spacer(Modifier.height(36.dp))
        }
        CallFreezeBottomToast(
            message = toastMessage,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp)
        )
    }
}

@Composable
fun CallFreezeSectionTitle(title: String) {
    Text(
        text = title.uppercase(),
        color = AppThemePalette.muted,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp)
    )
}

@Composable
fun CallFreezeGroupCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(themeCardBg()),
        content = content
    )
}

@Composable
fun CallFreezeGroupDivider(startPadding: Dp = 62.dp, endPadding: Dp = 14.dp) {
    HorizontalDivider(
        color = AppThemePalette.lineSoft,
        thickness = 0.8.dp,
        modifier = Modifier.padding(start = startPadding, end = endPadding)
    )
}

@Composable
fun CallFreezeBadge(text: String, tint: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(iconTintBg(tint, AppThemePalette.isDark))
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(text = text, color = tint, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun CallFreezeSwitchRow(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    activeTrackColor: Color = AppThemePalette.accent,
    onCheckedChange: (Boolean) -> Unit
) {
    val c = AppThemePalette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Switch) {
                onCheckedChange(!checked)
            }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = iconTint, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, color = c.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!subtitle.isNullOrBlank()) {
                    Text(subtitle, color = c.muted, fontSize = 11.5.sp, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = if (activeTrackColor == c.accent) c.onAccent else readableOn(activeTrackColor),
                checkedTrackColor = activeTrackColor,
                uncheckedThumbColor = c.muted,
                uncheckedTrackColor = c.surface2,
                uncheckedBorderColor = c.line
            )
        )
    }
}

@Composable
fun CallFreezeActionRow(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String? = null,
    badgeText: String? = null,
    badgeTint: Color = AppThemePalette.accent,
    showChevron: Boolean = false,
    onClick: () -> Unit
) {
    val c = AppThemePalette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = iconTint, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, color = c.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!subtitle.isNullOrBlank()) {
                    Text(subtitle, color = c.muted, fontSize = 11.5.sp, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!badgeText.isNullOrBlank()) CallFreezeBadge(text = badgeText, tint = badgeTint)
            if (showChevron) Icon(Icons.Default.ChevronRight, null, tint = c.muted, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
fun CallFreezeBottomToast(message: String?, modifier: Modifier = Modifier) {
    val c = AppThemePalette
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn() + slideInVertically(initialOffsetY = { it }),
        exit = fadeOut() + slideOutVertically(targetOffsetY = { it }),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(c.surface2)
                .border(1.dp, c.line, RoundedCornerShape(24.dp))
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.widthIn(max = 330.dp)
            ) {
                Icon(Icons.Default.Info, null, tint = c.accent, modifier = Modifier.size(16.dp))
                Text(
                    text = message ?: "",
                    color = c.text,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 16.sp,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
        }
    }
}

fun openExternalUrl(context: Context, url: String) {
    val parsed = try { Uri.parse(url.trim()) } catch (_: Throwable) { null }
    val scheme = parsed?.scheme?.lowercase()
    if (parsed == null || (scheme != "https" && scheme != "http")) {
        Toast.makeText(context, "Invalid link", Toast.LENGTH_SHORT).show()
        return
    }
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, parsed).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        Toast.makeText(context, "Cannot open link", Toast.LENGTH_SHORT).show()
    }
}

fun shareCallFreezeUrl(context: Context, url: String) {
    try {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "CallFreeze")
            putExtra(Intent.EXTRA_TEXT, url)
        }
        context.startActivity(Intent.createChooser(intent, "Share CallFreeze"))
    } catch (_: Exception) {
        Toast.makeText(context, "Unable to share", Toast.LENGTH_SHORT).show()
    }
}
