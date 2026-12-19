package com.geminifixer.app

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

object UpdateChecker {

    private const val VERSION_URL = "https://uifixer.vercel.app/downloads/app-version.json"

    fun checkInBackground(activity: AppCompatActivity, showUpToDateToast: Boolean = false) {
        Thread {
            try {
                val currentVersionCode = getInstalledVersionCode(activity)
                val currentVersionName = getInstalledVersionName(activity)
                val conn = (URL("$VERSION_URL?t=${System.currentTimeMillis()}").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 8000
                    useCaches = false
                    setRequestProperty("Cache-Control", "no-cache")
                }

                if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                    conn.disconnect()
                    if (showUpToDateToast) {
                        activity.runOnUiThread {
                            Toast.makeText(activity, "Could not check for updates", Toast.LENGTH_SHORT).show()
                        }
                    }
                    return@Thread
                }

                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()

                val json = JSONObject(body)
                val remoteCode = json.optLong("versionCode", -1L)
                val remoteName = json.optString("versionName", "").ifBlank { remoteCode.toString() }
                val apkUrl = json.optString("apkUrl", "")
                val notes = json.optString("releaseNotes", "")

                if (remoteCode > currentVersionCode && apkUrl.startsWith("https://")) {
                    activity.runOnUiThread {
                        if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                        showUpdateDialog(activity, remoteName, notes, apkUrl)
                    }
                } else if (showUpToDateToast) {
                    activity.runOnUiThread {
                        Toast.makeText(activity, "You're on the latest version (v$currentVersionName)", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (_: Exception) {
                if (showUpToDateToast) {
                    activity.runOnUiThread {
                        Toast.makeText(activity, "Could not check for updates", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }.apply {
            isDaemon = true
            start()
        }
    }

    fun getInstalledVersionName(activity: AppCompatActivity): String {
        return try {
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                activity.packageManager.getPackageInfo(
                    activity.packageName,
                    android.content.pm.PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                activity.packageManager.getPackageInfo(activity.packageName, 0)
            }
            pkgInfo.versionName ?: "1.0.0"
        } catch (_: Exception) {
            "1.0.0"
        }
    }

    private fun getInstalledVersionCode(activity: AppCompatActivity): Long {
        val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            activity.packageManager.getPackageInfo(
                activity.packageName,
                android.content.pm.PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            activity.packageManager.getPackageInfo(activity.packageName, 0)
        }
        return PackageInfoCompat.getLongVersionCode(pkgInfo)
    }

    private fun dp(activity: AppCompatActivity, value: Int): Int =
        (value * activity.resources.displayMetrics.density).toInt()

    private fun roundedBg(fillHex: String, radiusPx: Float, strokeHex: String? = null, strokePx: Int = 0): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
            setColor(Color.parseColor(fillHex))
            if (strokeHex != null && strokePx > 0) {
                setStroke(strokePx, Color.parseColor(strokeHex))
            }
        }
    }

    private fun showUpdateDialog(
        activity: AppCompatActivity,
        versionName: String,
        releaseNotes: String,
        apkUrl: String
    ) {
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg("#111827", dp(activity, 20).toFloat(), "#1e293b", dp(activity, 1))
            setPadding(dp(activity, 22), dp(activity, 22), dp(activity, 22), dp(activity, 20))
        }

        val badgeRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val tagView = TextView(activity).apply {
            text = "UPDATE AVAILABLE"
            textSize = 10.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#60a5fa"))
            background = roundedBg("#1e3a5f", dp(activity, 8).toFloat())
            setPadding(dp(activity, 9), dp(activity, 4), dp(activity, 9), dp(activity, 4))
            letterSpacing = 0.06f
        }
        val verView = TextView(activity).apply {
            text = "v$versionName"
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#94a3b8"))
            setPadding(dp(activity, 10), 0, 0, 0)
        }
        badgeRow.addView(tagView)
        badgeRow.addView(verView)
        root.addView(badgeRow)

        val titleView = TextView(activity).apply {
            text = "New Version of Gemini Fixer"
            textSize = 19f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#f8fafc"))
            setPadding(0, dp(activity, 12), 0, dp(activity, 6))
        }
        root.addView(titleView)

        val notesBox = TextView(activity).apply {
            text = releaseNotes.ifBlank { "Bug fixes, typography improvements, and new features." }
            textSize = 13.5f
            setLineSpacing(dp(activity, 3).toFloat(), 1f)
            setTextColor(Color.parseColor("#cbd5e1"))
            background = roundedBg("#0a0e17", dp(activity, 12).toFloat(), "#1e293b", dp(activity, 1))
            setPadding(dp(activity, 14), dp(activity, 12), dp(activity, 14), dp(activity, 12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(activity, 6)
                bottomMargin = dp(activity, 18)
            }
        }
        root.addView(notesBox)

        val btnRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val laterBtn = TextView(activity).apply {
            text = "Not now"
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#cbd5e1"))
            background = roundedBg("#1f2937", dp(activity, 12).toFloat(), "#334155", dp(activity, 1))
            setPadding(0, dp(activity, 12), 0, dp(activity, 12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(activity, 8)
            }
        }

        val updateBtn = TextView(activity).apply {
            text = "Update Now"
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = roundedBg("#3b82f6", dp(activity, 12).toFloat())
            setPadding(0, dp(activity, 12), 0, dp(activity, 12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f)
        }

        btnRow.addView(laterBtn)
        btnRow.addView(updateBtn)
        root.addView(btnRow)

        val dialog = AlertDialog.Builder(activity)
            .setView(root)
            .setCancelable(true)
            .create()

        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        laterBtn.setOnClickListener { dialog.dismiss() }
        updateBtn.setOnClickListener {
            dialog.dismiss()
            downloadAndInstall(activity, apkUrl, versionName)
        }
        dialog.show()
    }

    private fun downloadAndInstall(
        activity: AppCompatActivity,
        apkUrl: String,
        versionName: String
    ) {
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg("#111827", dp(activity, 20).toFloat(), "#1e293b", dp(activity, 1))
            setPadding(dp(activity, 22), dp(activity, 22), dp(activity, 22), dp(activity, 22))
        }

        val titleText = TextView(activity).apply {
            text = "Updating to v$versionName"
            textSize = 17f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#f8fafc"))
        }
        val statusText = TextView(activity).apply {
            text = "Connecting…"
            textSize = 13f
            setTextColor(Color.parseColor("#94a3b8"))
            setPadding(0, dp(activity, 6), 0, dp(activity, 14))
        }
        val progressBar = ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            isIndeterminate = true
            progressTintList = ColorStateList.valueOf(Color.parseColor("#3b82f6"))
            progressBackgroundTintList = ColorStateList.valueOf(Color.parseColor("#1e293b"))
        }

        root.addView(titleText)
        root.addView(statusText)
        root.addView(progressBar)

        val progressDialog = AlertDialog.Builder(activity)
            .setView(root)
            .setCancelable(false)
            .create()
        progressDialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        progressDialog.show()

        Thread {
            try {
                val updatesDir = File(activity.cacheDir, "updates").apply { mkdirs() }
                val apkFile = File(updatesDir, "Gemini-Fixer-update.apk")
                if (apkFile.exists()) apkFile.delete()

                val conn = (URL("$apkUrl?t=${System.currentTimeMillis()}").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 30000
                    instanceFollowRedirects = true
                    useCaches = false
                }

                if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                    throw IllegalStateException("Download failed (HTTP ${conn.responseCode})")
                }

                val totalBytes = conn.contentLengthLong
                var downloaded = 0L

                conn.inputStream.use { input ->
                    FileOutputStream(apkFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0) {
                                val pct = ((downloaded * 100) / totalBytes).toInt().coerceIn(0, 100)
                                val mbDown = String.format(Locale.US, "%.1f", downloaded / (1024.0 * 1024.0))
                                val mbTotal = String.format(Locale.US, "%.1f", totalBytes / (1024.0 * 1024.0))
                                activity.runOnUiThread {
                                    progressBar.isIndeterminate = false
                                    progressBar.progress = pct
                                    statusText.text = "Downloading… $pct% ($mbDown / $mbTotal MB)"
                                }
                            }
                        }
                        output.flush()
                    }
                }
                conn.disconnect()

                activity.runOnUiThread {
                    if (progressDialog.isShowing) progressDialog.dismiss()
                    launchInstaller(activity, apkFile)
                }
            } catch (e: Exception) {
                activity.runOnUiThread {
                    if (progressDialog.isShowing) progressDialog.dismiss()
                    Toast.makeText(
                        activity,
                        "Update download failed: ${e.message ?: "network error"}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }.apply {
            isDaemon = true
            start()
        }
    }

    private fun launchInstaller(activity: AppCompatActivity, apkFile: File) {
        try {
            val apkUri = FileProvider.getUriForFile(
                activity,
                "${activity.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            activity.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(
                activity,
                "Could not open installer: ${e.message ?: "unknown error"}",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}
