package com.example.core.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URI
import java.util.Locale
import java.util.concurrent.TimeUnit

data class AppUpdateCheckResult(
    val currentVersion: String,
    val latestVersion: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val releasePageUrl: String,
    val apkDownloadUrl: String?,
    val hasUpdate: Boolean,
    val checkedAtMs: Long,
)

/**
 * Checks GitHub Releases over HTTPS for newer XemVault builds without downloading
 * or dynamically executing untrusted code. All returned URLs are strictly validated
 * against an HTTPS GitHub host allowlist.
 */
class AppUpdateChecker {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(6_000, TimeUnit.MILLISECONDS)
        .readTimeout(8_000, TimeUnit.MILLISECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    companion object {
        const val REPO_OWNER = "soeb168"
        const val REPO_NAME = "xemvault-nem-wallet"
        const val LATEST_RELEASE_API_URL =
            "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
        const val RELEASES_PAGE_URL =
            "https://github.com/$REPO_OWNER/$REPO_NAME/releases/latest"

        private val ALLOWED_GITHUB_HOSTS = setOf(
            "github.com",
            "api.github.com",
            "objects.githubusercontent.com",
            "release-assets.githubusercontent.com",
        )

        fun validateGithubHttpsUrl(rawUrl: String): Result<String> = runCatching {
            val trimmed = rawUrl.trim()
            require(trimmed.isNotEmpty()) { "URL rilis tidak boleh kosong." }
            require(!trimmed.any { it.isWhitespace() || it.isISOControl() }) {
                "URL rilis mengandung karakter tidak valid."
            }
            val uri = URI(trimmed)
            require(uri.scheme?.equals("https", ignoreCase = true) == true) {
                "URL rilis wajib menggunakan HTTPS."
            }
            require(uri.rawUserInfo == null) {
                "URL rilis tidak boleh mengandung kredensial user:pass@."
            }
            require(uri.port == -1 || uri.port == 443) {
                "URL rilis wajib menggunakan port HTTPS standar (443)."
            }
            val host = uri.host?.lowercase(Locale.US).orEmpty()
            require(host in ALLOWED_GITHUB_HOSTS) {
                "Host URL rilis bukan domain resmi GitHub."
            }
            trimmed
        }

        fun normalizeVersion(raw: String): String =
            raw.trim().removePrefix("v").removePrefix("V").substringBefore('-').substringBefore('+').trim()

        /**
         * Returns true if [latestTag] represents a strictly newer semantic version than [currentVersion].
         */
        fun isNewerVersion(latestTag: String, currentVersion: String): Boolean {
            val latestParts = normalizeVersion(latestTag).split('.').map { it.toIntOrNull() }
            val currentParts = normalizeVersion(currentVersion).split('.').map { it.toIntOrNull() }
            if (latestParts.isEmpty() || latestParts.any { it == null }) return false
            if (currentParts.isEmpty() || currentParts.any { it == null }) return false
            val maxLen = maxOf(latestParts.size, currentParts.size)
            for (i in 0 until maxLen) {
                val l = latestParts.getOrNull(i) ?: 0
                val c = currentParts.getOrNull(i) ?: 0
                if (l > c) return true
                if (l < c) return false
            }
            return false
        }
    }

    suspend fun checkLatestRelease(currentVersion: String): Result<AppUpdateCheckResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val apiUrl = validateGithubHttpsUrl(LATEST_RELEASE_API_URL).getOrThrow()
                val req = Request.Builder()
                    .url(apiUrl)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "XemVault/$currentVersion")
                    .get()
                    .build()

                httpClient.newCall(req).execute().use { resp ->
                    if (resp.code == 404) {
                        throw IllegalStateException("Belum ada rilis resmi di GitHub Releases.")
                    }
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("Gagal memeriksa rilis GitHub (HTTP ${resp.code}).")
                    }
                    val body = resp.body?.string().orEmpty()
                    val json = JSONObject(body)
                    val tagName = json.optString("tag_name").trim()
                    require(tagName.isNotEmpty()) { "Respons rilis GitHub tidak memiliki tag versi." }
                    val releaseTitle = json.optString("name").trim().ifBlank { "XemVault $tagName" }
                    val releaseNotes = json.optString("body").trim().take(600)

                    val rawHtmlUrl = json.optString("html_url").trim()
                    val safeReleasePageUrl = validateGithubHttpsUrl(rawHtmlUrl)
                        .getOrDefault(RELEASES_PAGE_URL)

                    var apkUrl: String? = null
                    val assets = json.optJSONArray("assets")
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.optJSONObject(i) ?: continue
                            val name = asset.optString("name")
                            val dl = asset.optString("browser_download_url")
                            if (name.endsWith(".apk", ignoreCase = true) && dl.isNotBlank()) {
                                val validated = validateGithubHttpsUrl(dl).getOrNull()
                                if (validated != null) {
                                    apkUrl = validated
                                    break
                                }
                            }
                        }
                    }

                    AppUpdateCheckResult(
                        currentVersion = normalizeVersion(currentVersion),
                        latestVersion = normalizeVersion(tagName),
                        releaseTitle = releaseTitle,
                        releaseNotes = releaseNotes,
                        releasePageUrl = safeReleasePageUrl,
                        apkDownloadUrl = apkUrl,
                        hasUpdate = isNewerVersion(tagName, currentVersion),
                        checkedAtMs = System.currentTimeMillis(),
                    )
                }
            }
        }
}
