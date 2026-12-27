package com.example.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.R
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

class AppUpdateManager(context: Context) {

    private val appContext = context.applicationContext
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        appContext.getString(R.string.firestore_database_id)
    )

    private val _state = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val state: StateFlow<AppUpdateState> = _state.asStateFlow()

    val currentVersionCode: Int = BuildConfig.VERSION_CODE
    val currentVersionName: String = BuildConfig.VERSION_NAME

    suspend fun checkForUpdates(silent: Boolean) {
        val current = _state.value
        if (current is AppUpdateState.Downloading || current is AppUpdateState.Checking) return
        if (!silent) {
            _state.value = AppUpdateState.Checking
        }
        try {
            val snapshot = db.collection("appConfig")
                .document("latestUpdate")
                .get()
                .await()

            if (!snapshot.exists()) {
                _state.value = if (silent) AppUpdateState.Idle else AppUpdateState.UpToDate
                return
            }

            val versionCode = snapshot.getLong("versionCode")?.toInt() ?: 0
            val versionName = snapshot.getString("versionName").orEmpty().ifBlank { "$versionCode" }
            val apkUrl = snapshot.getString("apkUrl").orEmpty().trim()
            val releaseNotes = snapshot.getString("releaseNotes").orEmpty().trim()
            val minSupported = snapshot.getLong("minSupportedVersionCode")?.toInt() ?: 0
            val force = (snapshot.getBoolean("forceUpdate") ?: false) ||
                (minSupported > 0 && currentVersionCode < minSupported)

            if (versionCode > currentVersionCode && apkUrl.startsWith("https://")) {
                _state.value = AppUpdateState.Available(
                    AppUpdateInfo(
                        versionCode = versionCode,
                        versionName = versionName,
                        apkUrl = apkUrl,
                        releaseNotes = releaseNotes,
                        forceUpdate = force,
                        minSupportedVersionCode = minSupported
                    )
                )
            } else {
                _state.value = if (silent) AppUpdateState.Idle else AppUpdateState.UpToDate
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            _state.value = if (silent) {
                AppUpdateState.Idle
            } else {
                AppUpdateState.Error("Could not check for updates. Please check your internet connection.")
            }
        }
    }

    suspend fun downloadAndInstall(info: AppUpdateInfo, onBeforeLaunchInstaller: () -> Unit) {
        if (!info.apkUrl.startsWith("https://")) {
            _state.value = AppUpdateState.Error("Invalid update URL.", info)
            return
        }

        _state.value = AppUpdateState.Downloading(
            info = info,
            progress = 0f,
            bytesDownloaded = 0L,
            totalBytes = -1L
        )

        val downloadResult = withContext(Dispatchers.IO) {
            val updatesDir = File(appContext.cacheDir, "updates").apply { mkdirs() }
            // Clean up any previous cached APKs to save storage
            updatesDir.listFiles()?.forEach { old -> old.delete() }
            val targetFile = File(updatesDir, "memorihallcalc-update.apk")

            var connection: HttpURLConnection? = null
            try {
                connection = openWithRedirects(info.apkUrl, maxRedirects = 5)
                val code = connection.responseCode
                if (code !in 200..299) {
                    return@withContext Result.failure(
                        IllegalStateException("Update server returned HTTP $code.")
                    )
                }

                val totalBytes = connection.contentLengthLong.takeIf { it > 0 } ?: -1L
                var downloaded = 0L
                var lastEmitTime = 0L

                connection.inputStream.use { input ->
                    FileOutputStream(targetFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read

                            val now = System.currentTimeMillis()
                            if (now - lastEmitTime >= 65L) {
                                lastEmitTime = now
                                val progress = if (totalBytes > 0) {
                                    (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                } else {
                                    -1f
                                }
                                _state.value = AppUpdateState.Downloading(
                                    info = info,
                                    progress = progress,
                                    bytesDownloaded = downloaded,
                                    totalBytes = totalBytes
                                )
                            }
                        }
                        output.flush()
                    }
                }

                if (!isValidApkFile(targetFile)) {
                    targetFile.delete()
                    return@withContext Result.failure(
                        IllegalStateException("Downloaded file is not a valid APK package.")
                    )
                }

                Result.success(targetFile)
            } catch (e: Exception) {
                targetFile.delete()
                if (e is CancellationException) throw e
                Result.failure(e)
            } finally {
                connection?.disconnect()
            }
        }

        downloadResult.onSuccess { apkFile ->
            if (canInstallPackages()) {
                _state.value = AppUpdateState.ReadyToInstall(info, apkFile)
                onBeforeLaunchInstaller()
                launchInstaller(apkFile)
            } else {
                _state.value = AppUpdateState.NeedsInstallPermission(info, apkFile)
            }
        }.onFailure { err ->
            _state.value = AppUpdateState.Error(
                message = err.message ?: "Update download failed. Please try again.",
                info = info
            )
        }
    }

    fun canInstallPackages(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            appContext.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallPermissionSettings(onBeforeLaunch: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            onBeforeLaunch()
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${appContext.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(intent)
        }
    }

    fun onPermissionCheckResumed(onBeforeLaunchInstaller: () -> Unit) {
        val current = _state.value
        if (current is AppUpdateState.NeedsInstallPermission && canInstallPackages()) {
            _state.value = AppUpdateState.ReadyToInstall(current.info, current.apkFile)
            onBeforeLaunchInstaller()
            launchInstaller(current.apkFile)
        }
    }

    fun launchInstaller(apkFile: File): Boolean {
        return try {
            val contentUri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            true
        } catch (e: Exception) {
            val info = when (val s = _state.value) {
                is AppUpdateState.ReadyToInstall -> s.info
                is AppUpdateState.NeedsInstallPermission -> s.info
                else -> null
            }
            _state.value = AppUpdateState.Error(
                message = e.message ?: "Could not open Android installer.",
                info = info
            )
            false
        }
    }

    fun dismiss() {
        val s = _state.value
        val isForced = (s is AppUpdateState.Available && s.info.forceUpdate) ||
            (s is AppUpdateState.Downloading && s.info.forceUpdate)
        if (!isForced) {
            _state.value = AppUpdateState.Idle
        }
    }

    private fun openWithRedirects(initialUrl: String, maxRedirects: Int): HttpURLConnection {
        var urlStr = initialUrl
        repeat(maxRedirects + 1) {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "MemoriHallCalc/${currentVersionName}")
            }
            val status = conn.responseCode
            if (status in listOf(301, 302, 303, 307, 308)) {
                val next = conn.getHeaderField("Location")
                conn.disconnect()
                if (next.isNullOrBlank() || !next.startsWith("https://")) {
                    throw IllegalStateException("Update redirect must use HTTPS.")
                }
                urlStr = next
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects while downloading update.")
    }

    private fun isValidApkFile(file: File): Boolean {
        if (!file.exists() || file.length() < 100_000L) return false
        return try {
            file.inputStream().use { input ->
                val header = ByteArray(2)
                input.read(header) == 2 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte()
            }
        } catch (_: Exception) {
            false
        }
    }
}
