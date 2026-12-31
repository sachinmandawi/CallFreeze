package com.callfreeze.app.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.callfreeze.app.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference
import java.util.zip.ZipFile

/** Reused directly from CleanBar v1.15.0, targeting sachinmandawi/CallFreeze. */
object UpdateChecker {
    val CURRENT_VERSION: String get() = BuildConfig.VERSION_NAME
    const val REPO_URL = "https://github.com/sachinmandawi/CallFreeze"
    private const val GITHUB_API_URL = "https://api.github.com/repos/sachinmandawi/CallFreeze/releases/latest"
    const val RELEASES_FALLBACK_URL = "https://github.com/sachinmandawi/CallFreeze/releases/latest"
    private val downloadMutex = Mutex()
    private val disconnectExecutor = Executors.newCachedThreadPool { r ->
        Thread(r, "callfreeze-http-abort").apply { isDaemon = true }
    }

    data class UpdateResult(
        val hasUpdate: Boolean,
        val latestVersion: String,
        val downloadUrl: String,
        val releaseNotes: String = "",
        val htmlUrl: String = RELEASES_FALLBACK_URL
    )

    private fun disconnectAsync(conn: HttpURLConnection?) {
        if (conn == null) return
        disconnectExecutor.execute { try { conn.disconnect() } catch (_: Throwable) {} }
    }

    private fun isTrustedGitHubHttps(raw: String?): Boolean {
        val trimmed = raw?.trim().orEmpty()
        if (!trimmed.startsWith("https://", ignoreCase = true)) return false
        return try {
            val host = URL(trimmed).host.lowercase()
            host == "github.com" || host.endsWith(".github.com") ||
                host == "githubusercontent.com" || host.endsWith(".githubusercontent.com")
        } catch (_: Throwable) {
            false
        }
    }

    private fun safeHttpsOrFallback(raw: String?, fallback: String): String {
        val trimmed = raw?.trim().orEmpty()
        return if (isTrustedGitHubHttps(trimmed)) trimmed else fallback
    }

    suspend fun checkForUpdates(currentVersion: String = CURRENT_VERSION): Result<UpdateResult> = withContext(Dispatchers.IO) {
        val connRef = AtomicReference<HttpURLConnection?>(null)
        val cancelHandle = coroutineContext[Job]?.invokeOnCompletion { if (it != null) disconnectAsync(connRef.get()) }
        try {
            val connection = (URL(GITHUB_API_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Accept", "application/vnd.github.v3+json")
                setRequestProperty("User-Agent", "CallFreeze-Android-App")
                connectTimeout = 8000
                readTimeout = 8000
            }
            connRef.set(connection)
            val code = connection.responseCode
            if (code == 200) {
                val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                val rawTag = json.optString("tag_name", "").trim()
                val latestVer = rawTag.removePrefix("v").removePrefix("V")
                val releaseUrl = safeHttpsOrFallback(json.optString("html_url", ""), RELEASES_FALLBACK_URL)
                val notes = json.optString("body", "")
                var downloadUrl = releaseUrl
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.getJSONObject(i)
                        if (asset.optString("name", "").endsWith(".apk", ignoreCase = true)) {
                            downloadUrl = safeHttpsOrFallback(asset.optString("browser_download_url", ""), releaseUrl)
                            break
                        }
                    }
                }
                Result.success(
                    UpdateResult(
                        hasUpdate = isNewerVersion(latestVer, currentVersion),
                        latestVersion = if (rawTag.isNotEmpty()) rawTag else "v$latestVer",
                        downloadUrl = downloadUrl,
                        releaseNotes = notes,
                        htmlUrl = releaseUrl
                    )
                )
            } else {
                Result.failure(Exception("Server returned HTTP $code"))
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            cancelHandle?.dispose()
            try { connRef.get()?.disconnect() } catch (_: Throwable) {}
        }
    }

    internal fun isValidDownloadedApk(
        file: File,
        downloadedBytes: Long,
        expectedTotalBytes: Long,
        contentEncoding: String?
    ): Boolean {
        if (downloadedBytes <= 0L || !file.exists() || !file.isFile) return false
        if (file.length() != downloadedBytes) return false
        val isIdentity = contentEncoding.isNullOrBlank() || contentEncoding.equals("identity", ignoreCase = true)
        if (expectedTotalBytes > 0L && isIdentity && downloadedBytes != expectedTotalBytes) return false
        return try {
            ZipFile(file).use { zip -> zip.getEntry("AndroidManifest.xml") != null }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun downloadUpdateWithProgress(
        context: Context,
        downloadUrl: String,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        downloadMutex.withLock {
            val connRef = AtomicReference<HttpURLConnection?>(null)
            val cancelHandle = coroutineContext[Job]?.invokeOnCompletion { if (it != null) disconnectAsync(connRef.get()) }
            var tempFile: File? = null
            try {
                val dir = File(context.cacheDir, "updates").apply { mkdirs() }
                dir.listFiles { f -> f.name.startsWith("callfreeze-update-") && f.name.endsWith(".part") }
                    ?.forEach { it.delete() }
                val outFile = File(dir, "callfreeze-update.apk")
                val partFile = File.createTempFile("callfreeze-update-", ".part", dir)
                tempFile = partFile

                var currentUrl = downloadUrl.trim()
                if (!isTrustedGitHubHttps(currentUrl)) {
                    partFile.delete()
                    return@withLock Result.failure(IllegalArgumentException("Only trusted HTTPS GitHub downloads are allowed"))
                }
                var redirects = 0
                while (redirects < 5) {
                    if (!isActive) throw CancellationException("Download cancelled")
                    val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        setRequestProperty("Accept", "application/vnd.android.package-archive")
                        setRequestProperty("User-Agent", "CallFreeze-Android-App")
                        connectTimeout = 15000
                        readTimeout = 30000
                        instanceFollowRedirects = false
                    }
                    connRef.set(conn)
                    val code = conn.responseCode
                    if (code in listOf(301, 302, 303, 307, 308)) {
                        val next = conn.getHeaderField("Location")
                        conn.disconnect()
                        connRef.set(null)
                        if (next.isNullOrBlank()) {
                            partFile.delete()
                            return@withLock Result.failure(Exception("Invalid redirect URL"))
                        }
                        val resolved = URL(URL(currentUrl), next).toString()
                        if (!resolved.startsWith("https://", ignoreCase = true)) {
                            partFile.delete()
                            return@withLock Result.failure(SecurityException("Refusing non-HTTPS redirect"))
                        }
                        currentUrl = resolved
                        redirects++
                    } else break
                }

                val finalConn = connRef.get() ?: run {
                    partFile.delete()
                    return@withLock Result.failure(Exception("Too many redirects"))
                }
                if (finalConn.responseCode !in 200..299) {
                    partFile.delete()
                    return@withLock Result.failure(Exception("Server returned HTTP ${finalConn.responseCode}"))
                }

                val total = finalConn.contentLengthLong
                val encoding = finalConn.contentEncoding
                var downloaded = 0L
                var lastReport = 0L
                finalConn.inputStream.use { input ->
                    partFile.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            if (!isActive) throw CancellationException("Download cancelled")
                            val read = input.read(buf)
                            if (read == -1) break
                            if (read == 0) continue
                            out.write(buf, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastReport >= 80L) {
                                lastReport = now
                                val soFar = downloaded
                                withContext(Dispatchers.Main) { onProgress(soFar, total) }
                            }
                        }
                    }
                }
                if (!isValidDownloadedApk(partFile, downloaded, total, encoding)) {
                    partFile.delete()
                    return@withLock Result.failure(Exception("Downloaded APK is incomplete or corrupted"))
                }
                val archivePkg = try {
                    @Suppress("DEPRECATION")
                    context.packageManager.getPackageArchiveInfo(partFile.absolutePath, 0)?.packageName
                } catch (_: Throwable) { null }
                if (archivePkg != null && archivePkg != context.packageName) {
                    partFile.delete()
                    return@withLock Result.failure(SecurityException("Downloaded APK package mismatch"))
                }
                if (!partFile.renameTo(outFile)) {
                    partFile.copyTo(outFile, overwrite = true)
                    partFile.delete()
                }
                withContext(Dispatchers.Main) { onProgress(downloaded, if (total > 0L) total else downloaded) }
                Result.success(outFile)
            } catch (ce: CancellationException) {
                tempFile?.delete()
                throw ce
            } catch (e: Exception) {
                tempFile?.delete()
                Result.failure(e)
            } finally {
                cancelHandle?.dispose()
                try { connRef.get()?.disconnect() } catch (_: Throwable) {}
            }
        }
    }

    fun installDownloadedApk(context: Context, apkFile: File): Result<Unit> {
        if (!apkFile.exists() || !apkFile.isFile) {
            return Result.failure(IllegalStateException("Update file no longer exists."))
        }
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result.success(Unit)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    internal fun isNewerVersion(latest: String, current: String): Boolean {
        if (latest.isEmpty()) return false
        fun parseParts(v: String): List<Int> =
            v.removePrefix("v").removePrefix("V")
                .substringBefore("-").substringBefore("+")
                .split(".").mapNotNull { it.toIntOrNull() }
        val l = parseParts(latest)
        val c = parseParts(current)
        val n = maxOf(l.size, c.size)
        for (i in 0 until n) {
            val lv = l.getOrElse(i) { 0 }
            val cv = c.getOrElse(i) { 0 }
            if (lv > cv) return true
            if (lv < cv) return false
        }
        return false
    }
}
