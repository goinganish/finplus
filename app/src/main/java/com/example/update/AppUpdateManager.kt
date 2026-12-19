package com.example.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.example.BuildConfig
import com.example.security.SecureTokenStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class GitHubReleaseInfo(
    val versionName: String,
    val versionCode: Int?,
    val releaseTitle: String,
    val releaseNotes: String,
    val releasePageUrl: String,
    val apkDownloadUrl: String,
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

/**
 * Checks GitHub Releases for newer FinPulse versions (supports both Public repos and
 * Private repos via an optional read-only GitHub token) and opens downloads via Intent.ACTION_VIEW.
 */
object AppUpdateManager {
    private const val PREFS_NAME = "finpulse_update_prefs"
    private const val KEY_AUTO_CHECK = "auto_check_updates"
    private const val KEY_DISMISSED_RELEASE_ID = "dismissed_release_id"
    private const val KEY_GITHUB_TOKEN = "github_read_token"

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
            var assetUpdatedIso = publishedAtIso
            var assetId = releaseId

            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val assetName = asset.optString("name", "")
                    if (assetName.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url").ifBlank { FALLBACK_APK_URL }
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
                        publishedAtLabel = publishedLabel,
                        assetUpdatedAtMillis = assetUpdatedMillis,
                        releaseIdentifier = remoteVersionCode?.let { "build_$it" } ?: assetId
                    )
                )
            } else {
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
                android.content.pm.PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            pm.getPackageInfo(context.packageName, 0)
        }
        info.lastUpdateTime
    }.getOrDefault(0L)
}
