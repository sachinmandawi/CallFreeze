package com.callfreeze.app.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sachinmandawi.themes.AppThemePalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

data class InstalledAppItem(val packageName: String, val label: String)

private object AppIconCache {
    val cache = LruCache<String, ImageBitmap>(180)
}

@Composable
fun RulesScreen(
    appRulesEnabled: Boolean,
    selectedPackages: Set<String>,
    hasBackendAccess: Boolean,
    onToggleAppRules: (Boolean) -> Unit,
    onTogglePackage: (String) -> Unit,
    onClearPackages: () -> Unit,
    onOpenPermissions: () -> Unit
) {
    val context = LocalContext.current
    val appCtx = remember(context) { context.applicationContext }
    val keyboardController = LocalSoftwareKeyboardController.current
    val c = AppThemePalette
    val cardBg = themeCardBg()

    var searchQuery by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<InstalledAppItem>?>(null) }

    BackHandler(enabled = searchQuery.isNotEmpty()) {
        keyboardController?.hide()
        searchQuery = ""
    }

    LaunchedEffect(appCtx) {
        apps = withContext(Dispatchers.IO) {
            try {
                val pm = appCtx.packageManager
                val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                pm.queryIntentActivities(intent, 0)
                    .mapNotNull { ri ->
                        val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
                        if (pkg == appCtx.packageName) return@mapNotNull null
                        InstalledAppItem(
                            packageName = pkg,
                            label = ri.loadLabel(pm)?.toString().orEmpty().ifBlank { pkg }
                        )
                    }
                    .distinctBy { it.packageName }
                    .sortedBy { it.label.lowercase(Locale.ROOT) }
            } catch (_: Throwable) {
                emptyList()
            }
        }
    }

    val filtered = remember(apps, searchQuery, selectedPackages) {
        val loaded = apps ?: return@remember emptyList()
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        val matches = if (q.isEmpty()) {
            loaded
        } else {
            loaded.filter {
                it.label.lowercase(Locale.ROOT).contains(q) ||
                    it.packageName.lowercase(Locale.ROOT).contains(q)
            }
        }
        matches.sortedWith(
            compareByDescending<InstalledAppItem> { it.packageName in selectedPackages }
                .thenBy { it.label.lowercase(Locale.ROOT) }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
    ) {
        item(key = "app_rules_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "PER-APP FREEZE (${selectedPackages.size})",
                    color = c.muted,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (selectedPackages.isNotEmpty()) {
                    Text(
                        text = "Clear all",
                        color = c.coral,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onClearPackages() }
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }

        item(key = "app_rules_top") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .background(cardBg)
            ) {
                CallFreezeSwitchRow(
                    icon = Icons.Rounded.Apps,
                    iconBg = iconTintBg(c.accent, c.isDark),
                    iconTint = c.accent,
                    title = "App Auto-Freeze",
                    subtitle = "Freeze on open · 10s exit grace",
                    checked = appRulesEnabled,
                    onCheckedChange = onToggleAppRules
                )
                if (appRulesEnabled && !hasBackendAccess) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(iconTintBg(c.amber, c.isDark))
                            .clickable(onClick = onOpenPermissions)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Warning, null, tint = c.amber, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Allow Shizuku or Root",
                            color = c.text,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                CallFreezeGroupDivider(startPadding = 14.dp)
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search apps…", color = c.muted, fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = c.muted, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = c.muted, modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = c.accent,
                        unfocusedBorderColor = c.line,
                        focusedTextColor = c.text,
                        unfocusedTextColor = c.text
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }

        if (apps == null) {
            item(key = "app_rules_loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp))
                        .background(cardBg)
                        .padding(vertical = 26.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(color = c.accent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        Text("Loading apps…", color = c.muted, fontSize = 12.5.sp)
                    }
                }
            }
        } else if (filtered.isEmpty()) {
            item(key = "app_rules_empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp))
                        .background(cardBg)
                        .padding(horizontal = 16.dp, vertical = 20.dp)
                ) {
                    Text("No apps found", color = c.muted, fontSize = 12.5.sp)
                }
            }
        } else {
            itemsIndexed(
                items = filtered,
                key = { _, app -> app.packageName }
            ) { idx, app ->
                val isLast = idx == filtered.lastIndex
                val rowShape = if (isLast) {
                    RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp)
                } else {
                    RoundedCornerShape(0.dp)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(rowShape)
                        .background(cardBg)
                        .animateItem()
                ) {
                    AppRuleRow(
                        app = app,
                        checked = app.packageName in selectedPackages,
                        onClick = { onTogglePackage(app.packageName) }
                    )
                    if (!isLast) CallFreezeGroupDivider(startPadding = 62.dp)
                }
            }
        }

        item(key = "bottom_spacer") {
            Spacer(Modifier.navigationBarsPadding().height(92.dp))
        }
    }
}

@Composable
private fun AppRuleRow(app: InstalledAppItem, checked: Boolean, onClick: () -> Unit) {
    val appCtx = LocalContext.current.applicationContext
    val c = AppThemePalette
    val pkg = app.packageName

    var iconBitmap by remember(pkg) { mutableStateOf(AppIconCache.cache.get(pkg)) }
    LaunchedEffect(pkg) {
        if (iconBitmap != null) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            try {
                val drawable = appCtx.packageManager.getApplicationIcon(pkg)
                drawableToBoundedBitmap(drawable)?.asImageBitmap()?.also {
                    AppIconCache.cache.put(pkg, it)
                }
            } catch (_: PackageManager.NameNotFoundException) {
                null
            } catch (_: Throwable) {
                null
            }
        }
        iconBitmap = loaded
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val bmp = iconBitmap
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = app.label,
                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(9.dp))
            )
        } else {
            Box(
                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(c.surface2),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Apps, null, tint = c.muted, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(app.label, color = c.text, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(pkg, color = c.muted, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            colors = CheckboxDefaults.colors(checkedColor = c.accent, uncheckedColor = c.muted, checkmarkColor = c.onAccent)
        )
    }
}

private fun drawableToBoundedBitmap(drawable: Drawable): Bitmap? = try {
    val size = maxOf(drawable.intrinsicWidth, drawable.intrinsicHeight).coerceIn(1, 96)
    Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { bmp ->
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
    }
} catch (_: Throwable) {
    null
}
