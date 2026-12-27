package com.example.ui.update

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.CalcSkinMode
import com.example.data.update.AppUpdateInfo
import com.example.data.update.AppUpdateState
import com.example.ui.theme.calcSkinFor
import java.io.File
import java.util.Locale

@Composable
fun AppUpdateDialog(
    state: AppUpdateState,
    currentVersionName: String,
    skinMode: CalcSkinMode,
    onStartDownload: (AppUpdateInfo) -> Unit,
    onOpenPermissionSettings: () -> Unit,
    onInstallNow: (File) -> Unit,
    onRetryCheck: () -> Unit,
    onDismiss: () -> Unit
) {
    if (state is AppUpdateState.Idle) return

    val skin = calcSkinFor(skinMode)
    val isForce = when (state) {
        is AppUpdateState.Available -> state.info.forceUpdate
        is AppUpdateState.Downloading -> state.info.forceUpdate
        is AppUpdateState.NeedsInstallPermission -> state.info.forceUpdate
        is AppUpdateState.ReadyToInstall -> state.info.forceUpdate
        else -> false
    }

    val dismissable = !isForce && state !is AppUpdateState.Downloading

    Dialog(
        onDismissRequest = { if (dismissable) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = dismissable,
            dismissOnClickOutside = dismissable
        )
    ) {
        Surface(
            color = skin.surface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, skin.border),
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("app_update_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (state) {
                    is AppUpdateState.Idle -> Unit

                    is AppUpdateState.Checking -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(
                                color = skin.keyEquals,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(28.dp)
                            )
                            Column {
                                Text(
                                    text = "Checking for updates...",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = skin.textPrimary
                                )
                                Text(
                                    text = "Current version: v$currentVersionName",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = skin.textSecondary
                                )
                            }
                        }
                    }

                    is AppUpdateState.UpToDate -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Up to date",
                                tint = skin.keyEquals,
                                modifier = Modifier.size(28.dp)
                            )
                            Column {
                                Text(
                                    text = "You're up to date",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = skin.textPrimary
                                )
                                Text(
                                    text = "MemoriHallCalc v$currentVersionName is the latest version.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = skin.textSecondary
                                )
                            }
                        }
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = skin.keyEquals),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("OK", color = skin.keyEqualsText, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    is AppUpdateState.Available -> {
                        UpdateHeader(
                            icon = Icons.Rounded.SystemUpdate,
                            title = "Update Available",
                            subtitle = "v$currentVersionName  →  v${state.info.versionName}",
                            tint = skin.keyEquals,
                            textPrimary = skin.textPrimary,
                            textSecondary = skin.textSecondary
                        )
                        if (state.info.releaseNotes.isNotBlank()) {
                            Surface(
                                color = skin.keySci,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, skin.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = state.info.releaseNotes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = skin.textPrimary,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        } else {
                            Text(
                                text = "A newer version of MemoriHallCalc is ready to download and install right here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = skin.textSecondary
                            )
                        }

                        Button(
                            onClick = { onStartDownload(state.info) },
                            colors = ButtonDefaults.buttonColors(containerColor = skin.keyEquals),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("update_download_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                tint = skin.keyEqualsText,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Update Now",
                                color = skin.keyEqualsText,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (!state.info.forceUpdate) {
                            TextButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("Later", color = skin.textSecondary)
                            }
                        }
                    }

                    is AppUpdateState.Downloading -> {
                        UpdateHeader(
                            icon = Icons.Rounded.Download,
                            title = "Updating App...",
                            subtitle = "Downloading v${state.info.versionName}",
                            tint = skin.keyEquals,
                            textPrimary = skin.textPrimary,
                            textSecondary = skin.textSecondary
                        )
                        if (state.progress >= 0f) {
                            LinearProgressIndicator(
                                progress = { state.progress },
                                color = skin.keyEquals,
                                trackColor = skin.keySci,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50))
                            )
                            val pct = (state.progress * 100).toInt().coerceIn(0, 100)
                            val downloadedMb = formatMb(state.bytesDownloaded)
                            val totalMb = formatMb(state.totalBytes)
                            Text(
                                text = "$pct%  •  $downloadedMb / $totalMb MB",
                                style = MaterialTheme.typography.labelMedium,
                                color = skin.textSecondary
                            )
                        } else {
                            LinearProgressIndicator(
                                color = skin.keyEquals,
                                trackColor = skin.keySci,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50))
                            )
                            Text(
                                text = "Downloaded ${formatMb(state.bytesDownloaded)} MB...",
                                style = MaterialTheme.typography.labelMedium,
                                color = skin.textSecondary
                            )
                        }
                        Text(
                            text = "Please keep the app open. The installer will open automatically once finished.",
                            style = MaterialTheme.typography.bodySmall,
                            color = skin.textSecondary
                        )
                    }

                    is AppUpdateState.NeedsInstallPermission -> {
                        UpdateHeader(
                            icon = Icons.Rounded.Security,
                            title = "Allow Update Install",
                            subtitle = "One-time permission needed",
                            tint = skin.keyEquals,
                            textPrimary = skin.textPrimary,
                            textSecondary = skin.textSecondary
                        )
                        Text(
                            text = "Tap below and enable \"Allow from this source\" so MemoriHallCalc can open the downloaded update (v${state.info.versionName}).",
                            style = MaterialTheme.typography.bodySmall,
                            color = skin.textSecondary
                        )
                        Button(
                            onClick = onOpenPermissionSettings,
                            colors = ButtonDefaults.buttonColors(containerColor = skin.keyEquals),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Text(
                                text = "Open Permission Settings",
                                color = skin.keyEqualsText,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    is AppUpdateState.ReadyToInstall -> {
                        UpdateHeader(
                            icon = Icons.Rounded.InstallMobile,
                            title = "Ready to Update",
                            subtitle = "v${state.info.versionName} downloaded",
                            tint = skin.keyEquals,
                            textPrimary = skin.textPrimary,
                            textSecondary = skin.textSecondary
                        )
                        Text(
                            text = "Tap Install to apply the update. Your data and settings will stay safe.",
                            style = MaterialTheme.typography.bodySmall,
                            color = skin.textSecondary
                        )
                        Button(
                            onClick = { onInstallNow(state.apkFile) },
                            colors = ButtonDefaults.buttonColors(containerColor = skin.keyEquals),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Text(
                                text = "Install Update",
                                color = skin.keyEqualsText,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    is AppUpdateState.Error -> {
                        UpdateHeader(
                            icon = Icons.Rounded.ErrorOutline,
                            title = "Update Problem",
                            subtitle = "Please try again",
                            tint = skin.danger,
                            textPrimary = skin.textPrimary,
                            textSecondary = skin.textSecondary
                        )
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = skin.textSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onDismiss,
                                border = BorderStroke(1.dp, skin.border),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("Close", color = skin.textPrimary)
                            }
                            Button(
                                onClick = {
                                    val retryInfo = state.info
                                    if (retryInfo != null) onStartDownload(retryInfo) else onRetryCheck()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = skin.keyEquals),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("Retry", color = skin.keyEqualsText, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdateHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    textPrimary: Color,
    textSecondary: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = tint,
            modifier = Modifier.size(30.dp)
        )
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = textPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = textSecondary
            )
        }
    }
}

private fun formatMb(bytes: Long): String {
    if (bytes <= 0L) return "0.0"
    val mb = bytes.toDouble() / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f", mb)
}
