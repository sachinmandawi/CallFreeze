package com.callfreeze.app.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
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
    val keyboardController = LocalSoftwareKeyboardController.current
    val c = AppThemePalette
    val cardBg = themeCardBg()

    var searchQuery by remember { mutableStateOf("") }
    var editingStartTime by remember { mutableStateOf(false) }
    var editingEndTime by remember { mutableStateOf(false) }
    var apps by remember { mutableStateOf<List<InstalledAppItem>?>(null) }

    BackHandler(enabled = searchQuery.isNotEmpty()) {
        doVibrate(context, 14L)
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
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(c.surface2)
                                    .clickable {
                                        doVibrate(context, 18L)
                                        editingStartTime = true
                                    }
                                    .padding(10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("FREEZE", color = c.muted, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        ScheduleLogic.formatTime12Hour(startHour, startMinute),
                                        color = c.coral,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(c.surface2)
                                    .clickable {
                                        doVibrate(context, 18L)
                                        editingEndTime = true
                                    }
                                    .padding(10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("RESTORE", color = c.muted, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        ScheduleLogic.formatTime12Hour(endHour, endMinute),
                                        color = c.mint,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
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
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            days.forEach { (dayInt, letter) ->
                                val active = dayInt in scheduleDays
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(10.dp))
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
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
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
        ModernTimeInputDialog(
            title = "Freeze Time",
            initialHour24 = startHour,
            initialMinute = startMinute,
            onDismiss = { editingStartTime = false },
            onConfirm = { h, m ->
                editingStartTime = false
                onUpdateScheduleTimes(h, m, endHour, endMinute)
            }
        )
    }
    if (editingEndTime) {
        ModernTimeInputDialog(
            title = "Restore Time",
            initialHour24 = endHour,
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

/** Reused directly from CleanBar ModernTimeInputDialog. */
@Composable
private fun ModernTimeInputDialog(
    title: String,
    initialHour24: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (hour24: Int, minute: Int) -> Unit
) {
    val c = AppThemePalette
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val minuteFocusRequester = remember { FocusRequester() }
    val initial = remember(initialHour24, initialMinute) {
        ScheduleLogic.to12HourParts(initialHour24, initialMinute)
    }

    var hourText by remember(initialHour24, initialMinute) {
        mutableStateOf(String.format(Locale.US, "%02d", initial.hour12))
    }
    var minuteText by remember(initialHour24, initialMinute) {
        mutableStateOf(String.format(Locale.US, "%02d", initial.minute))
    }
    var isPm by remember(initialHour24, initialMinute) { mutableStateOf(initial.isPm) }
    var hourFocused by remember { mutableStateOf(false) }
    var minFocused by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    fun submitTime() {
        val h12 = hourText.toIntOrNull()
        val m = minuteText.toIntOrNull()
        when {
            h12 == null || h12 !in 1..12 -> errorText = "Enter hour between 1 and 12"
            m == null || m !in 0..59 -> errorText = "Enter minute between 00 and 59"
            else -> {
                keyboardController?.hide()
                doVibrate(context)
                onConfirm(ScheduleLogic.to24Hour(h12, isPm), m)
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
                    text = title,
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
                    TimeDigitBox(
                        value = hourText,
                        label = "HR",
                        focused = hourFocused,
                        imeAction = ImeAction.Next,
                        keyboardActions = KeyboardActions(
                            onNext = { minuteFocusRequester.requestFocus() }
                        ),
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

                    TimeDigitBox(
                        value = minuteText,
                        label = "MIN",
                        focused = minFocused,
                        imeAction = ImeAction.Done,
                        keyboardActions = KeyboardActions(
                            onDone = { submitTime() }
                        ),
                        onFocusChange = { minFocused = it },
                        onValueChange = { raw ->
                            minuteText = raw.filter { it.isDigit() }.take(2)
                            errorText = null
                        },
                        modifier = Modifier.weight(1f),
                        fieldModifier = Modifier.focusRequester(minuteFocusRequester)
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    Column(
                        modifier = Modifier
                            .padding(bottom = 15.dp)
                            .width(48.dp)
                            .height(52.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.bg)
                            .border(1.dp, c.line, RoundedCornerShape(10.dp))
                            .padding(2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        PeriodChip(
                            label = "AM",
                            selected = !isPm,
                            onClick = {
                                doVibrate(context)
                                isPm = false
                            },
                            modifier = Modifier.weight(1f)
                        )
                        PeriodChip(
                            label = "PM",
                            selected = isPm,
                            onClick = {
                                doVibrate(context)
                                isPm = true
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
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
                        onClick = onDismiss,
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
                        Text("Cancel", fontSize = 11.5.sp, maxLines = 1)
                    }

                    Button(
                        onClick = { submitTime() },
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
private fun TimeDigitBox(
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

@Composable
private fun PeriodChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = AppThemePalette
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) c.accent else Color.Transparent)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) c.onAccent else c.muted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
