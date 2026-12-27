package com.example.ui.onboarding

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.firebase.ChatRepository
import com.example.data.firebase.friendlyFirestoreMessage
import com.example.data.local.AppPreferences
import com.example.data.model.UserProfile
import com.example.ui.components.UserAvatar
import com.example.ui.components.VaultErrorBanner
import com.example.ui.theme.AvatarPalettePairs
import com.example.ui.theme.LocalVaultPalette
import kotlinx.coroutines.launch

@Composable
fun ProfileSetupScreen(
    suggestedName: String,
    hasCustomPin: Boolean,
    repository: ChatRepository,
    preferences: AppPreferences,
    onProfileCreated: (UserProfile) -> Unit
) {
    val palette = LocalVaultPalette.current
    val scope = rememberCoroutineScope()

    var displayName by remember { mutableStateOf(suggestedName.take(40)) }
    var username by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var avatarColorIndex by remember { mutableIntStateOf(0) }
    var secretPin by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.primary,
        unfocusedBorderColor = palette.border,
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
        focusedLabelColor = palette.primary,
        unfocusedLabelColor = palette.textSecondary,
        cursorColor = palette.primary,
        focusedContainerColor = palette.surface,
        unfocusedContainerColor = palette.surface
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Create Your Profile",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Pick a unique @username so your partner can find you.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )

            Spacer(modifier = Modifier.height(24.dp))

            UserAvatar(
                displayName = displayName.ifBlank { username.ifBlank { "Me" } },
                colorIndex = avatarColorIndex,
                size = 84.dp
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Color picker row
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AvatarPalettePairs.forEachIndexed { index, pair ->
                    val selected = index == avatarColorIndex
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(pair.first, pair.second)))
                            .border(
                                width = if (selected) 2.5.dp else 0.dp,
                                color = if (selected) palette.textPrimary else Color.Transparent,
                                shape = CircleShape
                            )
                            .clickable { avatarColorIndex = index },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected color",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it.take(40) },
                label = { Text("Display Name") },
                leadingIcon = { Icon(Icons.Rounded.PersonOutline, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setup_display_name_input")
            )

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = username,
                onValueChange = { raw ->
                    username = raw.filter { it.isLetterOrDigit() || it == '_' }.take(20)
                },
                label = { Text("Unique Username") },
                placeholder = { Text("e.g. aarav_07") },
                leadingIcon = { Icon(Icons.Rounded.AlternateEmail, contentDescription = null) },
                supportingText = { Text("3–20 letters, numbers, or underscore") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setup_username_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it.take(150) },
                label = { Text("Bio (optional)") },
                placeholder = { Text("A short line about you") },
                maxLines = 2,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = secretPin,
                onValueChange = { raw ->
                    secretPin = raw.filter { it.isDigit() }.take(8)
                },
                label = {
                    Text(if (hasCustomPin) "New Calculator PIN (optional)" else "Set Secret Calculator PIN")
                },
                placeholder = { Text("4–8 digits (e.g. 2580)") },
                supportingText = {
                    Text("Enter this PIN in the calculator and press = to open chats")
                },
                leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setup_pin_input")
            )

            errorMessage?.let { msg ->
                Spacer(modifier = Modifier.height(10.dp))
                VaultErrorBanner(message = msg, onDismiss = { errorMessage = null })
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    errorMessage = null
                    if (secretPin.isNotEmpty() && secretPin.length !in 4..8) {
                        errorMessage = "Secret PIN must be 4 to 8 digits."
                        return@Button
                    }
                    isSaving = true
                    scope.launch {
                        val result = repository.createProfileWithUsername(
                            username = username,
                            displayName = displayName,
                            bio = bio,
                            avatarColorIndex = avatarColorIndex
                        )
                        result.onSuccess { profile ->
                            if (secretPin.length in 4..8) {
                                preferences.saveCustomPin(secretPin)
                            }
                            isSaving = false
                            onProfileCreated(profile)
                        }.onFailure { err ->
                            isSaving = false
                            errorMessage = err.message
                                ?: friendlyFirestoreMessage(err, "Could not create profile.")
                        }
                    }
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = palette.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("setup_save_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = "Enter Private Chat",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
