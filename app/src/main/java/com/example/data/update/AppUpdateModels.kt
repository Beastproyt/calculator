package com.example.data.update

import java.io.File

data class AppUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val releaseNotes: String,
    val forceUpdate: Boolean = false,
    val minSupportedVersionCode: Int = 0
)

sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data object Checking : AppUpdateState
    data object UpToDate : AppUpdateState
    data class Available(val info: AppUpdateInfo) : AppUpdateState
    data class Downloading(
        val info: AppUpdateInfo,
        val progress: Float,
        val bytesDownloaded: Long,
        val totalBytes: Long
    ) : AppUpdateState

    data class NeedsInstallPermission(
        val info: AppUpdateInfo,
        val apkFile: File
    ) : AppUpdateState

    data class ReadyToInstall(
        val info: AppUpdateInfo,
        val apkFile: File
    ) : AppUpdateState

    data class Error(
        val message: String,
        val info: AppUpdateInfo? = null
    ) : AppUpdateState
}
