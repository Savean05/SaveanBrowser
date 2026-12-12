package com.example.saveanbrowser

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/**
 * Self-update via GitHub Releases.
 *
 * How to publish an update:
 *  1. Bump versionName (and versionCode) in app/build.gradle.kts, e.g. "1.1".
 *  2. Build the release APK (Build > Generate APKs, or gradlew assembleRelease).
 *  3. On GitHub, create a release in GITHUB_OWNER/GITHUB_REPO with tag "v1.1"
 *     and attach the .apk file as an asset.
 * The app compares the latest release tag with its own versionName and offers the
 * first .apk asset if the release is newer. The repo must be public, since the TV
 * calls the GitHub API without a token.
 */
class AppUpdater(private val context: Activity) {

    companion object {
        const val GITHUB_OWNER = "Savean05"
        const val GITHUB_REPO = "SaveanBrowser"
        private const val LATEST_RELEASE_URL =
            "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
    }

    private val mainHandler = Handler(Looper.getMainLooper())

    private data class Release(val version: String, val apkUrl: String, val notes: String)

    fun checkForUpdates(manual: Boolean = false) {
        thread {
            try {
                val release = fetchLatestRelease()
                val current = currentVersionName()
                if (release != null && isNewer(release.version, current)) {
                    mainHandler.post { showUpdateDialog(release, current) }
                } else if (manual) {
                    toast("App is up to date ($current).")
                }
            } catch (e: Exception) {
                e.printStackTrace()
                if (manual) toast("Failed to check for updates.")
            }
        }
    }

    private fun fetchLatestRelease(): Release? {
        val connection = (URL(LATEST_RELEASE_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "SaveanBrowser-Updater")
        }
        try {
            // 404 = no releases yet (or repo is private): treat as "nothing to update"
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            if (json.optBoolean("draft") || json.optBoolean("prerelease")) return null

            val assets = json.optJSONArray("assets") ?: return null
            var apkUrl = ""
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url")
                    break
                }
            }
            if (apkUrl.isEmpty()) return null
            return Release(
                version = json.optString("tag_name").trim().removePrefix("v").removePrefix("V"),
                apkUrl = apkUrl,
                notes = json.optString("body").trim()
            )
        } finally {
            connection.disconnect()
        }
    }

    private fun currentVersionName(): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0"
    } catch (e: Exception) {
        "0"
    }

    /** Compares dotted versions numerically: 1.10 > 1.9, 1.2 == 1.2.0. */
    private fun isNewer(remote: String, local: String): Boolean {
        fun parts(v: String) = v.split('.', '-', '_').map { p -> p.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
        val r = parts(remote)
        val l = parts(local)
        for (i in 0 until maxOf(r.size, l.size)) {
            val a = r.getOrElse(i) { 0 }
            val b = l.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return false
    }

    private fun showUpdateDialog(release: Release, current: String) {
        if (context.isFinishing || context.isDestroyed) return
        val notes = if (release.notes.isNotEmpty()) "\n\n${release.notes.take(600)}" else ""
        AlertDialog.Builder(context)
            .setTitle("Update available")
            .setMessage("Version ${release.version} is available (you have $current). Download and install it?$notes")
            .setPositiveButton("Update") { _, _ -> downloadAndInstall(release.apkUrl) }
            .setNegativeButton("Later", null)
            .show()
    }

    private fun downloadAndInstall(apkUrl: String) {
        // Android 8+: the user must allow this app to install unknown apps once.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            toast("Allow SaveanBrowser to install apps, then choose Update again.")
            try {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
            return
        }

        toast("Downloading update...")
        thread {
            try {
                val file = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "update.apk")
                if (file.exists()) file.delete()

                // GitHub asset links redirect to another host; follow redirects manually to be safe.
                var url = URL(apkUrl)
                var connection: HttpURLConnection
                var redirects = 0
                while (true) {
                    connection = (url.openConnection() as HttpURLConnection).apply {
                        instanceFollowRedirects = false
                        connectTimeout = 15000
                        readTimeout = 30000
                        setRequestProperty("User-Agent", "SaveanBrowser-Updater")
                    }
                    val code = connection.responseCode
                    if (code in 300..399 && redirects < 5) {
                        val location = connection.getHeaderField("Location")
                        connection.disconnect()
                        url = URL(url, location)
                        redirects++
                        continue
                    }
                    if (code != HttpURLConnection.HTTP_OK) throw IllegalStateException("HTTP $code")
                    break
                }

                connection.inputStream.use { input ->
                    file.outputStream().use { output -> input.copyTo(output, 64 * 1024) }
                }
                connection.disconnect()

                mainHandler.post { installApk(file) }
            } catch (e: Exception) {
                e.printStackTrace()
                toast("Download failed.")
            }
        }
    }

    private fun installApk(file: File) {
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Failed to start installation.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun toast(message: String) {
        mainHandler.post { Toast.makeText(context, message, Toast.LENGTH_SHORT).show() }
    }
}
