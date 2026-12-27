package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.firebase.ChatRepository
import com.example.data.local.AppPreferences
import com.example.data.local.VaultSettingsState
import com.example.data.model.UiState
import com.example.ui.auth.VaultAuthScreen
import com.example.ui.calculator.CalculatorScreen
import com.example.ui.calculator.CalculatorViewModel
import com.example.ui.chat.ChatThreadScreen
import com.example.ui.chat.ChatThreadViewModel
import com.example.ui.inbox.InboxScreen
import com.example.ui.inbox.InboxViewModel
import com.example.ui.onboarding.ProfileSetupScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.theme.LocalVaultPalette
import com.example.ui.theme.MemoriVaultTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private sealed interface VaultRoute {
    data object Inbox : VaultRoute
    data class Chat(val chatId: String) : VaultRoute
    data object Settings : VaultRoute
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MemoriHallCalcApp()
        }
    }
}

@Composable
private fun MemoriHallCalcApp() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val preferences = remember(context) { AppPreferences(context.applicationContext) }
    val repository = remember(context) { ChatRepository(context.applicationContext) }
    val settings by preferences.settingsFlow.collectAsStateWithLifecycle(
        initialValue = VaultSettingsState()
    )

    var isVaultUnlocked by remember { mutableStateOf(false) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var hasLoadedProfile by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser == null) {
                hasLoadedProfile = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val calcViewModel: CalculatorViewModel = viewModel(
        factory = viewModelFactory {
            initializer { CalculatorViewModel(preferences) }
        }
    )

    // Sync cached PIN hash immediately for 0ms unlock check
    LaunchedEffect(settings.pinHash) {
        calcViewModel.updateCachedPinHash(settings.pinHash)
    }

    fun lockToCalculator() {
        if (currentUser != null && hasLoadedProfile) {
            scope.launch {
                repository.updatePresence(false)
            }
        }
        calcViewModel.resetToStealthBasic()
        isVaultUnlocked = false
    }

    // ALWAYS re-lock to a clean Basic Calculator every time the app leaves foreground
    DisposableEffect(lifecycleOwner, isVaultUnlocked, currentUser?.uid, hasLoadedProfile) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                if (isVaultUnlocked && currentUser != null && hasLoadedProfile) {
                    scope.launch {
                        repository.updatePresence(false)
                    }
                }
                calcViewModel.resetToStealthBasic()
                isVaultUnlocked = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    MemoriVaultTheme(mode = settings.themeMode) {
        AnimatedContent(
            targetState = isVaultUnlocked,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "disguise_vault_switch"
        ) { unlocked ->
            if (!unlocked) {
                CalculatorScreen(
                    viewModel = calcViewModel,
                    skinMode = settings.calcSkinMode,
                    hapticsEnabled = settings.calcHapticsEnabled,
                    onSelectSkin = { skin -> scope.launch { preferences.setCalcSkinMode(skin) } },
                    onUnlockVault = { isVaultUnlocked = true }
                )
            } else {
                BackHandler { lockToCalculator() }
                val user = currentUser
                if (user == null) {
                    VaultAuthScreen(
                        hasCustomPin = settings.hasCustomPin,
                        onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                        onLockToCalculator = { lockToCalculator() }
                    )
                } else {
                    val uid = user.uid
                    key(uid) {
                        VaultAuthenticatedHost(
                            currentUserId = uid,
                            googleDisplayName = user.displayName.orEmpty(),
                            settings = settings,
                            repository = repository,
                            preferences = preferences,
                            onProfileReadyChanged = { ready -> hasLoadedProfile = ready },
                            onLockToCalculator = { lockToCalculator() },
                            onSignedOut = {
                                hasLoadedProfile = false
                                currentUser = null
                                isVaultUnlocked = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultAuthenticatedHost(
    currentUserId: String,
    googleDisplayName: String,
    settings: VaultSettingsState,
    repository: ChatRepository,
    preferences: AppPreferences,
    onProfileReadyChanged: (Boolean) -> Unit,
    onLockToCalculator: () -> Unit,
    onSignedOut: () -> Unit
) {
    val palette = LocalVaultPalette.current
    val inboxViewModel: InboxViewModel = viewModel(
        key = "inbox_$currentUserId",
        factory = viewModelFactory {
            initializer { InboxViewModel(currentUserId, repository) }
        }
    )

    val myProfileState by inboxViewModel.myProfileState.collectAsStateWithLifecycle()
    val loadedProfile = (myProfileState as? UiState.Success)?.data
    LaunchedEffect(loadedProfile?.uid) {
        val ready = loadedProfile != null
        onProfileReadyChanged(ready)
        if (ready) {
            inboxViewModel.setOnlinePresence(true)
        }
    }
    var route by remember(currentUserId) { mutableStateOf<VaultRoute>(VaultRoute.Inbox) }

    when (val pState = myProfileState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.background),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = palette.primary)
            }
        }

        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.background),
                contentAlignment = Alignment.Center
            ) {
                VaultAuthScreen(
                    hasCustomPin = settings.hasCustomPin,
                    onAuthSuccess = {},
                    onLockToCalculator = onLockToCalculator
                )
            }
        }

        is UiState.Success -> {
            val profile = pState.data
            if (profile == null) {
                ProfileSetupScreen(
                    suggestedName = googleDisplayName,
                    hasCustomPin = settings.hasCustomPin,
                    repository = repository,
                    preferences = preferences,
                    onProfileCreated = {
                        route = VaultRoute.Inbox
                    }
                )
            } else {
                when (val currentRoute = route) {
                    is VaultRoute.Inbox -> {
                        InboxScreen(
                            currentUserId = currentUserId,
                            myProfile = profile,
                            viewModel = inboxViewModel,
                            onOpenChat = { chatId -> route = VaultRoute.Chat(chatId) },
                            onOpenSettings = { route = VaultRoute.Settings },
                            onLockToCalculator = onLockToCalculator
                        )
                    }

                    is VaultRoute.Chat -> {
                        BackHandler { route = VaultRoute.Inbox }
                        val chatViewModel: ChatThreadViewModel = viewModel(
                            key = "chat_${currentUserId}_${currentRoute.chatId}",
                            factory = viewModelFactory {
                                initializer {
                                    ChatThreadViewModel(
                                        chatId = currentRoute.chatId,
                                        currentUserId = currentUserId,
                                        repository = repository
                                    )
                                }
                            }
                        )
                        ChatThreadScreen(
                            currentUserId = currentUserId,
                            myProfile = profile,
                            viewModel = chatViewModel,
                            onBack = { route = VaultRoute.Inbox },
                            onLockToCalculator = onLockToCalculator
                        )
                    }

                    is VaultRoute.Settings -> {
                        BackHandler { route = VaultRoute.Inbox }
                        SettingsScreen(
                            profile = profile,
                            settings = settings,
                            repository = repository,
                            preferences = preferences,
                            onBack = { route = VaultRoute.Inbox },
                            onLockToCalculator = onLockToCalculator,
                            onSignedOut = onSignedOut
                        )
                    }
                }
            }
        }
    }
}
