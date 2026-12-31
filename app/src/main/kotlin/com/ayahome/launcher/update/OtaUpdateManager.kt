package com.ayahome.launcher.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.ayahome.launcher.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class UpdateCandidate(
    val versionName: String,
    val downloadUrl: String,
    val releaseNotes: String = "",
    val sizeBytes: Long = 0L
)

@Serializable
private data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    @SerialName("name") val name: String = "",
    @SerialName("body") val body: String = "",
    @SerialName("draft") val draft: Boolean = false,
    @SerialName("prerelease") val prerelease: Boolean = false,
    @SerialName("assets") val assets: List<GitHubAssetDto> = emptyList()
)

@Serializable
private data class GitHubAssetDto(
    @SerialName("name") val name: String = "",
    @SerialName("size") val size: Long = 0L,
    @SerialName("browser_download_url") val downloadUrl: String = ""
)

/**
 * Checks GitHub Releases (`https://api.github.com/repos/<repo>/releases/latest`), downloads
 * newer `AYAHome.apk` release assets with redirect support, and hands them off to Android's
 * package installer via [FileProvider].
 */
object OtaUpdateManager {

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Compares semantic versions (e.g. `v1.1.0` vs `1.0.0`, `1.10.0` vs `1.9.0`).
     * Returns true strictly when [remoteVersion] is newer than [currentVersion].
     */
    fun isNewerVersion(remoteVersion: String, currentVersion: String): Boolean {
        val remote = parseSemver(remoteVersion) ?: return false
        val current = parseSemver(currentVersion) ?: return false
        val maxLen = maxOf(remote.size, current.size)
        for (i in 0 until maxLen) {
            val r = remote.getOrElse(i) { 0 }
            val c = current.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    internal fun parseSemver(raw: String): List<Int>? {
        val clean = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
            .trim()
        if (clean.isEmpty()) return null
        val parts = clean.split('.').map { it.toIntOrNull() ?: return null }
        return if (parts.isEmpty()) null else parts
    }

    suspend fun checkGitHubRelease(
        repo: String = BuildConfig.GITHUB_REPO,
        currentVersion: String = BuildConfig.VERSION_NAME
    ): UpdateCandidate? = withContext(Dispatchers.IO) {
        if (repo.isBlank() || !repo.contains('/')) return@withContext null

        val url = URL("https://api.github.com/repos/$repo/releases/latest")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 6_000
            readTimeout = 10_000
            useCaches = false
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "AYAHome-Android/$currentVersion")
        }
        try {
            val code = conn.responseCode
            if (code == 404) return@withContext null
            if (code !in 200..299) {
                throw IOException("GitHub API returned HTTP $code")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val release = json.decodeFromString(GitHubReleaseDto.serializer(), body)
            if (release.draft) return@withContext null

            val remoteVersion = release.tagName.removePrefix("v").removePrefix("V").trim()
            if (!isNewerVersion(remoteVersion, currentVersion)) return@withContext null

            val apkAsset = release.assets.firstOrNull {
                it.name.equals("AYAHome.apk", ignoreCase = true)
            } ?: release.assets.firstOrNull {
                it.name.endsWith(".apk", ignoreCase = true)
            } ?: return@withContext null

            if (apkAsset.downloadUrl.isBlank()) return@withContext null

            UpdateCandidate(
                versionName = remoteVersion,
                downloadUrl = apkAsset.downloadUrl,
                releaseNotes = release.body.trim(),
                sizeBytes = apkAsset.size
            )
        } finally {
            conn.disconnect()
        }
    }

    suspend fun downloadApk(
        candidate: UpdateCandidate,
        destFile: File,
        onProgress: (Float) -> Unit = {}
    ): File = withContext(Dispatchers.IO) {
        destFile.parentFile?.mkdirs()
        val tempFile = File(destFile.parentFile, ".tmp_${destFile.name}")
        try {
            var currentUrl = candidate.downloadUrl
            var redirects = 0
            var conn: HttpURLConnection

            while (true) {
                conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8_000
                    readTimeout = 60_000
                    instanceFollowRedirects = false
                    useCaches = false
                    setRequestProperty("User-Agent", "AYAHome-Android/${BuildConfig.VERSION_NAME}")
                }
                val code = conn.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val location = conn.getHeaderField("Location")
                        ?: throw IOException("Redirect without Location header")
                    conn.disconnect()
                    redirects++
                    if (redirects > 8) throw IOException("Too many redirects while downloading APK")
                    currentUrl = URL(URL(currentUrl), location).toString()
                    continue
                }
                if (code !in 200..299) {
                    conn.disconnect()
                    throw IOException("Download failed with HTTP $code")
                }
                break
            }

            try {
                val totalBytes = conn.contentLengthLong.takeIf { it > 0L } ?: candidate.sizeBytes
                val buffer = ByteArray(32 * 1024)
                var downloaded = 0L

                BufferedInputStream(conn.inputStream, buffer.size).use { input ->
                    BufferedOutputStream(FileOutputStream(tempFile), buffer.size).use { output ->
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0L) {
                                onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                    }
                }
                if (downloaded < 100_000L) {
                    throw IOException("Downloaded APK is unexpectedly small ($downloaded bytes)")
                }
            } finally {
                conn.disconnect()
            }

            if (destFile.exists()) destFile.delete()
            if (!tempFile.renameTo(destFile)) {
                tempFile.copyTo(destFile, overwrite = true)
                tempFile.delete()
            }
            onProgress(1f)
            destFile
        } catch (t: Throwable) {
            tempFile.delete()
            throw t
        }
    }

    /**
     * Launches Android's system package installer for [apkFile], or opens the per-app
     * "Install unknown apps" permission screen if the user hasn't granted permission yet.
     *
     * Returns true if the package installer was launched, false if permission settings were opened.
     */
    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        if (!context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(permIntent)
            return false
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
        return true
    }
}
