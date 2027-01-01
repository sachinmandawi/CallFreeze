package com.callfreeze.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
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
    grantedPermissionsCount: Int,
    totalPermissionsCount: Int,
    unlockedThemeCount: Int,
    totalThemeCount: Int,
    logsCount: Int,
    isCheckingUpdate: Boolean,
    onTogglePreferRoot: (Boolean) -> Unit,
    onToggleRebootReapply: (Boolean) -> Unit,
    onOpenThemes: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenLogs: () -> Unit,
    onCheckUpdates: () -> Unit,
    onForceRestore: () -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val c = AppThemePalette
    val themeName = AppThemeMeta.displayName
    val allPermsGranted = grantedPermissionsCount >= totalPermissionsCount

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
                subtitle = if (unlockedThemeCount >= totalThemeCount) "$themeName · All unlocked" else "$themeName · 1 ad each",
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
                iconBg = iconTintBg(if (allPermsGranted) c.mint else c.amber, c.isDark),
                iconTint = if (allPermsGranted) c.mint else c.amber,
                title = "Permissions",
                subtitle = "Shizuku & system",
                badgeText = "$grantedPermissionsCount / $totalPermissionsCount",
                badgeTint = if (allPermsGranted) c.mint else c.amber,
                showChevron = true,
                onClick = onOpenPermissions
            )
            CallFreezeGroupDivider()
            CallFreezeSwitchRow(
                icon = Icons.Rounded.Terminal,
                iconBg = iconTintBg(c.violet, c.isDark),
                iconTint = c.violet,
                title = "Prefer Root",
                subtitle = "Use su -c",
                checked = preferRoot,
                onCheckedChange = {
                    onTogglePreferRoot(it)
                }
            )
            CallFreezeGroupDivider()
            CallFreezeSwitchRow(
                icon = Icons.Rounded.RestartAlt,
                iconBg = iconTintBg(c.amber, c.isDark),
                iconTint = c.amber,
                title = "Reboot Re-apply",
                subtitle = "Root silent · Shizuku alert",
                checked = rebootReapply,
                onCheckedChange = {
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
                subtitle = "Reset network & VoLTE",
                badgeText = "Restore",
                badgeTint = c.coral,
                onClick = {
                    onForceRestore()
                }
            )
        }

        CallFreezeSectionTitle("Diagnostics")
        CallFreezeGroupCard {
            CallFreezeActionRow(
                icon = Icons.Rounded.Description,
                iconBg = iconTintBg(c.cyan, c.isDark),
                iconTint = c.cyan,
                title = "Logs",
                subtitle = "Activity & report",
                badgeText = "$logsCount",
                badgeTint = c.cyan,
                showChevron = true,
                onClick = onOpenLogs
            )
        }

        if (AdsManager.isPrivacyOptionsRequired) {
            CallFreezeSectionTitle("Privacy")
            CallFreezeGroupCard {
                CallFreezeActionRow(
                    icon = Icons.Rounded.PrivacyTip,
                    iconBg = iconTintBg(c.cyan, c.isDark),
                    iconTint = c.cyan,
                    title = "Ad Privacy",
                    subtitle = "Manage consent",
                    showChevron = true,
                    onClick = {
                        context.findActivity()?.let { act ->
                            AdsManager.showPrivacyOptionsForm(act) { msg -> onToast(msg) }
                        }
                    }
                )
            }
        }

        CallFreezeSectionTitle("About")
        CallFreezeGroupCard {
            CallFreezeActionRow(
                icon = Icons.Rounded.SystemUpdate,
                iconBg = iconTintBg(c.cyan, c.isDark),
                iconTint = c.cyan,
                title = if (isCheckingUpdate) "Checking…" else "Check Updates",
                subtitle = "GitHub Releases",
                badgeText = "v${BuildConfig.VERSION_NAME}",
                badgeTint = c.cyan,
                showChevron = true,
                onClick = { if (!isCheckingUpdate) onCheckUpdates() }
            )
            CallFreezeGroupDivider()
            CallFreezeActionRow(
                icon = Icons.Rounded.Code,
                iconBg = iconTintBg(c.accent, c.isDark),
                iconTint = c.accent,
                title = "Source Code",
                subtitle = "GitHub",
                showChevron = true,
                onClick = { openExternalUrl(context, UpdateChecker.REPO_URL) }
            )
            CallFreezeGroupDivider()
            CallFreezeActionRow(
                icon = Icons.Rounded.Share,
                iconBg = iconTintBg(c.mint, c.isDark),
                iconTint = c.mint,
                title = "Share",
                subtitle = "Share app link",
                showChevron = true,
                onClick = { shareCallFreezeUrl(context, UpdateChecker.REPO_URL) }
            )
            CallFreezeGroupDivider()
            CallFreezeActionRow(
                icon = Icons.Rounded.Shield,
                iconBg = iconTintBg(c.muted, c.isDark),
                iconTint = c.muted,
                title = "Privacy Policy",
                subtitle = "Ads, consent & local data",
                showChevron = true,
                onClick = { openExternalUrl(context, "https://sachinmandawi.github.io/callfreeze-privacy/") }
            )
        }
        Spacer(Modifier.navigationBarsPadding().height(92.dp))
    }
}
