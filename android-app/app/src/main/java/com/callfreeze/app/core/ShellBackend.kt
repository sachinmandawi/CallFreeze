package com.callfreeze.app.core

import android.content.Context
import com.callfreeze.app.shizuku.ShizukuManager
import com.callfreeze.app.util.AppLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

enum class BackendKind(val label: String) {
    ROOT("Root"),
    SHIZUKU("Shizuku"),
    NONE("No Access")
}

object ShellBackend {

    @Volatile
    private var cachedRootAvailable: Boolean? = null

    @Volatile
    private var rootCheckedAtMs: Long = 0L

    private const val ROOT_CACHE_MS = 60_000L

    suspend fun detectRoot(forceRefresh: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val cached = cachedRootAvailable
        if (!forceRefresh && cached != null && (now - rootCheckedAtMs) < ROOT_CACHE_MS) {
            return@withContext cached
        }
        val ok = try {
            val proc = ProcessBuilder("su", "-c", "id").start()
            val res = ShizukuManager.awaitProcessResult(proc, timeoutSeconds = 3L, cancelled = AtomicBoolean(false))
            res.getOrNull()?.contains("uid=0") == true
        } catch (_: Throwable) {
            false
        }
        cachedRootAvailable = ok
        rootCheckedAtMs = now
        ok
    }

    suspend fun resolveBackend(context: Context): BackendKind {
        val preferRoot = FreezePrefs.isPreferRoot(context)
        val shizukuOk = ShizukuManager.hasPermission()
        if (!preferRoot && shizukuOk) return BackendKind.SHIZUKU
        if (detectRoot()) return BackendKind.ROOT
        if (shizukuOk) return BackendKind.SHIZUKU
        return BackendKind.NONE
    }

    suspend fun execute(
        context: Context,
        command: String,
        timeoutSeconds: Long = 10L,
        logCommand: Boolean = true
    ): Result<String> = withContext(Dispatchers.IO) {
        val backend = resolveBackend(context)
        if (backend == BackendKind.NONE) {
            val err = IllegalStateException("Neither Shizuku nor Root access is available")
            if (logCommand) AppLogger.w("Shell", "SKIP [$command] -> no backend")
            return@withContext Result.failure(err)
        }
        val res = when (backend) {
            BackendKind.SHIZUKU -> ShizukuManager.executeCommand(command, timeoutSeconds)
            BackendKind.ROOT -> executeRoot(command, timeoutSeconds)
            BackendKind.NONE -> Result.failure(IllegalStateException("No backend"))
        }
        if (logCommand) {
            res.fold(
                onSuccess = { out ->
                    val short = out.replace("\n", " | ").take(160)
                    AppLogger.i(backend.label, "$ $command${if (short.isNotBlank()) " => $short" else " (ok)"}")
                },
                onFailure = { e ->
                    if (e is CancellationException) throw e
                    AppLogger.w(backend.label, "$ $command => FAIL: ${e.message}")
                }
            )
        }
        res
    }

    private suspend fun executeRoot(command: String, timeoutSeconds: Long): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val proc = ProcessBuilder("su", "-c", command).start()
                ShizukuManager.awaitProcessResult(proc, timeoutSeconds)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Result.failure(t)
            }
        }
}
