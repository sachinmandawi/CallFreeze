package com.callfreeze.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CallFreezeSectionTitle("Appearance")
        CallFreezeGroupCard {
            CallFreezeActionRow(
                icon = Icons.Rounded.Palette,
                iconBg = iconTintBg(c.accent, c.isDark),
                iconTint = c.accent,
                title = "Themes",
                subtitle = "Current: $themeName · Unlock themes via rewarded ad",
                showChevron = true,
                onClick = onOpenThemes
            )
        }

        CallFreezeSectionTitle("Access & Safety")
        CallFreezeGroupCard {
            CallFreezeActionRow(
                icon = Icons.Rounded.Security,
                iconBg = iconTintBg(c.mint, c.isDark),
                iconTint = c.mint,
                title = "Permissions",
                subtitle = "Shizuku, battery optimization, notifications & alarms",
                badgeText = backendLabel,
                badgeTint = if (backendLabel == "No Access") c.coral else c.mint,
                showChevron = true,
                onClick = onOpenPermissions
            )
            CallFreezeGroupDivider()
            CallFreezeSwitchRow(
                icon = Icons.Rounded.Terminal,
                iconBg = iconTintBg(c.violet, c.isDark),
                iconTint = c.violet,
                title = "Prefer Root Over Shizuku",
                subtitle = "Uses su -c when rooted (KernelSU / Magisk / APatch)",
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
                subtitle = "Silent with Root; notification reminder with Shizuku",
                checked = rebootReapply,
                onCheckedChange = {
                    doVibrate(context, 24L)
                    onToggleRebootReapply(it)
                }
            )
            CallFreezeGroupDivider()
            CallFreezeActionRow(
                icon = Icons.Rounded.RestartAlt,
                iconBg = iconTintBg(c.coral, c.isDark),
                iconTint = c.coral,
                title = "Emergency Restore Now",
                subtitle = "Force restore original network masks & re-enable VoLTE",
                onClick = onForceRestore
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

        CallFreezeSectionTitle("About")
        CallFreezeGroupCard {
            CallFreezeActionRow(
                icon = Icons.Rounded.SystemUpdate,
                iconBg = iconTintBg(c.cyan, c.isDark),
                iconTint = c.cyan,
                title = if (isCheckingUpdate) "Checking updates…" else "Check for Updates",
                subtitle = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · GitHub Releases",
                badgeText = if (BuildConfig.USING_TEST_ADS) "Test Ads" else null,
                badgeTint = c.amber,
                showChevron = true,
                onClick = onCheckUpdates
            )
            CallFreezeGroupDivider()
            CallFreezeActionRow(
                icon = Icons.Rounded.Code,
                iconBg = iconTintBg(c.accent, c.isDark),
                iconTint = c.accent,
                title = "Source Code on GitHub",
                subtitle = "sachinmandawi/CallFreeze",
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
        }
        Spacer(Modifier.height(12.dp))
    }
}
