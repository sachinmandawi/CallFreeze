package com.callfreeze.app.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.PhonelinkLock
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.callfreeze.app.core.FreezePrefs
import com.callfreeze.app.util.ScheduleLogic
import com.sachinmandawi.themes.AppThemePalette
import java.util.Calendar
import java.util.Locale

@Composable
fun AutoScreen(
    dndSyncEnabled: Boolean,
    scheduleEnabled: Boolean,
    startHour: Int,
    startMinute: Int,
    endHour: Int,
    endMinute: Int,
    scheduleDays: Set<Int>,
    chargingFreezeEnabled: Boolean,
    autoHealEnabled: Boolean,
    lowBatteryRestoreEnabled: Boolean,
    screenOffRestoreEnabled: Boolean,
    onToggleDndSync: (Boolean) -> Unit,
    onToggleSchedule: (Boolean) -> Unit,
    onUpdateScheduleTimes: (Int, Int, Int, Int) -> Unit,
    onToggleScheduleDay: (Int) -> Unit,
    onToggleChargingFreeze: (Boolean) -> Unit,
    onToggleAutoHeal: (Boolean) -> Unit,
    onToggleLowBatteryRestore: (Boolean) -> Unit,
    onToggleScreenOffRestore: (Boolean) -> Unit
) {
    val c = AppThemePalette
    var editingStartTime by remember { mutableStateOf(false) }
    var editingEndTime by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CallFreezeSectionTitle("Smart Auto-Freeze")
        CallFreezeGroupCard {
            CallFreezeSwitchRow(
                icon = Icons.Rounded.DoNotDisturbOn,
                iconBg = iconTintBg(c.violet, c.isDark),
                iconTint = c.violet,
                title = "DND Sync",
                subtitle = "Freeze with DND",
                checked = dndSyncEnabled,
                onCheckedChange = onToggleDndSync
            )
            CallFreezeGroupDivider()
            CallFreezeSwitchRow(
                icon = Icons.Rounded.Schedule,
                iconBg = iconTintBg(c.cyan, c.isDark),
                iconTint = c.cyan,
                title = "Daily Schedule",
                subtitle = "${ScheduleLogic.formatTime12Hour(startHour, startMinute)} → ${ScheduleLogic.formatTime12Hour(endHour, endMinute)}",
                checked = scheduleEnabled,
                onCheckedChange = onToggleSchedule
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
                                .clickable { editingStartTime = true }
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
                                .clickable { editingEndTime = true }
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
                                    .clickable { onToggleScheduleDay(dayInt) },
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
            CallFreezeGroupDivider()
            CallFreezeSwitchRow(
                icon = Icons.Rounded.Bolt,
                iconBg = iconTintBg(c.amber, c.isDark),
                iconTint = c.amber,
                title = "Charging Freeze",
                subtitle = "Freeze on plug-in · Restore on unplug",
                checked = chargingFreezeEnabled,
                onCheckedChange = onToggleChargingFreeze
            )
            CallFreezeGroupDivider()
            CallFreezeSwitchRow(
                icon = Icons.Rounded.HealthAndSafety,
                iconBg = iconTintBg(c.mint, c.isDark),
                iconTint = c.mint,
                title = "Auto-Heal Watchdog",
                subtitle = "Re-apply if system resets mask",
                checked = autoHealEnabled,
                onCheckedChange = onToggleAutoHeal
            )
        }

        CallFreezeSectionTitle("Auto-Restore Safety")
        CallFreezeGroupCard {
            CallFreezeSwitchRow(
                icon = Icons.Rounded.BatteryAlert,
                iconBg = iconTintBg(c.coral, c.isDark),
                iconTint = c.coral,
                title = "Low-Battery Restore",
                subtitle = "Restore at ≤ ${FreezePrefs.LOW_BATTERY_THRESHOLD_PCT}%",
                checked = lowBatteryRestoreEnabled,
                onCheckedChange = onToggleLowBatteryRestore
            )
            CallFreezeGroupDivider()
            CallFreezeSwitchRow(
                icon = Icons.Rounded.PhonelinkLock,
                iconBg = iconTintBg(c.mint, c.isDark),
                iconTint = c.mint,
                title = "Screen-Off Restore",
                subtitle = "Restore after 15m off",
                checked = screenOffRestoreEnabled,
                onCheckedChange = onToggleScreenOffRestore
            )
        }

        Spacer(Modifier.navigationBarsPadding().height(92.dp))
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
                    AutoTimeDigitBox(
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

                    AutoTimeDigitBox(
                        value = minuteText,
                        label = "MIN",
                        focused = minFocused,
                        imeAction = ImeAction.Done,
                        keyboardActions = KeyboardActions(onDone = { submitTime() }),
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
                        AutoPeriodChip(
                            label = "AM",
                            selected = !isPm,
                            onClick = { isPm = false },
                            modifier = Modifier.weight(1f)
                        )
                        AutoPeriodChip(
                            label = "PM",
                            selected = isPm,
                            onClick = { isPm = true },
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
                        colors = ButtonDefaults.buttonColors(containerColor = c.surface2, contentColor = c.muted),
                        border = BorderStroke(1.dp, c.line),
                        shape = RoundedCornerShape(9.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.weight(1f).height(32.dp)
                    ) {
                        Text("Cancel", fontSize = 11.5.sp, maxLines = 1)
                    }

                    Button(
                        onClick = { submitTime() },
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                        shape = RoundedCornerShape(9.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.weight(1.15f).height(32.dp)
                    ) {
                        Text("Set", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun AutoTimeDigitBox(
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
private fun AutoPeriodChip(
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
