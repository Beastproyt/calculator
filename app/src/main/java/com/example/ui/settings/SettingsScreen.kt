package com.example.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EnhancedEncryption
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.crypto.E2eeVaultState
import com.example.data.firebase.ChatRepository
import com.example.data.firebase.friendlyFirestoreMessage
import com.example.data.firebase.performSignOut
import com.example.data.local.AppPreferences
import com.example.data.local.VaultSettingsState
import com.example.data.model.UserProfile
import com.example.ui.components.UserAvatar
import com.example.ui.theme.AvatarPalettePairs
import com.example.ui.theme.CreamBackground
import com.example.ui.theme.CreamPrimary
import com.example.ui.theme.CreamReceivedBubble
import com.example.ui.theme.LocalVaultPalette
import com.example.ui.theme.VaultThemeMode
import com.example.ui.theme.VelvetBackground
import com.example.ui.theme.VelvetPrimary
import com.example.ui.theme.VelvetReceivedBubble
import com.example.ui.theme.VelvetSecondary
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    profile: UserProfile,
    settings: VaultSettingsState,
    repository: ChatRepository,
    preferences: AppPreferences,
    currentVersionName: String,
    e2eeState: E2eeVaultState,
    onOpenE2eeSetup: () -> Unit,
    onOpenE2eeUnlock: () -> Unit,
    onOpenE2eeSafety: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onBack: () -> Unit,
    onLockToCalculator: () -> Unit,
    onSignedOut: () -> Unit,
    onUserInteraction: () -> Unit = {}
) {
    val palette = LocalVaultPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var showCustomTimerDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        containerColor = palette.background,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("settings_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = palette.textPrimary
                    )
                }
                Text(
                    text = "Settings & Themes",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onLockToCalculator,
                    modifier = Modifier.testTag("settings_panic_lock_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Calculate,
                        contentDescription = "Lock to calculator",
                        tint = palette.primary
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Profile Summary Card
                Surface(
                    color = palette.surface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(
                            displayName = profile.displayName,
                            colorIndex = profile.avatarColorIndex,
                            size = 62.dp,
                            showOnlineDot = true,
                            isOnline = profile.online
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile.displayName,
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "@${profile.username}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (profile.bio.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = profile.bio,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                    maxLines = 2
                                )
                            }
                        }
                        IconButton(
                            onClick = { showEditProfileDialog = true },
                            modifier = Modifier.testTag("settings_edit_profile_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit profile",
                                tint = palette.primary
                            )
                        }
                    }
                }

                // 2-Theme Switcher Section
                SectionHeader(Icons.Rounded.Palette, "Chat Theme (2 Themes)")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ThemePreviewCard(
                        title = "Midnight Velvet",
                        subtitle = "Dark romantic plum",
                        canvasColor = VelvetBackground,
                        sentGradient = listOf(VelvetPrimary, VelvetSecondary),
                        receivedColor = VelvetReceivedBubble,
                        selected = settings.themeMode == VaultThemeMode.MIDNIGHT_VELVET,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_card_velvet")
                    ) {
                        scope.launch { preferences.setThemeMode(VaultThemeMode.MIDNIGHT_VELVET) }
                    }

                    ThemePreviewCard(
                        title = "Warm Rose Cream",
                        subtitle = "Soft ivory light",
                        canvasColor = CreamBackground,
                        sentGradient = listOf(CreamPrimary, Color(0xFF9F47B8)),
                        receivedColor = CreamReceivedBubble,
                        selected = settings.themeMode == VaultThemeMode.WARM_ROSE_CREAM,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_card_cream")
                    ) {
                        scope.launch { preferences.setThemeMode(VaultThemeMode.WARM_ROSE_CREAM) }
                    }
                }

                // Security & Disguise Section
                SectionHeader(Icons.Rounded.Security, "Vault Security & Privacy")
                Surface(
                    color = palette.surface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    Column {
                        SettingsActionRow(
                            icon = Icons.Rounded.LockReset,
                            title = "Change Secret Calculator PIN",
                            subtitle = if (settings.hasCustomPin) "Custom PIN active • Basic mode only" else "Default PIN 38120 • Basic mode only",
                            onClick = { showChangePinDialog = true }
                        )
                        HorizontalDivider(color = palette.border, modifier = Modifier.padding(horizontal = 16.dp))
                        SettingsActionRow(
                            icon = Icons.Rounded.Calculate,
                            title = "Always re-lock on app exit",
                            subtitle = "Active • Resets to Basic Calculator every time you leave",
                            onClick = onLockToCalculator
                        )
                        HorizontalDivider(color = palette.border, modifier = Modifier.padding(horizontal = 16.dp))
                        // End-to-End Encryption & Cloud Backup status
                        val e2eeSubtitle = when (e2eeState) {
                            is E2eeVaultState.Ready -> "Active • Messages, replies, previews & photos encrypted"
                            is E2eeVaultState.NeedsUnlock -> "Backup found • Tap to unlock with your passphrase"
                            is E2eeVaultState.NeedsSetup -> "Tap to set up your secret Backup Passphrase"
                            is E2eeVaultState.Loading -> "Checking encryption keys..."
                            is E2eeVaultState.Error -> e2eeState.message
                            E2eeVaultState.Idle -> "Tap to verify encryption status"
                        }
                        SettingsActionRow(
                            icon = Icons.Rounded.EnhancedEncryption,
                            title = "End-to-End Encryption",
                            subtitle = e2eeSubtitle,
                            onClick = {
                                when (e2eeState) {
                                    is E2eeVaultState.Ready -> onOpenE2eeSafety()
                                    is E2eeVaultState.NeedsUnlock -> onOpenE2eeUnlock()
                                    else -> onOpenE2eeSetup()
                                }
                            }
                        )
                        HorizontalDivider(color = palette.border, modifier = Modifier.padding(horizontal = 16.dp))
                        // Chat-Only Customizable Inactivity Auto-Lock (On/Off + Presets + Custom seconds)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.LockClock,
                                    contentDescription = null,
                                    tint = palette.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Vault inactivity auto-lock",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = if (settings.vaultIdleLockEnabled) {
                                            "Runs silently across Inbox, Settings, and Chats after login (${settings.vaultIdleLockSeconds}s without touch)."
                                        } else {
                                            "Off • Auto-locks only when you leave the app or tap Lock"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Switch(
                                    checked = settings.vaultIdleLockEnabled,
                                    onCheckedChange = { enabled ->
                                        scope.launch { preferences.setVaultIdleLockEnabled(enabled) }
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = palette.primary
                                    ),
                                    modifier = Modifier.testTag("idle_lock_switch")
                                )
                            }
                            if (settings.vaultIdleLockEnabled) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    AppPreferences.IDLE_LOCK_PRESETS.forEach { sec ->
                                        val selected = settings.vaultIdleLockSeconds == sec
                                        val label = "${sec}s"
                                        Surface(
                                            color = if (selected) palette.primary else palette.surfaceElevated,
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(
                                                1.dp,
                                                if (selected) palette.primary else palette.border
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    scope.launch { preferences.setVaultIdleLockSeconds(sec) }
                                                }
                                                .testTag("idle_lock_option_$label")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (selected) Color.White else palette.textPrimary
                                                )
                                            }
                                        }
                                    }
                                }
                                val isCustom = settings.vaultIdleLockSeconds !in AppPreferences.IDLE_LOCK_PRESETS
                                OutlinedButton(
                                    onClick = { showCustomTimerDialog = true },
                                    border = BorderStroke(
                                        1.dp,
                                        if (isCustom) palette.primary else palette.border
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("idle_lock_custom_button")
                                ) {
                                    Text(
                                        text = if (isCustom) {
                                            "Custom Timer: ${settings.vaultIdleLockSeconds}s (Tap to change)"
                                        } else {
                                            "Set Custom Time (3–300 seconds)"
                                        },
                                        color = if (isCustom) palette.primary else palette.textPrimary,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = palette.border, modifier = Modifier.padding(horizontal = 16.dp))
                        SettingsActionRow(
                            icon = Icons.Rounded.SystemUpdate,
                            title = "Check for Updates",
                            subtitle = "Installed version: v$currentVersionName • In-app update",
                            onClick = onCheckForUpdates
                        )
                        HorizontalDivider(color = palette.border, modifier = Modifier.padding(horizontal = 16.dp))
                        SettingsToggleRow(
                            icon = Icons.Rounded.Visibility,
                            title = "Show activity status",
                            subtitle = "Let friends see when you are active",
                            checked = profile.showActivityStatus,
                            onCheckedChange = { enabled ->
                                scope.launch {
                                    repository.updateProfile(
                                        currentProfile = profile,
                                        newUsername = profile.username,
                                        displayName = profile.displayName,
                                        bio = profile.bio,
                                        avatarColorIndex = profile.avatarColorIndex,
                                        showActivityStatus = enabled,
                                        showReadReceipts = profile.showReadReceipts
                                    ).onFailure { err ->
                                        snackbarHostState.showSnackbar(
                                            friendlyFirestoreMessage(err, "Could not update setting.")
                                        )
                                    }
                                }
                            }
                        )
                        HorizontalDivider(color = palette.border, modifier = Modifier.padding(horizontal = 16.dp))
                        SettingsToggleRow(
                            icon = Icons.Rounded.Check,
                            title = "Read receipts (Seen)",
                            subtitle = "Show Seen when messages are read",
                            checked = profile.showReadReceipts,
                            onCheckedChange = { enabled ->
                                scope.launch {
                                    repository.updateProfile(
                                        currentProfile = profile,
                                        newUsername = profile.username,
                                        displayName = profile.displayName,
                                        bio = profile.bio,
                                        avatarColorIndex = profile.avatarColorIndex,
                                        showActivityStatus = profile.showActivityStatus,
                                        showReadReceipts = enabled
                                    ).onFailure { err ->
                                        snackbarHostState.showSnackbar(
                                            friendlyFirestoreMessage(err, "Could not update setting.")
                                        )
                                    }
                                }
                            }
                        )
                        HorizontalDivider(color = palette.border, modifier = Modifier.padding(horizontal = 16.dp))
                        SettingsToggleRow(
                            icon = Icons.Rounded.Vibration,
                            title = "Calculator key haptics",
                            subtitle = "Subtle vibration when tapping keys",
                            checked = settings.calcHapticsEnabled,
                            onCheckedChange = { enabled ->
                                scope.launch { preferences.setCalcHapticsEnabled(enabled) }
                            }
                        )
                    }
                }

                // Panic Lock & Sign Out
                Button(
                    onClick = onLockToCalculator,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("settings_large_lock_button")
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Lock Back to Calculator Now", style = MaterialTheme.typography.titleMedium)
                }

                OutlinedButton(
                    onClick = {
                        performSignOut(
                            credentialManager = credentialManager,
                            scope = scope,
                            onBeforeSignOut = { repository.updatePresence(false) },
                            onComplete = onSignedOut
                        )
                    },
                    border = BorderStroke(1.dp, palette.error.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("settings_sign_out_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        tint = palette.error,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sign Out", color = palette.error, style = MaterialTheme.typography.titleMedium)
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Change Secret PIN Dialog
    if (showChangePinDialog) {
        var pin1 by remember { mutableStateOf("") }
        var pin2 by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showChangePinDialog = false },
            containerColor = palette.surface,
            titleContentColor = palette.textPrimary,
            title = { Text("Change Calculator Secret PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter a 4–8 digit PIN. Type it in the calculator and press = to unlock.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    OutlinedTextField(
                        value = pin1,
                        onValueChange = { onUserInteraction(); pin1 = it.filter { c -> c.isDigit() }.take(8) },
                        label = { Text("New PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = pin2,
                        onValueChange = { onUserInteraction(); pin2 = it.filter { c -> c.isDigit() }.take(8) },
                        label = { Text("Confirm PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    err?.let {
                        Text(it, color = palette.error, style = MaterialTheme.typography.labelSmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when {
                            pin1.length !in 4..8 -> err = "PIN must be 4 to 8 digits."
                            pin1 != pin2 -> err = "PINs do not match."
                            else -> {
                                scope.launch {
                                    preferences.saveCustomPin(pin1)
                                    showChangePinDialog = false
                                    snackbarHostState.showSnackbar("Secret calculator PIN updated!")
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                ) { Text("Save PIN") }
            },
            dismissButton = {
                TextButton(onClick = { showChangePinDialog = false }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }

    // Edit Profile Dialog
    if (showEditProfileDialog) {
        var newName by remember(profile.displayName) { mutableStateOf(profile.displayName) }
        var newUsername by remember(profile.username) { mutableStateOf(profile.username) }
        var newBio by remember(profile.bio) { mutableStateOf(profile.bio) }
        var newColor by remember(profile.avatarColorIndex) { mutableIntStateOf(profile.avatarColorIndex) }
        var err by remember { mutableStateOf<String?>(null) }
        var saving by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!saving) showEditProfileDialog = false },
            containerColor = palette.surface,
            titleContentColor = palette.textPrimary,
            title = { Text("Edit Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AvatarPalettePairs.forEachIndexed { idx, pair ->
                            val selected = idx == newColor
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(pair.first, pair.second)))
                                    .border(
                                        if (selected) 2.dp else 0.dp,
                                        if (selected) palette.textPrimary else Color.Transparent,
                                        CircleShape
                                    )
                                    .clickable { newColor = idx },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { onUserInteraction(); newName = it.take(40) },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newUsername,
                        onValueChange = { onUserInteraction(); newUsername = it.filter { c -> c.isLetterOrDigit() || c == '_' }.take(20) },
                        label = { Text("Username") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newBio,
                        onValueChange = { onUserInteraction(); newBio = it.take(150) },
                        label = { Text("Bio") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    err?.let {
                        Text(it, color = palette.error, style = MaterialTheme.typography.labelSmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !saving,
                    onClick = {
                        saving = true
                        err = null
                        scope.launch {
                            repository.updateProfile(
                                currentProfile = profile,
                                newUsername = newUsername,
                                displayName = newName,
                                bio = newBio,
                                avatarColorIndex = newColor,
                                showActivityStatus = profile.showActivityStatus,
                                showReadReceipts = profile.showReadReceipts
                            ).onSuccess {
                                saving = false
                                showEditProfileDialog = false
                                snackbarHostState.showSnackbar("Profile saved")
                            }.onFailure { e ->
                                saving = false
                                err = e.message ?: friendlyFirestoreMessage(e, "Failed to update profile.")
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                ) { Text(if (saving) "Saving..." else "Save") }
            },
            dismissButton = {
                TextButton(enabled = !saving, onClick = { showEditProfileDialog = false }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }

    // Custom Chat Auto-Lock Timer Dialog
    if (showCustomTimerDialog) {
        var input by remember { mutableStateOf(settings.vaultIdleLockSeconds.toString()) }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showCustomTimerDialog = false },
            containerColor = palette.surface,
            titleContentColor = palette.textPrimary,
            title = { Text("Custom Auto-Lock Timer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter seconds (3 to 300). Timer runs silently across Inbox, Settings, and Chats after login and resets on every touch.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    OutlinedTextField(
                        value = input,
                        onValueChange = { value ->
                            onUserInteraction()
                            input = value.filter { it.isDigit() }.take(3)
                            err = null
                        },
                        label = { Text("Seconds (3–300)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("idle_lock_custom_input")
                    )
                    err?.let {
                        Text(it, color = palette.error, style = MaterialTheme.typography.labelSmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = input.toIntOrNull()
                        if (parsed == null || parsed !in 3..300) {
                            err = "Please enter a number between 3 and 300 seconds."
                        } else {
                            scope.launch {
                                preferences.setVaultIdleLockSeconds(parsed)
                                showCustomTimerDialog = false
                                snackbarHostState.showSnackbar("Chat auto-lock set to ${parsed}s")
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                    modifier = Modifier.testTag("idle_lock_custom_save")
                ) { Text("Save Timer") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomTimerDialog = false }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun SectionHeader(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String) {
    val palette = LocalVaultPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = palette.primary, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = palette.textSecondary
        )
    }
}

@Composable
private fun ThemePreviewCard(
    title: String,
    subtitle: String,
    canvasColor: Color,
    sentGradient: List<Color>,
    receivedColor: Color,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalVaultPalette.current
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        color = palette.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) palette.primary else palette.border
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Mini chat preview swatch
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(canvasColor)
                    .padding(10.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .width(56.dp)
                        .height(14.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(receivedColor)
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.End)
                        .width(66.dp)
                        .height(14.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Brush.linearGradient(sentGradient))
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(palette.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Check, "Selected", tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val palette = LocalVaultPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = palette.primary, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
        }
    }
}

@Composable
private fun SettingsToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalVaultPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = palette.primary
            )
        )
    }
}
