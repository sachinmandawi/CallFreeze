package com.callfreeze.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.callfreeze.app.core.FreezePrefs
import com.callfreeze.app.util.UpdateChecker
import com.callfreeze.app.util.UpdateNotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean

class UpdateNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != UpdateNotificationHelper.ACTION_CHECK_UPDATE) return
        val appCtx = context.applicationContext
        val pending = goAsync()
        val finished = AtomicBoolean(false)
        fun finishOnce() {
            if (finished.compareAndSet(false, true)) {
                try { pending.finish() } catch (_: Throwable) {}
            }
        }
        CoroutineScope(Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(8500L) {
                    val res = UpdateChecker.checkForUpdates().getOrNull() ?: return@withTimeoutOrNull
                    FreezePrefs.setLastUpdateCheckMillis(appCtx, System.currentTimeMillis())
                    if (res.hasUpdate && FreezePrefs.getLastNotifiedVersion(appCtx) != res.latestVersion) {
                        FreezePrefs.setLastNotifiedVersion(appCtx, res.latestVersion)
                        UpdateNotificationHelper.showUpdateAvailable(appCtx, res.latestVersion)
                    }
                }
            } finally {
                finishOnce()
            }
        }
    }
}
