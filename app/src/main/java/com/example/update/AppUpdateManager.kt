package com.example.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.security.SecureTokenStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.coroutines.coroutineContext

data class GitHubReleaseInfo(
    val versionName: String,
    val versionCode: Int?,
    val releaseTitle: String,
    val releaseNotes: String,
    val releasePageUrl: String,
    val apkDownloadUrl: String,
    val assetApiUrl: String = "",
    val assetSizeBytes: Long = 0L,
    val publishedAtLabel: String,
    val assetUpdatedAtMillis: Long,
    val releaseIdentifier: String
)

sealed interface UpdateCheckState {
    data object Idle : UpdateCheckState
    data object Checking : UpdateCheckState
    data class UpToDate(val currentVersionName: String, val checkedAtMillis: Long) : UpdateCheckState
    data class UpdateAvailable(val release: GitHubReleaseInfo) : UpdateCheckState
    data class PrivateRepoRequired(val message: String) : UpdateCheckState
    data class Error(val message: String) : UpdateCheckState
}

sealed interface UpdateInstallState {
    data object Idle : UpdateInstallState
    data class Downloading(
        val release: GitHubReleaseInfo,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : UpdateInstallState {
        val progress: Float?
            get() = if (totalBytes > 0L) {
                (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            } else null
    }
    data class ReadyToInstall(
        val release: GitHubReleaseInfo,
        val apkFilePath: String
    ) : UpdateInstallState
    data class NeedsInstallPermission(
        val release: GitHubReleaseInfo,
        val apkFilePath: String
    ) : UpdateInstallState
    data class Error(
        val release: GitHubReleaseInfo,
        val message: String
    ) : UpdateInstallState
}

/**
 * Checks GitHub Releases for newer FinPulse versions (supports both Public repos and
 * Private repos via an optional read-only GitHub token), downloads & verifies the APK
 * inside private app cache, and launches Android's native Package Installer in-app.
 */
object AppUpdateManager {
    private const val PREFS_NAME = "finpulse_update_prefs"
    private const val KEY_AUTO_CHECK = "auto_check_updates"
    private const val KEY_DISMISSED_RELEASE_ID = "dismissed_release_id"
    private const val UPDATES_CACHE_DIR = "app_updates"
    private const val UPDATE_APK_FILENAME = "finpulse-update.apk"
    private const val MAX_APK_BYTES = 200L * 1024L * 1024L
    private const val MAX_REDIRECT_HOPS = 5

    private const val FALLBACK_RELEASE_URL =
        "https://github.com/${BuildConfig.GITHUB_REPO}/releases/latest"
    private const val FALLBACK_APK_URL =
        "https://github.com/${BuildConfig.GITHUB_REPO}/releases/latest/download/FinPulse-debug.apk"
    private const val LATEST_RELEASE_API =
        "https://api.github.com/repos/${BuildConfig.GITHUB_REPO}/releases/latest"

    fun isAutoCheckEnabled(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_AUTO_CHECK, true)
    }

    fun setAutoCheckEnabled(context: Context, enabled: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_AUTO_CHECK, enabled).apply()
    }

    fun getGitHubToken(context: Context): String =
        SecureTokenStorage.getGitHubToken(context)

    fun saveGitHubToken(context: Context, token: String) {
        SecureTokenStorage.saveGitHubToken(context, token)
    }

    fun clearGitHubToken(context: Context) {
        SecureTokenStorage.clearAll(context)
    }

    fun isReleaseDismissed(context: Context, releaseIdentifier: String): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_DISMISSED_RELEASE_ID, null) == releaseIdentifier
    }

    fun dismissRelease(context: Context, releaseIdentifier: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_DISMISSED_RELEASE_ID, releaseIdentifier).apply()
    }

    fun clearCachedUpdates(context: Context) {
        runCatching {
            val dir = File(context.applicationContext.cacheDir, UPDATES_CACHE_DIR)
            if (dir.exists()) {
                dir.listFiles()?.forEach { it.delete() }
            }
        }
    }

    fun canInstallPackages(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }

    fun buildInstallPermissionIntent(context: Context): Intent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            )
        } else {
            null
        }

    fun launchApkInstaller(context: Context, apkFile: File): Result<Unit> {
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            return Result.failure(IllegalStateException("Downloaded APK file is missing. Please download again."))
        }
        return runCatching {
            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
        }
    }

    suspend fun downloadUpdateApk(
        context: Context,
        release: GitHubReleaseInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val updatesDir = File(appContext.cacheDir, UPDATES_CACHE_DIR).apply { mkdirs() }
        val partFile = File(updatesDir, "$UPDATE_APK_FILENAME.part")
        val finalFile = File(updatesDir, UPDATE_APK_FILENAME)

        val token = getGitHubToken(appContext).trim()
        val useApiAssetEndpoint = token.isNotBlank() && release.assetApiUrl.isNotBlank()
        val initialUrl = if (useApiAssetEndpoint) {
            release.assetApiUrl
        } else {
            release.apkDownloadUrl.ifBlank { FALLBACK_APK_URL }
        }

        if (!isTrustedGitHubUrl(initialUrl)) {
            return@withContext Result.failure(IllegalArgumentException("Untrusted update download URL."))
        }

        var connection: HttpURLConnection? = null
        try {
            partFile.delete()
            connection = openFollowingTrustedRedirects(
                startUrl = initialUrl,
                token = token,
                acceptOctetStream = useApiAssetEndpoint
            )

            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException("Download failed (HTTP $responseCode). Try again or open in browser.")
                )
            }

            val contentLength = connection.contentLengthLong.takeIf { it > 0L } ?: release.assetSizeBytes
            if (contentLength > MAX_APK_BYTES) {
                return@withContext Result.failure(
                    IllegalStateException("Update file exceeds maximum allowed size.")
                )
            }

            var downloaded = 0L
            var lastReportedBytes = 0L
            var lastReportedTime = 0L

            BufferedInputStream(connection.inputStream).use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        downloaded += read
                        if (downloaded > MAX_APK_BYTES) {
                            throw IllegalStateException("Update file exceeds maximum allowed size.")
                        }
                        output.write(buffer, 0, read)
                        val now = System.currentTimeMillis()
                        if (downloaded - lastReportedBytes >= 65_536L || now - lastReportedTime >= 90L) {
                            lastReportedBytes = downloaded
                            lastReportedTime = now
                            onProgress(downloaded, contentLength)
                        }
                    }
                    output.flush()
                }
            }
            onProgress(downloaded, if (contentLength > 0L) contentLength else downloaded)

            val verificationError = verifyDownloadedApk(appContext, partFile)
            if (verificationError != null) {
                partFile.delete()
                return@withContext Result.failure(IllegalStateException(verificationError))
            }

            if (finalFile.exists()) finalFile.delete()
            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }

            Result.success(finalFile)
        } catch (ce: CancellationException) {
            partFile.delete()
            throw ce
        } catch (e: Exception) {
            partFile.delete()
            Result.failure(e)
        } finally {
            connection?.disconnect()
        }
    }

    private fun openFollowingTrustedRedirects(
        startUrl: String,
        token: String,
        acceptOctetStream: Boolean
    ): HttpURLConnection {
        var currentUrl = startUrl
        var hops = 0
        while (hops <= MAX_REDIRECT_HOPS) {
            if (!isTrustedGitHubUrl(currentUrl)) {
                throw SecurityException("Blocked redirect to untrusted host.")
            }
            val parsedUri = Uri.parse(currentUrl)
            val host = parsedUri.host?.lowercase(Locale.US).orEmpty()
            val isGitHubApiOrWeb = host == "api.github.com" || host == "github.com"

            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                useCaches = false
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "FinPulse-Android/${BuildConfig.VERSION_NAME}")
                if (acceptOctetStream && host == "api.github.com") {
                    setRequestProperty("Accept", "application/octet-stream")
                }
                if (token.isNotBlank() && isGitHubApiOrWeb) {
                    setRequestProperty("Authorization", "Bearer $token")
                }
            }

            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_MOVED_PERM ||
                code == HttpURLConnection.HTTP_MOVED_TEMP ||
                code == HttpURLConnection.HTTP_SEE_OTHER ||
                code == 307 ||
                code == 308
            ) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("Invalid redirect from GitHub.")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
                hops++
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects while downloading update.")
    }

    @Suppress("DEPRECATION")
    private fun verifyDownloadedApk(context: Context, apkFile: File): String? {
        if (!apkFile.exists() || apkFile.length() < 1024L) {
            return "Downloaded update appears incomplete."
        }
        // Check ZIP/APK magic header: PK\x03\x04
        val header = ByteArray(4)
        val readCount = runCatching {
            FileInputStream(apkFile).use { it.read(header) }
        }.getOrDefault(0)
        if (readCount < 4 ||
            header[0] != 0x50.toByte() ||
            header[1] != 0x4B.toByte() ||
            header[2] != 0x03.toByte() ||
            header[3] != 0x04.toByte()
        ) {
            return "Downloaded file is not a valid Android APK."
        }

        // Verify the APK's packageName matches FinPulse
        val pm = context.packageManager
        val archiveInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                pm.getPackageArchiveInfo(apkFile.absolutePath, 0)
            }
        }.getOrNull() ?: return "Could not inspect downloaded APK package."

        if (archiveInfo.packageName != context.packageName) {
            return "Update package ID mismatch (${archiveInfo.packageName}). Blocked for safety."
        }
        return null
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        val mb = bytes.toDouble() / (1024.0 * 1024.0)
        return if (mb >= 1.0) {
            String.format(Locale.US, "%.1f MB", mb)
        } else {
            val kb = bytes.toDouble() / 1024.0
            String.format(Locale.US, "%.0f KB", kb)
        }
    }

    suspend fun checkForUpdate(context: Context): UpdateCheckState = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val token = getGitHubToken(context)
            val url = URL(LATEST_RELEASE_API)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                useCaches = false
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("User-Agent", "FinPulse-Android/${BuildConfig.VERSION_NAME}")
                if (token.isNotBlank()) {
                    setRequestProperty("Authorization", "Bearer $token")
                }
            }

            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                return@withContext if (token.isBlank()) {
                    UpdateCheckState.PrivateRepoRequired(
                        "${BuildConfig.GITHUB_REPO} is private on GitHub (API returned 404). Make the repository public, or add a read-only GitHub token below to enable automatic update checks."
                    )
                } else {
                    UpdateCheckState.Error(
                        "Release not found (404). Make sure your GitHub token has Contents: Read access to ${BuildConfig.GITHUB_REPO}."
                    )
                }
            }
            if (code == HttpURLConnection.HTTP_UNAUTHORIZED || code == HttpURLConnection.HTTP_FORBIDDEN) {
                return@withContext UpdateCheckState.Error(
                    "GitHub access denied ($code). Check your token permissions or try again later."
                )
            }
            if (code !in 200..299) {
                return@withContext UpdateCheckState.Error("GitHub returned status $code. Try again later.")
            }

            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)

            val releaseName = json.optString("name").ifBlank { json.optString("tag_name", "Latest") }
            val releaseBody = json.optString("body", "")
            val htmlUrl = json.optString("html_url").ifBlank { FALLBACK_RELEASE_URL }
            val publishedAtIso = json.optString("published_at", "")
            val releaseId = json.optLong("id", 0L).toString()

            var apkUrl = FALLBACK_APK_URL
            var assetApiUrl = ""
            var assetSizeBytes = 0L
            var assetUpdatedIso = publishedAtIso
            var assetId = releaseId

            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val assetName = asset.optString("name", "")
                    if (assetName.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url").ifBlank { FALLBACK_APK_URL }
                        assetApiUrl = asset.optString("url", "")
                        assetSizeBytes = asset.optLong("size", 0L)
                        assetUpdatedIso = asset.optString("updated_at").ifBlank { publishedAtIso }
                        assetId = "${asset.optLong("id", 0L)}_$assetUpdatedIso"
                        break
                    }
                }
            }

            val combinedMetadata = "$releaseName\n$releaseBody"
            val remoteVersionCode = extractVersionCode(combinedMetadata)
            val remoteVersionName = extractVersionName(combinedMetadata) ?: releaseName
            val assetUpdatedMillis = parseIso8601ToMillis(assetUpdatedIso)
            val publishedLabel = formatShortTimestamp(assetUpdatedMillis)
            val installedLastUpdateMillis = getInstalledLastUpdateTime(context)

            val isNewer = when {
                remoteVersionCode != null -> remoteVersionCode > BuildConfig.VERSION_CODE
                assetUpdatedMillis > 0L && installedLastUpdateMillis > 0L ->
                    assetUpdatedMillis > (installedLastUpdateMillis + 120_000L)
                else -> false
            }

            if (isNewer) {
                UpdateCheckState.UpdateAvailable(
                    GitHubReleaseInfo(
                        versionName = remoteVersionName,
                        versionCode = remoteVersionCode,
                        releaseTitle = releaseName,
                        releaseNotes = releaseBody.trim(),
                        releasePageUrl = htmlUrl,
                        apkDownloadUrl = apkUrl,
                        assetApiUrl = assetApiUrl,
                        assetSizeBytes = assetSizeBytes,
                        publishedAtLabel = publishedLabel,
                        assetUpdatedAtMillis = assetUpdatedMillis,
                        releaseIdentifier = remoteVersionCode?.let { "build_$it" } ?: assetId
                    )
                )
            } else {
                clearCachedUpdates(context)
                UpdateCheckState.UpToDate(
                    currentVersionName = BuildConfig.VERSION_NAME,
                    checkedAtMillis = System.currentTimeMillis()
                )
            }
        } catch (e: Exception) {
            UpdateCheckState.Error(e.localizedMessage ?: "Unable to reach GitHub. Check your connection.")
        } finally {
            connection?.disconnect()
        }
    }

    fun openDownloadInBrowser(context: Context, release: GitHubReleaseInfo): Boolean {
        val targetUrl = release.apkDownloadUrl.ifBlank { release.releasePageUrl }
        return openUrl(context, targetUrl) || openUrl(context, release.releasePageUrl)
    }

    fun openReleasesPage(context: Context): Boolean = openUrl(context, FALLBACK_RELEASE_URL)

    private fun isTrustedGitHubUrl(rawUrl: String): Boolean {
        val uri = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase(Locale.US) ?: return false
        return host == "github.com" ||
            host == "api.github.com" ||
            host.endsWith(".githubusercontent.com")
    }

    private fun openUrl(context: Context, url: String): Boolean {
        if (!isTrustedGitHubUrl(url)) return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun extractVersionCode(text: String): Int? {
        val patterns = listOf(
            Regex("""version_code\s*[:=]\s*(\d+)""", RegexOption.IGNORE_CASE),
            Regex("""Build\s+#?(\d+)""", RegexOption.IGNORE_CASE)
        )
        for (regex in patterns) {
            val match = regex.find(text)
            val parsed = match?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (parsed != null) return parsed
        }
        return null
    }

    private fun extractVersionName(text: String): String? {
        val patterns = listOf(
            Regex("""version_name\s*[:=]\s*v?(\d+\.\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE),
            Regex("""\bv(\d+\.\d+(?:\.\d+)?)\b""", RegexOption.IGNORE_CASE)
        )
        for (regex in patterns) {
            val match = regex.find(text)
            val parsed = match?.groupValues?.getOrNull(1)
            if (!parsed.isNullOrBlank()) return "v$parsed"
        }
        return null
    }

    private fun parseIso8601ToMillis(iso: String): Long {
        if (iso.isBlank()) return 0L
        return runCatching {
            val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            fmt.parse(iso)?.time ?: 0L
        }.getOrDefault(0L)
    }

    private fun formatShortTimestamp(millis: Long): String {
        if (millis <= 0L) return "Latest release"
        val fmt = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault())
        return fmt.format(millis)
    }

    @Suppress("DEPRECATION")
    private fun getInstalledLastUpdateTime(context: Context): Long = runCatching {
        val pm = context.packageManager
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            pm.getPackageInfo(context.packageName, 0)
        }
        info.lastUpdateTime
    }.getOrDefault(0L)
}
