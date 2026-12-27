package com.example.ui.crypto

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EnhancedEncryption
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.LocalVaultPalette
import com.example.ui.theme.SpaceGroteskFamily
import kotlinx.coroutines.launch

@Composable
fun E2eeSetupDialog(
    onSetup: suspend (String) -> Result<String>,
    onDismissLater: (() -> Unit)? = null
) {
    val palette = LocalVaultPalette.current
    val scope = rememberCoroutineScope()
    var pass1 by remember { mutableStateOf("") }
    var pass2 by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = { if (!busy && onDismissLater != null) onDismissLater() },
        properties = DialogProperties(
            dismissOnBackPress = !busy && onDismissLater != null,
            dismissOnClickOutside = !busy && onDismissLater != null
        )
    ) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("e2ee_setup_dialog")
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EnhancedEncryption,
                        contentDescription = "End-to-end encryption",
                        tint = palette.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = "Protect Your Chats",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                }

                Text(
                    text = "Create a secret Backup Passphrase (6+ characters). All your messages, replies, previews, and photos will be encrypted end-to-end so only you and your chat partner can ever read them — not even the server admin.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )

                Surface(
                    color = palette.surfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    Text(
                        text = "Remember this passphrase! You'll only need it once if you reinstall the app or switch phones to restore all past chats.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                OutlinedTextField(
                    value = pass1,
                    onValueChange = { pass1 = it; error = null },
                    label = { Text("Backup Passphrase") },
                    singleLine = true,
                    enabled = !busy,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("e2ee_pass_input")
                )

                OutlinedTextField(
                    value = pass2,
                    onValueChange = { pass2 = it; error = null },
                    label = { Text("Confirm Passphrase") },
                    singleLine = true,
                    enabled = !busy,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("e2ee_pass_confirm_input")
                )

                error?.let {
                    Text(it, color = palette.error, style = MaterialTheme.typography.labelSmall)
                }

                Button(
                    enabled = !busy,
                    onClick = {
                        when {
                            pass1.trim().length < 6 -> error = "Passphrase must be at least 6 characters."
                            pass1 != pass2 -> error = "Passphrases do not match."
                            else -> {
                                busy = true
                                scope.launch {
                                    onSetup(pass1).onFailure { err ->
                                        error = err.message ?: "Could not enable encryption."
                                    }
                                    busy = false
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("e2ee_setup_submit")
                ) {
                    if (busy) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Securing Keys...", color = Color.White)
                    } else {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Enable End-to-End Encryption", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }

                onDismissLater?.let { later ->
                    TextButton(
                        enabled = !busy,
                        onClick = later,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Not now", color = palette.textSecondary)
                    }
                }
            }
        }
    }
}

@Composable
fun E2eeUnlockDialog(
    onUnlock: suspend (String) -> Result<String>,
    onLockToCalculator: () -> Unit
) {
    val palette = LocalVaultPalette.current
    val scope = rememberCoroutineScope()
    var passphrase by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("e2ee_unlock_dialog")
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = "Unlock encrypted backup",
                        tint = palette.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = "Restore Encrypted Chats",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                }

                Text(
                    text = "Enter your secret Backup Passphrase once on this device to unlock and restore all your end-to-end encrypted messages and photos.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )

                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it; error = null },
                    label = { Text("Backup Passphrase") },
                    singleLine = true,
                    enabled = !busy,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("e2ee_unlock_input")
                )

                error?.let {
                    Text(it, color = palette.error, style = MaterialTheme.typography.labelSmall)
                }

                Button(
                    enabled = !busy,
                    onClick = {
                        if (passphrase.trim().isEmpty()) {
                            error = "Please enter your backup passphrase."
                            return@Button
                        }
                        busy = true
                        scope.launch {
                            onUnlock(passphrase).onFailure { err ->
                                error = err.message ?: "Incorrect passphrase."
                            }
                            busy = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("e2ee_unlock_submit")
                ) {
                    if (busy) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Unlocking...", color = Color.White)
                    } else {
                        Text("Unlock My Chats", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedButton(
                    enabled = !busy,
                    onClick = onLockToCalculator,
                    border = BorderStroke(1.dp, palette.border),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Back to Calculator", color = palette.textSecondary)
                }
            }
        }
    }
}

@Composable
fun E2eeSafetyDialog(
    partnerName: String?,
    safetyCode: String?,
    onRotatePassphrase: (suspend (String) -> Result<Unit>)?,
    onDismiss: () -> Unit
) {
    val palette = LocalVaultPalette.current
    val scope = rememberCoroutineScope()
    var showChange by remember { mutableStateOf(false) }
    var pass1 by remember { mutableStateOf("") }
    var pass2 by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }
    var isErr by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = { if (!busy) onDismiss() }) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = "Verified encryption",
                        tint = palette.online,
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        text = "End-to-End Encrypted",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                }

                Text(
                    text = if (partnerName != null) {
                        "Messages, replies, previews, and photos with $partnerName are encrypted on your phone with ECDH P-256 + AES-256-GCM before being saved to the cloud."
                    } else {
                        "Your private key is protected with your personal Backup Passphrase and cached in your device's hardware Keystore."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )

                if (!safetyCode.isNullOrBlank()) {
                    Surface(
                        color = palette.surfaceElevated,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Safety Fingerprint",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = safetyCode,
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = SpaceGroteskFamily,
                                fontWeight = FontWeight.Bold,
                                color = palette.primary
                            )
                        }
                    }
                }

                if (onRotatePassphrase != null && showChange) {
                    OutlinedTextField(
                        value = pass1,
                        onValueChange = { pass1 = it; msg = null },
                        label = { Text("New Backup Passphrase") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = pass2,
                        onValueChange = { pass2 = it; msg = null },
                        label = { Text("Confirm New Passphrase") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                msg?.let {
                    Text(
                        it,
                        color = if (isErr) palette.error else palette.online,
                        style = MaterialTheme.typography.labelSmall
                    )
                }

                if (onRotatePassphrase != null) {
                    if (!showChange) {
                        OutlinedButton(
                            onClick = { showChange = true },
                            border = BorderStroke(1.dp, palette.border),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("Change Backup Passphrase", color = palette.textPrimary)
                        }
                    } else {
                        Button(
                            enabled = !busy,
                            onClick = {
                                when {
                                    pass1.trim().length < 6 -> {
                                        isErr = true; msg = "Passphrase must be at least 6 characters."
                                    }
                                    pass1 != pass2 -> {
                                        isErr = true; msg = "Passphrases do not match."
                                    }
                                    else -> {
                                        busy = true
                                        scope.launch {
                                            onRotatePassphrase(pass1)
                                                .onSuccess {
                                                    isErr = false
                                                    msg = "Backup passphrase updated! Old chats remain safe."
                                                    showChange = false
                                                    pass1 = ""; pass2 = ""
                                                }
                                                .onFailure { err ->
                                                    isErr = true
                                                    msg = err.message ?: "Could not update passphrase."
                                                }
                                            busy = false
                                        }
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text(if (busy) "Updating..." else "Save New Passphrase", color = Color.White)
                        }
                    }
                }

                TextButton(
                    enabled = !busy,
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Close", color = palette.textSecondary)
                }
            }
        }
    }
}
