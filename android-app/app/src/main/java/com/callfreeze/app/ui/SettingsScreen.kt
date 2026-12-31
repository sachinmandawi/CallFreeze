package com.callfreeze.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.callfreeze.app.BuildConfig
import com.callfreeze.app.ads.AdsManager
import com.callfreeze.app.ads.findActivity
import com.callfreeze.app.util.UpdateChecker
import com.sachinmandawi.themes.AppThemeMeta
import com.sachinmandawi.themes.AppThemePalette

@Composable
fun SettingsScreen(
    preferRoot: Boolean,
    rebootReapply: Boolean,
    backendLabel: String,
    unlockedThemeCount: Int,
    totalThemeCount: Int,
    isCheckingUpdate: Boolean,
    onTogglePreferRoot: (Boolean) -> Unit,
    onToggleRebootReapply: (Boolean) -> Unit,
    onOpenThemes: () -> Unit,
    onOpenPermissions: () -> Unit,
    onCheckUpdates: () -> Unit,
    onForceRestore: () -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val c = AppThemePalette
    val themeName = AppThemeMeta.displayName
    val hasAccess = backendLabel != "No Access"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Starts directly from Appearance (no top banner card)
        CallFreezeSectionTitle("Appearance")
        CallFreezeGroupCard {
            CallFreezeActionRow(
                icon = Icons.Rounded.Palette,
                iconBg = iconTintBg(c.accent, c.isDark),
                iconTint = c.accent,
                title = "Themes",
                subtitle = "$themeName · Unlock more with 1 short ad",
                badgeText = "$unlockedThemeCount / $totalThemeCount",
                badgeTint = c.accent,
                showChevron = true,
                onClick = onOpenThemes
            )
        }

        CallFreezeSectionTitle("Access & Engine")
        CallFreezeGroupCard {
            CallFreezeActionRow(
                icon = Icons.Rounded.Security,
                iconBg = iconTintBg(if (hasAccess) c.mint else c.amber, c.isDark),
                iconTint = if (hasAccess) c.mint else c.amber,
                title = "Permissions",
                subtitle = "Shizuku, battery, notifications & alarms",
                badgeText = if (hasAccess) "OK" else "Setup",
                badgeTint = if (hasAccess) c.mint else c.amber,
                showChevron = true,
                onClick = onOpenPermissions
            )
            CallFreezeGroupDivider()
            CallFreezeSwitchRow(
                icon = Icons.Rounded.Terminal,
                iconBg = iconTintBg(c.violet, c.isDark),
                iconTint = c.violet,
                title = "Prefer Root",
                subtitle = "Use su -c (KernelSU / Magisk / APatch)",
                checked = preferRoot,
                onCheckedChange = {
                    doVibrate(context, 24L)
                    onTogglePreferRoot(it)
                }
            )
            CallFreezeGroupDivider()
            CallFreezeSwitchRow(
                icon = Icons.Rounded.RestartAlt,
                iconBg = iconTintBg(c.amber, c.isDark),
                iconTint = c.amber,
                title = "Re-apply After Reboot",
                subtitle = "Silent on Root · Alert on Shizuku",
                checked = rebootReapply,
                onCheckedChange = {
                    doVibrate(context, 24L)
                    onToggleRebootReapply(it)
                }
            )
        }

        // Distinct coral-bordered Safety card
        CallFreezeSectionTitle("Safety")
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(themeCardBg())
                .border(1.dp, c.coral.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
        ) {
            CallFreezeActionRow(
                icon = Icons.Rounded.Warning,
                iconBg = iconTintBg(c.coral, c.isDark),
                iconTint = c.coral,
                title = "Emergency Restore",
                subtitle = "Reset network masks & enable VoLTE",
                badgeText = "Restore",
                badgeTint = c.coral,
                onClick = {
                    doVibrate(context, 36L)
                    onForceRestore()
                }
            )
        }

        if (AdsManager.isPrivacyOptionsRequired) {
            CallFreezeSectionTitle("Privacy")
            CallFreezeGroupCard {
                CallFreezeActionRow(
                    icon = Icons.Rounded.PrivacyTip,
                    iconBg = iconTintBg(c.cyan, c.isDark),
                    iconTint = c.cyan,
                    title = "Ad Privacy Options",
                    subtitle = "Update your rewarded ad consent choice",
                    showChevron = true,
                    onClick = {
                        context.findActivity()?.let { act ->
                            AdsManager.showPrivacyOptionsForm(act) { msg -> onToast(msg) }
                        }
                    }
                )
            }
        }

        CallFreezeSectionTitle("Updates & About")
        CallFreezeGroupCard {
            CallFreezeActionRow(
                icon = Icons.Rounded.SystemUpdate,
                iconBg = iconTintBg(c.cyan, c.isDark),
                iconTint = c.cyan,
                title = if (isCheckingUpdate) "Checking updates…" else "Check for Updates",
                subtitle = if (BuildConfig.USING_TEST_ADS) "GitHub Releases · Test Ads active" else "GitHub Releases",
                badgeText = "v${BuildConfig.VERSION_NAME}",
                badgeTint = c.cyan,
                showChevron = true,
                onClick = onCheckUpdates
            )
            CallFreezeGroupDivider()
            CallFreezeActionRow(
                icon = Icons.Rounded.Code,
                iconBg = iconTintBg(c.accent, c.isDark),
                iconTint = c.accent,
                title = "Source Code",
                subtitle = "github.com/sachinmandawi/CallFreeze",
                showChevron = true,
                onClick = { openExternalUrl(context, UpdateChecker.REPO_URL) }
            )
            CallFreezeGroupDivider()
            CallFreezeActionRow(
                icon = Icons.Rounded.Share,
                iconBg = iconTintBg(c.mint, c.isDark),
                iconTint = c.mint,
                title = "Share CallFreeze",
                subtitle = "Freeze calls, keep mobile data alive",
                showChevron = true,
                onClick = { shareCallFreezeUrl(context, UpdateChecker.REPO_URL) }
            )
            CallFreezeGroupDivider()
            CallFreezeActionRow(
                icon = Icons.Rounded.Shield,
                iconBg = iconTintBg(c.muted, c.isDark),
                iconTint = c.muted,
                title = "Privacy & Local Storage",
                subtitle = "No accounts · Local restore snapshots",
                showChevron = true,
                onClick = { onToast("Snapshots stay local on your device. Zero cloud tracking.") }
            )
        }
        Spacer(Modifier.height(12.dp))
    }
}
