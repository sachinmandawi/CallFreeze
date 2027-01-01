package com.callfreeze.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import kotlin.math.abs
import kotlin.math.exp
import com.callfreeze.app.ads.AdsManager
import com.callfreeze.app.ads.ThemeUnlockManager
import com.callfreeze.app.ads.ThemeUnlockRules
import com.callfreeze.app.core.CallFreezeController
import com.callfreeze.app.core.FreezePrefs
import com.callfreeze.app.core.FreezeReason
import com.callfreeze.app.core.ShellBackend
import com.callfreeze.app.core.SimSlotMode
import com.callfreeze.app.service.FreezeMonitorService
import com.callfreeze.app.shizuku.ShizukuManager
import com.callfreeze.app.ui.AutoScreen
import com.callfreeze.app.ui.CallFreezeBottomToast
import com.callfreeze.app.ui.HomeScreen
import com.callfreeze.app.ui.LogsScreen
import com.callfreeze.app.ui.PermissionsScreen
import com.callfreeze.app.ui.RulesScreen
import com.callfreeze.app.ui.SettingsScreen
import com.callfreeze.app.ui.ThemesScreen
import com.callfreeze.app.ui.countGrantedPermissions
import com.callfreeze.app.ui.iconTintBg
import com.callfreeze.app.ui.openExternalUrl
import com.callfreeze.app.ui.theme.CallFreezeTheme
import com.callfreeze.app.ui.tintedInsetBg
import com.callfreeze.app.util.AppLogger
import com.callfreeze.app.util.ScheduleHelper
import com.callfreeze.app.util.UpdateChecker
import com.callfreeze.app.util.UpdateNotificationHelper
import com.sachinmandawi.themes.AppThemeMeta
import com.sachinmandawi.themes.AppThemePalette
import com.sachinmandawi.themes.ThemeCatalog
import com.sachinmandawi.themes.ThemePreferences
import com.sachinmandawi.themes.themeScreenWallpaper
import com.sachinmandawi.updater.UpdateAvailableDialog
import com.sachinmandawi.updater.UpdateCardInfo
import com.sachinmandawi.updater.UpdateDialogColors
import com.sachinmandawi.updater.UpdateDialogState
import com.sachinmandawi.updater.UpdateDownloadDialog
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku
import java.io.File

private enum class MainTab(val label: String, val icon: ImageVector?) {
    HOME("Freeze", null),
    APPS("Apps", Icons.Rounded.Apps),
    AUTO("Auto", Icons.Rounded.Bolt),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

private enum class SubPage { NONE, THEMES, PERMISSIONS, LOGS }

class MainActivity : ComponentActivity() {

    private var shizukuRunningState by mutableStateOf(false)
    private var shizukuGrantedState by mutableStateOf(false)
    private var rootAvailableState by mutableStateOf(false)
    private var shizukuResultSeq by mutableIntStateOf(0)
    private var shizukuActivityLeftSeq by mutableIntStateOf(0)
    private var resumeSeq by mutableIntStateOf(0)
    private var openUpdateCheckSeq by mutableIntStateOf(0)
    private var pendingShizukuPromptAfterNotif = false

    private val initialNotifLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                FreezeMonitorService.stopIfNotNeeded(this)
            }
            resumeSeq++
            refreshPrivilegeState()
            if (pendingShizukuPromptAfterNotif) {
                pendingShizukuPromptAfterNotif = false
                promptInitialShizukuIfReady()
            }
        }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        runOnUiThread { refreshPrivilegeState() }
    }
    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        runOnUiThread { refreshPrivilegeState() }
    }
    private val permResultListener = Shizuku.OnRequestPermissionResultListener { reqCode, grantResult ->
        if (reqCode == ShizukuManager.SHIZUKU_REQ_CODE) {
            ShizukuManager.recordPermissionEvent("result:$grantResult")
            runOnUiThread {
                shizukuResultSeq++
                refreshPrivilegeState()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppLogger.installCrashCapture(this)

        runCatching {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permResultListener)
        }
        refreshPrivilegeState()

        val themePrefs = ThemePreferences.getInstance(this)
        val unlockMgr = ThemeUnlockManager.getInstance(this)

        setContent {
            val rawSelection by themePrefs.selection.collectAsState()
            val unlockedIds by unlockMgr.unlockedIds.collectAsState()
            val supportsMaterial = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            val safeSelection = remember(rawSelection, unlockedIds, supportsMaterial) {
                ThemeUnlockRules.resolveSafeSelection(rawSelection, unlockedIds, supportsMaterial)
            }

            CallFreezeTheme(
                themeMode = safeSelection.mode,
                lightThemeId = safeSelection.lightThemeId,
                darkThemeId = safeSelection.darkThemeId
            ) {
                val c = AppThemePalette
                DisposableEffect(c.isDark, c.bg, c.bar) {
                    window.setBackgroundDrawable(ColorDrawable(c.bg.toArgb()))
                    enableEdgeToEdge(
                        statusBarStyle = if (c.isDark) SystemBarStyle.dark(Color.Transparent.toArgb())
                        else SystemBarStyle.light(Color.Transparent.toArgb(), Color.Transparent.toArgb()),
                        navigationBarStyle = if (c.isDark) SystemBarStyle.dark(Color.Transparent.toArgb())
                        else SystemBarStyle.light(Color.Transparent.toArgb(), Color.Transparent.toArgb())
                    )
                    onDispose {}
                }

                CallFreezeRoot(
                    themeMode = safeSelection.mode,
                    lightThemeId = safeSelection.lightThemeId,
                    darkThemeId = safeSelection.darkThemeId,
                    unlockedIds = unlockedIds,
                    shizukuRunning = shizukuRunningState,
                    shizukuGranted = shizukuGrantedState,
                    rootAvailable = rootAvailableState,
                    shizukuResultSeq = shizukuResultSeq,
                    shizukuActivityLeftSeq = shizukuActivityLeftSeq,
                    resumeSeq = resumeSeq,
                    openUpdateCheckSeq = openUpdateCheckSeq,
                    onRefreshPrivileges = { refreshPrivilegeState() },
                    onRequestShizuku = { ShizukuManager.requestPermission() },
                    onUnlockThemeId = { unlockMgr.unlock(it) },
                    onSetThemeMode = { themePrefs.setMode(it) },
                    onSelectTheme = { spec, mode -> themePrefs.selectTheme(spec, mode) }
                )
            }
        }

        // Defer non-UI startup work until after the first frame paints to avoid blank cold-start delay.
        window.decorView.post {
            if (!isFinishing && !isDestroyed) {
                UpdateNotificationHelper.schedulePeriodicCheck(this)
                AdsManager.initialize(this)
                maybeRequestInitialPermissions()
                if (intent?.getBooleanExtra(UpdateNotificationHelper.EXTRA_OPEN_UPDATE_CHECK, false) == true) {
                    intent.removeExtra(UpdateNotificationHelper.EXTRA_OPEN_UPDATE_CHECK)
                    openUpdateCheckSeq++
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(UpdateNotificationHelper.EXTRA_OPEN_UPDATE_CHECK, false)) {
            intent.removeExtra(UpdateNotificationHelper.EXTRA_OPEN_UPDATE_CHECK)
            openUpdateCheckSeq++
        }
    }

    private fun maybeRequestInitialPermissions() {
        if (FreezePrefs.hasAskedInitialPermissions(this)) return
        FreezePrefs.setAskedInitialPermissions(this, true)
        val needsNotif = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsNotif) {
            pendingShizukuPromptAfterNotif = true
            runCatching { initialNotifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                .onFailure {
                    pendingShizukuPromptAfterNotif = false
                    promptInitialShizukuIfReady()
                }
        } else {
            promptInitialShizukuIfReady()
        }
    }

    private fun promptInitialShizukuIfReady() {
        if (isFinishing || isDestroyed) return
        if (!rootAvailableState && ShizukuManager.isShizukuAvailable() && !ShizukuManager.hasPermission()) {
            ShizukuManager.requestPermission()
        }
    }

    override fun onResume() {
        super.onResume()
        resumeSeq++
        refreshPrivilegeState()
    }

    override fun onPause() {
        super.onPause()
        shizukuActivityLeftSeq++
    }

    override fun onDestroy() {
        AdsManager.cancelPendingRequests(this)
        runCatching {
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            Shizuku.removeRequestPermissionResultListener(permResultListener)
        }
        super.onDestroy()
    }

    private fun refreshPrivilegeState() {
        shizukuRunningState = ShizukuManager.isShizukuAvailable()
        shizukuGrantedState = ShizukuManager.hasPermission()
        lifecycleScope.launch {
            rootAvailableState = ShellBackend.detectRoot(forceRefresh = true)
            CallFreezeController.refreshState(this@MainActivity)
            if (shizukuGrantedState || rootAvailableState) {
                CallFreezeController.refreshSimInfo(this@MainActivity)
            }
        }
    }
}

@Composable
private fun CallFreezeRoot(
    themeMode: com.sachinmandawi.themes.ThemeMode,
    lightThemeId: String,
    darkThemeId: String,
    unlockedIds: Set<String>,
    shizukuRunning: Boolean,
    shizukuGranted: Boolean,
    rootAvailable: Boolean,
    shizukuResultSeq: Int,
    shizukuActivityLeftSeq: Int,
    resumeSeq: Int,
    openUpdateCheckSeq: Int,
    onRefreshPrivileges: () -> Unit,
    onRequestShizuku: () -> com.callfreeze.app.shizuku.ShizukuPermissionRequestResult,
    onUnlockThemeId: (String) -> Unit,
    onSetThemeMode: (com.sachinmandawi.themes.ThemeMode) -> Unit,
    onSelectTheme: (com.sachinmandawi.themes.ThemeSpec, com.sachinmandawi.themes.ThemeMode?) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val c = AppThemePalette
    val meta = AppThemeMeta

    val uiState by CallFreezeController.state.collectAsState()
    val simInfos by CallFreezeController.simInfos.collectAsState()

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var subPage by remember { mutableStateOf(SubPage.NONE) }
    val tabStateHolder = rememberSaveableStateHolder()

    var simMode by remember { mutableStateOf(FreezePrefs.getSimSlotMode(context)) }
    var timerMinutes by remember { mutableIntStateOf(FreezePrefs.getTimerMinutes(context)) }
    var keep5gNr by remember { mutableStateOf(FreezePrefs.isKeep5gNr(context)) }
    var carrierOverride by remember { mutableStateOf(FreezePrefs.isCarrierOverrideEnabled(context)) }
    var appRulesEnabled by remember { mutableStateOf(FreezePrefs.isAppRulesEnabled(context)) }
    var appRulesPackages by remember { mutableStateOf(FreezePrefs.getAppRulesPackages(context)) }
    var dndSyncEnabled by remember { mutableStateOf(FreezePrefs.isDndSyncEnabled(context)) }
    var chargingFreezeEnabled by remember { mutableStateOf(FreezePrefs.isChargingFreezeEnabled(context)) }
    var autoHealEnabled by remember { mutableStateOf(FreezePrefs.isAutoHealEnabled(context)) }
    var lowBatteryRestoreEnabled by remember { mutableStateOf(FreezePrefs.isLowBatteryRestoreEnabled(context)) }
    var screenOffRestoreEnabled by remember { mutableStateOf(FreezePrefs.isScreenOffRestoreEnabled(context)) }
    var scheduleEnabled by remember { mutableStateOf(FreezePrefs.isScheduleEnabled(context)) }
    var startHour by remember { mutableIntStateOf(FreezePrefs.getStartHour(context)) }
    var startMinute by remember { mutableIntStateOf(FreezePrefs.getStartMinute(context)) }
    var endHour by remember { mutableIntStateOf(FreezePrefs.getEndHour(context)) }
    var endMinute by remember { mutableIntStateOf(FreezePrefs.getEndMinute(context)) }
    var scheduleDays by remember { mutableStateOf(FreezePrefs.getScheduleDays(context)) }
    var preferRoot by remember { mutableStateOf(FreezePrefs.isPreferRoot(context)) }
    var rebootReapply by remember { mutableStateOf(FreezePrefs.isRebootReapplyEnabled(context)) }

    var toastMessage by remember { mutableStateOf<String?>(null) }
    var toastJob by remember { mutableStateOf<Job?>(null) }

    // GitHub Releases updater state
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateDialogState by remember { mutableStateOf<UpdateDialogState>(UpdateDialogState.Hidden) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }

    fun showToast(msg: String) {
        toastJob?.cancel()
        toastMessage = msg
        toastJob = scope.launch {
            delay(2500L)
            toastMessage = null
        }
    }

    LaunchedEffect(Unit) {
        CallFreezeController.refreshState(context)
    }

    LaunchedEffect(simInfos) {
        val safe = CallFreezeController.resolveSafeSimMode(simMode, simInfos)
        if (safe != simMode) {
            simMode = safe
            FreezePrefs.setSimSlotMode(context, safe)
        }
    }

    fun checkUpdates(manual: Boolean) {
        if (checkingUpdate) return
        checkingUpdate = true
        scope.launch {
            val res = UpdateChecker.checkForUpdates()
            checkingUpdate = false
            res.fold(
                onSuccess = { info ->
                    FreezePrefs.setLastUpdateCheckMillis(context, System.currentTimeMillis())
                    if (info.hasUpdate) {
                        updateDialogState = UpdateDialogState.Available(
                            UpdateCardInfo(
                                latestVersion = info.latestVersion,
                                downloadUrl = info.downloadUrl,
                                releaseNotes = info.releaseNotes,
                                htmlUrl = info.htmlUrl
                            )
                        )
                    } else if (manual) {
                        showToast("You're on the latest version (${BuildConfig.VERSION_NAME})")
                    }
                },
                onFailure = { e ->
                    if (manual) showToast("Update check failed: ${e.message ?: "offline"}")
                }
            )
        }
    }

    LaunchedEffect(openUpdateCheckSeq) {
        if (openUpdateCheckSeq > 0) checkUpdates(manual = true)
    }

    BackHandler(enabled = subPage == SubPage.NONE && currentTab != MainTab.HOME) {
        currentTab = MainTab.HOME
    }

    val backdrop = tintedInsetBg()
    val wallpaperMod = if (meta.hasArt) Modifier.themeScreenWallpaper(meta.themeId, backdrop) else Modifier

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(backdrop)
                .then(wallpaperMod)
                .statusBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                val unlockedThemeCount = remember(unlockedIds) { ThemeUnlockRules.unlockedCatalogCount(unlockedIds) }
                val totalThemeCount = remember { ThemeCatalog.all.size }
                // CleanBar-style header with top-right Rewarded Themes pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Call", color = c.text, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.45).sp)
                        Text("Freeze", color = c.accent, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.45).sp)
                    }
                    val allUnlocked = unlockedThemeCount >= totalThemeCount
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(c.pillActive)
                            .border(1.dp, c.accent.copy(alpha = 0.48f), CircleShape)
                            .clickable {
                                subPage = SubPage.THEMES
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (allUnlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = c.accent,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (allUnlocked) "Themes" else "Themes $unlockedThemeCount/$totalThemeCount",
                            color = c.accent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    tabStateHolder.SaveableStateProvider(currentTab.name) {
                        when (currentTab) {
                            MainTab.HOME -> HomeScreen(
                                uiState = uiState,
                                simInfos = simInfos,
                                selectedSimMode = simMode,
                                timerMinutes = timerMinutes,
                                keep5gNr = keep5gNr,
                                carrierOverride = carrierOverride,
                                onToggleFreeze = {
                                    scope.launch {
                                        val res = CallFreezeController.toggle(context, FreezeReason.MANUAL)
                                        res.fold(
                                            onSuccess = { active ->
                                                if (active) {
                                                    FreezeMonitorService.start(context)
                                                    showToast("Calls frozen · Mobile data alive")
                                                } else {
                                                    FreezeMonitorService.stopIfNotNeeded(context)
                                                    showToast("Original network & VoLTE restored")
                                                }
                                            },
                                            onFailure = { e -> showToast(e.message ?: "Toggle failed") }
                                        )
                                    }
                                },
                                onSelectSimMode = {
                                    simMode = it
                                    FreezePrefs.setSimSlotMode(context, it)
                                    val hint = if (uiState.isActive) " · Applies next freeze" else ""
                                    showToast("Target: ${it.label}$hint")
                                },
                                onSelectTimerMinutes = {
                                    timerMinutes = it
                                    FreezePrefs.setTimerMinutes(context, it)
                                    val hint = if (uiState.isActive) " · Applies next freeze" else ""
                                    showToast(if (it == 0) "Auto-off timer disabled$hint" else "Auto-off set: ${com.callfreeze.app.ui.formatAutoOffDuration(it)}$hint")
                                },
                                onToggleKeep5gNr = {
                                    keep5gNr = it
                                    FreezePrefs.setKeep5gNr(context, it)
                                    val hint = if (uiState.isActive) " · Applies next freeze" else ""
                                    showToast((if (it) "Experimental 5G NR mask enabled" else "Safe LTE+ mask selected") + hint)
                                },
                                onToggleCarrierOverride = {
                                    carrierOverride = it
                                    FreezePrefs.setCarrierOverrideEnabled(context, it)
                                    showToast(if (it) "Carrier IMS override fallback enabled" else "Carrier override disabled")
                                },
                                onOpenPermissions = { subPage = SubPage.PERMISSIONS },
                                onForceRestore = {
                                    scope.launch {
                                        val res = CallFreezeController.restore(context, FreezeReason.MANUAL)
                                        FreezeMonitorService.stopIfNotNeeded(context)
                                        showToast(if (res.isSuccess) "Exact restore completed" else (res.exceptionOrNull()?.message ?: "Restore failed"))
                                    }
                                }
                            )

                            MainTab.APPS -> RulesScreen(
                                appRulesEnabled = appRulesEnabled,
                                selectedPackages = appRulesPackages,
                                hasBackendAccess = shizukuGranted || rootAvailable,
                                onToggleAppRules = { enabled ->
                                    appRulesEnabled = enabled
                                    FreezePrefs.setAppRulesEnabled(context, enabled)
                                    if (enabled && appRulesPackages.isNotEmpty()) FreezeMonitorService.start(context)
                                    else FreezeMonitorService.stopIfNotNeeded(context)
                                    showToast(if (enabled) "App rules ON" else "App rules paused")
                                },
                                onTogglePackage = { pkg ->
                                    val updated = if (pkg in appRulesPackages) appRulesPackages - pkg else appRulesPackages + pkg
                                    appRulesPackages = updated
                                    FreezePrefs.setAppRulesPackages(context, updated)
                                    if (appRulesEnabled) {
                                        if (updated.isNotEmpty()) FreezeMonitorService.start(context)
                                        else FreezeMonitorService.stopIfNotNeeded(context)
                                    }
                                },
                                onClearPackages = {
                                    appRulesPackages = emptySet()
                                    FreezePrefs.setAppRulesPackages(context, emptySet())
                                    FreezeMonitorService.stopIfNotNeeded(context)
                                    showToast("Cleared all apps")
                                },
                                onOpenPermissions = { subPage = SubPage.PERMISSIONS }
                            )

                            MainTab.AUTO -> AutoScreen(
                                dndSyncEnabled = dndSyncEnabled,
                                scheduleEnabled = scheduleEnabled,
                                startHour = startHour,
                                startMinute = startMinute,
                                endHour = endHour,
                                endMinute = endMinute,
                                scheduleDays = scheduleDays,
                                chargingFreezeEnabled = chargingFreezeEnabled,
                                autoHealEnabled = autoHealEnabled,
                                lowBatteryRestoreEnabled = lowBatteryRestoreEnabled,
                                screenOffRestoreEnabled = screenOffRestoreEnabled,
                                onToggleDndSync = { enabled ->
                                    dndSyncEnabled = enabled
                                    FreezePrefs.setDndSyncEnabled(context, enabled)
                                    if (enabled) FreezeMonitorService.start(context)
                                    else FreezeMonitorService.stopIfNotNeeded(context)
                                    showToast(if (enabled) "DND Sync ON" else "DND Sync OFF")
                                },
                                onToggleSchedule = { enabled ->
                                    scheduleEnabled = enabled
                                    FreezePrefs.setScheduleEnabled(context, enabled)
                                    ScheduleHelper.scheduleDailyWindow(context)
                                    showToast(if (enabled) "Schedule ON" else "Schedule OFF")
                                },
                                onUpdateScheduleTimes = { sh, sm, eh, em ->
                                    startHour = sh; startMinute = sm; endHour = eh; endMinute = em
                                    FreezePrefs.setScheduleTimes(context, sh, sm, eh, em)
                                    if (scheduleEnabled) ScheduleHelper.scheduleDailyWindow(context)
                                    showToast("Schedule updated")
                                },
                                onToggleScheduleDay = { day ->
                                    val next = if (day in scheduleDays) {
                                        (scheduleDays - day).ifEmpty { scheduleDays }
                                    } else scheduleDays + day
                                    scheduleDays = next
                                    FreezePrefs.setScheduleDays(context, next)
                                    if (scheduleEnabled) ScheduleHelper.scheduleDailyWindow(context)
                                },
                                onToggleChargingFreeze = { enabled ->
                                    chargingFreezeEnabled = enabled
                                    FreezePrefs.setChargingFreezeEnabled(context, enabled)
                                    if (enabled) FreezeMonitorService.start(context)
                                    else FreezeMonitorService.stopIfNotNeeded(context)
                                    showToast(if (enabled) "Charging Freeze ON" else "Charging Freeze OFF")
                                },
                                onToggleAutoHeal = { enabled ->
                                    autoHealEnabled = enabled
                                    FreezePrefs.setAutoHealEnabled(context, enabled)
                                    if (uiState.isActive) FreezeMonitorService.start(context)
                                    showToast(if (enabled) "Auto-Heal Watchdog ON" else "Auto-Heal Watchdog OFF")
                                },
                                onToggleLowBatteryRestore = { enabled ->
                                    lowBatteryRestoreEnabled = enabled
                                    FreezePrefs.setLowBatteryRestoreEnabled(context, enabled)
                                    if (enabled) FreezeMonitorService.start(context)
                                    else FreezeMonitorService.stopIfNotNeeded(context)
                                    showToast(if (enabled) "Low-Battery Restore ON" else "Low-Battery Restore OFF")
                                },
                                onToggleScreenOffRestore = { enabled ->
                                    screenOffRestoreEnabled = enabled
                                    FreezePrefs.setScreenOffRestoreEnabled(context, enabled)
                                    if (enabled) FreezeMonitorService.start(context)
                                    else {
                                        ScheduleHelper.cancelScreenOffRestore(context)
                                        FreezeMonitorService.stopIfNotNeeded(context)
                                    }
                                    showToast(if (enabled) "Screen-Off Restore ON" else "Screen-Off Restore OFF")
                                }
                            )

                            MainTab.SETTINGS -> {
                                val (grantedPerms, totalPerms) = remember(shizukuGranted, rootAvailable, uiState.backendLabel, currentTab, subPage, resumeSeq) {
                                    countGrantedPermissions(context, shizukuGranted || rootAvailable)
                                }
                                SettingsScreen(
                                    preferRoot = preferRoot,
                                    rebootReapply = rebootReapply,
                                    grantedPermissionsCount = grantedPerms,
                                    totalPermissionsCount = totalPerms,
                                    unlockedThemeCount = unlockedThemeCount,
                                    totalThemeCount = totalThemeCount,
                                    isCheckingUpdate = checkingUpdate,
                                    onTogglePreferRoot = {
                                        preferRoot = it
                                        FreezePrefs.setPreferRoot(context, it)
                                        onRefreshPrivileges()
                                    },
                                    onToggleRebootReapply = {
                                        rebootReapply = it
                                        FreezePrefs.setRebootReapplyEnabled(context, it)
                                    },
                                    onOpenThemes = { subPage = SubPage.THEMES },
                                    onOpenPermissions = { subPage = SubPage.PERMISSIONS },
                                    onOpenLogs = { subPage = SubPage.LOGS },
                                    onCheckUpdates = { checkUpdates(manual = true) },
                                    onForceRestore = {
                                        scope.launch {
                                            val res = CallFreezeController.restore(context, FreezeReason.MANUAL)
                                            FreezeMonitorService.stopIfNotNeeded(context)
                                            showToast(if (res.isSuccess) "Network & VoLTE restored" else (res.exceptionOrNull()?.message ?: "Restore failed"))
                                        }
                                    },
                                    onToast = { showToast(it) }
                                )
                            }
                        }
                    }
                }
            }

            // Floating Glass Pill Navigation Bar (4-tab: Freeze · Apps · Auto · Settings)
            FloatingGlassNavBar(
                tabs = MainTab.entries,
                currentTab = currentTab,
                onSelectTab = { tab ->
                    if (currentTab != tab) {
                        currentTab = tab
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
            )

            CallFreezeBottomToast(
                message = toastMessage,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 94.dp)
            )
        }

        // Overlay subpages so underlying tab state, scroll position & loaded apps stay intact.
        AnimatedVisibility(
            visible = subPage == SubPage.THEMES,
            enter = slideInHorizontally(tween(220)) { it / 4 } + fadeIn(tween(180)),
            exit = slideOutHorizontally(tween(180)) { it / 4 } + fadeOut(tween(150))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                ThemesScreen(
                    themeMode = themeMode,
                    lightThemeId = lightThemeId,
                    darkThemeId = darkThemeId,
                    unlockedIds = unlockedIds,
                    onUnlockId = onUnlockThemeId,
                    onSetThemeMode = onSetThemeMode,
                    onSelectTheme = onSelectTheme,
                    onBack = { if (subPage == SubPage.THEMES) subPage = SubPage.NONE },
                    backEnabled = subPage == SubPage.THEMES
                )
            }
        }

        AnimatedVisibility(
            visible = subPage == SubPage.PERMISSIONS,
            enter = slideInHorizontally(tween(220)) { it / 4 } + fadeIn(tween(180)),
            exit = slideOutHorizontally(tween(180)) { it / 4 } + fadeOut(tween(150))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                PermissionsScreen(
                    shizukuRunning = shizukuRunning,
                    shizukuGranted = shizukuGranted,
                    rootAvailable = rootAvailable,
                    shizukuResultSeq = shizukuResultSeq,
                    shizukuActivityLeftSeq = shizukuActivityLeftSeq,
                    onRefreshStatus = onRefreshPrivileges,
                    onRequestShizuku = onRequestShizuku,
                    onBack = { if (subPage == SubPage.PERMISSIONS) subPage = SubPage.NONE },
                    backEnabled = subPage == SubPage.PERMISSIONS
                )
            }
        }

        AnimatedVisibility(
            visible = subPage == SubPage.LOGS,
            enter = slideInHorizontally(tween(220)) { it / 4 } + fadeIn(tween(180)),
            exit = slideOutHorizontally(tween(180)) { it / 4 } + fadeOut(tween(150))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                LogsScreen(
                    onBack = { if (subPage == SubPage.LOGS) subPage = SubPage.NONE },
                    backEnabled = subPage == SubPage.LOGS
                )
            }
        }
    }

    val dialogColors = UpdateDialogColors(
        isDark = c.isDark,
        background = c.bg,
        surface = c.surface,
        surfaceVariant = c.surface2,
        border = c.line,
        text = c.text,
        muted = c.muted,
        accent = c.accent,
        onAccent = c.onAccent,
        success = c.mint,
        error = c.coral
    )

    fun startUpdateDownload(info: UpdateCardInfo) {
        if (!info.downloadUrl.endsWith(".apk", ignoreCase = true)) {
            openExternalUrl(context, info.htmlUrl.ifBlank { UpdateChecker.RELEASES_FALLBACK_URL })
            updateDialogState = UpdateDialogState.Hidden
            return
        }
        downloadJob?.cancel()
        updateDialogState = UpdateDialogState.Downloading(info, 0L, -1L)
        downloadJob = scope.launch {
            val res = UpdateChecker.downloadUpdateWithProgress(context, info.downloadUrl) { got, total ->
                updateDialogState = UpdateDialogState.Downloading(info, got, total)
            }
            res.fold(
                onSuccess = { file -> updateDialogState = UpdateDialogState.Ready(info, file) },
                onFailure = { e -> updateDialogState = UpdateDialogState.Failed(info, e.message ?: "Download failed") }
            )
        }
    }

    when (val updState = updateDialogState) {
        is UpdateDialogState.Available -> UpdateAvailableDialog(
            currentVersion = BuildConfig.VERSION_NAME,
            update = updState.update,
            onDismiss = { updateDialogState = UpdateDialogState.Hidden },
            onDownload = { startUpdateDownload(updState.update) },
            appName = "CallFreeze",
            colors = dialogColors
        )
        is UpdateDialogState.Downloading,
        is UpdateDialogState.Ready,
        is UpdateDialogState.Failed -> UpdateDownloadDialog(
            currentVersion = BuildConfig.VERSION_NAME,
            state = updState,
            onCancel = {
                downloadJob?.cancel()
                updateDialogState = UpdateDialogState.Hidden
            },
            onInstall = { apk ->
                UpdateChecker.installDownloadedApk(context, apk).onFailure {
                    showToast(it.message ?: "Could not open installer")
                }
                updateDialogState = UpdateDialogState.Hidden
            },
            onRetry = {
                val info = when (updState) {
                    is UpdateDialogState.Downloading -> updState.update
                    is UpdateDialogState.Ready -> updState.update
                    is UpdateDialogState.Failed -> updState.update
                    else -> return@UpdateDownloadDialog
                }
                startUpdateDownload(info)
            },
            onOpenBrowser = { url ->
                openExternalUrl(context, url.ifBlank { UpdateChecker.RELEASES_FALLBACK_URL })
                updateDialogState = UpdateDialogState.Hidden
            },
            onDismiss = { updateDialogState = UpdateDialogState.Hidden },
            appName = "CallFreeze",
            colors = dialogColors
        )
        UpdateDialogState.Hidden -> Unit
    }
}

@Composable
private fun FloatingGlassNavBar(
    tabs: List<MainTab>,
    currentTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = AppThemePalette
    val density = LocalDensity.current
    val selectedIndex = tabs.indexOf(currentTab).coerceAtLeast(0)

    // Frame-clock driven capsule slide so transitions stay silky even at animator_duration_scale = 0.
    var indicatorPos by remember { mutableFloatStateOf(selectedIndex.toFloat()) }
    LaunchedEffect(selectedIndex) {
        val target = selectedIndex.toFloat()
        if (abs(indicatorPos - target) < 0.002f) {
            indicatorPos = target
            return@LaunchedEffect
        }
        var lastNs = 0L
        while (abs(indicatorPos - target) >= 0.002f) {
            withFrameNanos { nowNs ->
                if (lastNs != 0L) {
                    val dt = ((nowNs - lastNs).coerceIn(0L, 64_000_000L)) / 1_000_000_000f
                    val alpha = 1f - exp(-18f * dt)
                    indicatorPos += (target - indicatorPos) * alpha
                }
                lastNs = nowNs
            }
        }
        indicatorPos = target
    }

    val shape = RoundedCornerShape(33.dp)
    val capsuleShape = RoundedCornerShape(28.dp)
    val glassBg = Brush.verticalGradient(
        if (c.isDark) {
            listOf(c.surface, c.bar)
        } else {
            listOf(Color.White, c.surface)
        }
    )
    val borderColor = if (c.isDark) Color.White.copy(alpha = 0.16f) else c.line

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(66.dp)
            .shadow(
                elevation = if (c.isDark) 20.dp else 16.dp,
                shape = shape,
                ambientColor = if (c.isDark) Color(0xAA000000) else Color(0x33000000),
                spotColor = if (c.isDark) Color(0xCC000000) else Color(0x443A2050)
            )
            .clip(shape)
            .background(glassBg)
            .border(1.dp, borderColor, shape)
            .padding(5.dp)
    ) {
        val slotWidth = maxWidth / tabs.size
        val slotWidthPx = with(density) { slotWidth.toPx() }

        // Sliding active pill capsule
        Box(
            modifier = Modifier
                .width(slotWidth)
                .fillMaxHeight()
                .graphicsLayer {
                    translationX = indicatorPos * slotWidthPx
                }
                .clip(capsuleShape)
                .background(c.pillActive)
        )

        Row(modifier = Modifier.fillMaxSize()) {
            tabs.forEachIndexed { idx, tab ->
                val selected = idx == selectedIndex
                val interaction = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(capsuleShape)
                        .clickable(
                            interactionSource = interaction,
                            indication = null
                        ) { onSelectTab(tab) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .graphicsLayer {
                                val activeFactor = (1f - abs(indicatorPos - idx)).coerceIn(0f, 1f)
                                val s = 1f + 0.04f * activeFactor
                                scaleX = s
                                scaleY = s
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        val iconTint = if (selected) c.accent else c.muted
                        if (tab.icon != null) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = iconTint,
                                modifier = Modifier.size(22.dp)
                            )
                        } else {
                            // Brand PNG fills ~90% of its canvas vs ~72% for Material Icons.
                            Icon(
                                painter = painterResource(R.drawable.ic_callfreeze_logo_mono),
                                contentDescription = tab.label,
                                tint = iconTint,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        color = if (selected) c.accent else c.muted,
                        fontSize = 10.5.sp,
                        lineHeight = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
