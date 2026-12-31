package com.callfreeze.app.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.callfreeze.app.util.ScheduleLogic
import com.sachinmandawi.themes.AppThemePalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale

data class InstalledAppItem(val packageName: String, val label: String)

private object AppIconCache {
    val cache = LruCache<String, ImageBitmap>(180)
}

@Composable
fun RulesScreen(
    appRulesEnabled: Boolean,
    selectedPackages: Set<String>,
    dndSyncEnabled: Boolean,
    scheduleEnabled: Boolean,
    startHour: Int,
    startMinute: Int,
    endHour: Int,
    endMinute: Int,
    scheduleDays: Set<Int>,
    hasBackendAccess: Boolean,
    onToggleAppRules: (Boolean) -> Unit,
    onTogglePackage: (String) -> Unit,
    onClearPackages: () -> Unit,
    onToggleDndSync: (Boolean) -> Unit,
    onToggleSchedule: (Boolean) -> Unit,
    onUpdateScheduleTimes: (Int, Int, Int, Int) -> Unit,
    onToggleScheduleDay: (Int) -> Unit,
    onOpenPermissions: () -> Unit
) {
    val context = LocalContext.current
    val appCtx = remember(context) { context.applicationContext }
    val c = AppThemePalette
    val cardBg = themeCardBg()

    var searchQuery by remember { mutableStateOf("") }
    var editingStartTime by remember { mutableStateOf(false) }
    var editingEndTime by remember { mutableStateOf(false) }
    var apps by remember { mutableStateOf<List<InstalledAppItem>?>(null) }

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
        // Automation toggles
        item(key = "smart_header") {
            CallFreezeSectionTitle("Smart Auto-Freeze")
        }
        item(key = "smart_card") {
            CallFreezeGroupCard {
                CallFreezeSwitchRow(
                    icon = Icons.Rounded.DoNotDisturbOn,
                    iconBg = iconTintBg(c.violet, c.isDark),
                    iconTint = c.violet,
                    title = "DND Sync",
                    subtitle = "Freeze with DND",
                    checked = dndSyncEnabled,
                    onCheckedChange = {
                        doVibrate(context, 24L)
                        onToggleDndSync(it)
                    }
                )
                CallFreezeGroupDivider()
                CallFreezeSwitchRow(
                    icon = Icons.Rounded.Schedule,
                    iconBg = iconTintBg(c.cyan, c.isDark),
                    iconTint = c.cyan,
                    title = "Daily Schedule",
                    subtitle = "${ScheduleLogic.formatTime12Hour(startHour, startMinute)} → ${ScheduleLogic.formatTime12Hour(endHour, endMinute)}",
                    checked = scheduleEnabled,
                    onCheckedChange = {
                        doVibrate(context, 24L)
                        onToggleSchedule(it)
                    }
                )
                if (scheduleEnabled) {
                    CallFreezeGroupDivider(startPadding = 14.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TimeChip(
                            label = "Start",
                            value = ScheduleLogic.formatTime12Hour(startHour, startMinute),
                            onClick = { editingStartTime = true },
                            modifier = Modifier.weight(1f)
                        )
                        TimeChip(
                            label = "End",
                            value = ScheduleLogic.formatTime12Hour(endHour, endMinute),
                            onClick = { editingEndTime = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    val days = listOf(
                        Calendar.SUNDAY to "S",
                        Calendar.MONDAY to "M",
                        Calendar.TUESDAY to "T",
                        Calendar.WEDNESDAY to "W",
                        Calendar.THURSDAY to "T",
                        Calendar.FRIDAY to "F",
                        Calendar.SATURDAY to "S"
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        days.forEach { (dayInt, letter) ->
                            val active = dayInt in scheduleDays
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (active) c.accent else c.surface2)
                                    .clickable {
                                        doVibrate(context, 18L)
                                        onToggleScheduleDay(dayInt)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    letter,
                                    color = if (active) c.onAccent else c.muted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        // Per-App Auto Freeze header + Clear chip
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
                            .clickable {
                                doVibrate(context, 18L)
                                onClearPackages()
                            }
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }

        // Top rounded slice of the Per-App card (master toggle + search box)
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
                    subtitle = "Freeze on open",
                    checked = appRulesEnabled,
                    onCheckedChange = {
                        doVibrate(context, 24L)
                        onToggleAppRules(it)
                    }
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
                        CircularProgressIndicator(
                            color = c.accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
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
                        onClick = {
                            doVibrate(context, 18L)
                            onTogglePackage(app.packageName)
                        }
                    )
                    if (!isLast) CallFreezeGroupDivider(startPadding = 62.dp)
                }
            }
        }

        item(key = "bottom_spacer") {
            Spacer(Modifier.height(18.dp))
        }
    }

    if (editingStartTime) {
        SimpleTimePickerDialog(
            title = "Start Time",
            initialHour = startHour,
            initialMinute = startMinute,
            onDismiss = { editingStartTime = false },
            onConfirm = { h, m ->
                editingStartTime = false
                onUpdateScheduleTimes(h, m, endHour, endMinute)
            }
        )
    }
    if (editingEndTime) {
        SimpleTimePickerDialog(
            title = "End Time",
            initialHour = endHour,
            initialMinute = endMinute,
            onDismiss = { editingEndTime = false },
            onConfirm = { h, m ->
                editingEndTime = false
                onUpdateScheduleTimes(startHour, startMinute, h, m)
            }
        )
    }
}

@Composable
private fun TimeChip(label: String, value: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = AppThemePalette
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(c.surface2)
            .border(1.dp, c.line, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) {
        Text(label, color = c.muted, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
        Text(value, color = c.accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun AppRuleRow(app: InstalledAppItem, checked: Boolean, onClick: () -> Unit) {
    val appCtx = LocalContext.current.applicationContext
    val c = AppThemePalette
    val pkg = app.packageName

    // Keyed strictly by packageName so recycled/reordered rows can NEVER display another app's icon.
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
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(c.surface2),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Apps, null, tint = c.muted, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                app.label,
                color = c.text,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                pkg,
                color = c.muted,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            colors = CheckboxDefaults.colors(
                checkedColor = c.accent,
                uncheckedColor = c.muted,
                checkmarkColor = c.onAccent
            )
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

@Composable
private fun SimpleTimePickerDialog(
    title: String,
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    val c = AppThemePalette
    val parts = remember(initialHour, initialMinute) { ScheduleLogic.to12HourParts(initialHour, initialMinute) }
    var hour12 by remember(initialHour, initialMinute) { mutableIntStateOf(parts.hour12) }
    var minute by remember(initialHour, initialMinute) { mutableIntStateOf(parts.minute) }
    var isPm by remember(initialHour, initialMinute) { mutableStateOf(parts.isPm) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(c.surface)
                .border(1.dp, c.line, RoundedCornerShape(22.dp))
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(title, color = c.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StepperBox(
                    "Hour",
                    "%02d".format(Locale.US, hour12),
                    onUp = { hour12 = if (hour12 >= 12) 1 else hour12 + 1 },
                    onDown = { hour12 = if (hour12 <= 1) 12 else hour12 - 1 }
                )
                Text(":", color = c.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                StepperBox(
                    "Min",
                    "%02d".format(Locale.US, minute),
                    onUp = { minute = (minute + 5) % 60 },
                    onDown = { minute = (minute + 55) % 60 }
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.pillActive)
                        .clickable { isPm = !isPm }
                        .padding(horizontal = 12.dp, vertical = 14.dp)
                ) {
                    Text(if (isPm) "PM" else "AM", color = c.accent, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = c.surface2, contentColor = c.text),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) { Text("Cancel") }
                Button(
                    onClick = { onConfirm(ScheduleLogic.to24Hour(hour12, isPm), minute) },
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) { Text("Save", fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun StepperBox(label: String, value: String, onUp: () -> Unit, onDown: () -> Unit) {
    val c = AppThemePalette
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "▲",
            color = c.accent,
            fontSize = 16.sp,
            modifier = Modifier
                .clickable(onClick = onUp)
                .padding(horizontal = 14.dp, vertical = 4.dp)
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(c.surface2)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(value, color = c.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Text(
            "▼",
            color = c.accent,
            fontSize = 16.sp,
            modifier = Modifier
                .clickable(onClick = onDown)
                .padding(horizontal = 14.dp, vertical = 4.dp)
        )
        Text(label, color = c.muted, fontSize = 10.sp)
    }
}
