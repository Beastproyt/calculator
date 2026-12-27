package com.example

import android.os.Bundle
import android.os.SystemClock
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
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
import com.example.data.update.AppUpdateManager
import com.example.data.update.AppUpdateState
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
import com.example.ui.update.AppUpdateDialog
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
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
    val updateManager = remember(context) { AppUpdateManager(context.applicationContext) }
    val settings by preferences.settingsFlow.collectAsStateWithLifecycle(
        initialValue = VaultSettingsState()
    )
    val updateState by updateManager.state.collectAsStateWithLifecycle()

    var isVaultUnlocked by remember { mutableStateOf(false) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var hasLoadedProfile by remember { mutableStateOf(false) }
    var lastInteractionMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var isExternalFlowActive by remember { mutableStateOf(false) }

    val isUpdateFlowBusy = updateState is AppUpdateState.Downloading ||
        updateState is AppUpdateState.NeedsInstallPermission ||
        updateState is AppUpdateState.ReadyToInstall ||
        updateState is AppUpdateState.Available

    fun recordInteraction() {
        lastInteractionMs = SystemClock.elapsedRealtime()
    }

    // Silent background update check on app open (zero lag on calculator)
    LaunchedEffect(Unit) {
        updateManager.checkForUpdates(silent = true)
    }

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
        isExternalFlowActive = false
        if (currentUser != null && hasLoadedProfile) {
            scope.launch {
                repository.updatePresence(false)
            }
        }
        calcViewModel.resetToStealthBasic()
        isVaultUnlocked = false
    }

    // 5-second (or configured) inactivity auto-lock while inside unlocked vault
    LaunchedEffect(isVaultUnlocked, settings.vaultIdleLockSeconds, isExternalFlowActive, isUpdateFlowBusy) {
        val timeoutSeconds = settings.vaultIdleLockSeconds
        if (!isVaultUnlocked || timeoutSeconds <= 0) return@LaunchedEffect
        lastInteractionMs = SystemClock.elapsedRealtime()
        val timeoutMs = timeoutSeconds * 1000L
        while (isVaultUnlocked) {
            delay(250L)
            if (isExternalFlowActive || isUpdateFlowBusy) {
                lastInteractionMs = SystemClock.elapsedRealtime()
            } else if (SystemClock.elapsedRealtime() - lastInteractionMs >= timeoutMs) {
                lockToCalculator()
                break
            }
        }
    }

    // ALWAYS re-lock to a clean Basic Calculator every time the app leaves foreground
    // (temporarily skipped only during active Photo Picker or APK Installer handoff)
    DisposableEffect(lifecycleOwner, isVaultUnlocked, currentUser?.uid, hasLoadedProfile, isExternalFlowActive) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    if (!isExternalFlowActive) {
                        if (isVaultUnlocked && currentUser != null && hasLoadedProfile) {
                            scope.launch {
                                repository.updatePresence(false)
                            }
                        }
                        calcViewModel.resetToStealthBasic()
                        isVaultUnlocked = false
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (isExternalFlowActive) {
                        isExternalFlowActive = false
                        recordInteraction()
                    }
                    updateManager.onPermissionCheckResumed(
                        onBeforeLaunchInstaller = { isExternalFlowActive = true }
                    )
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    MemoriVaultTheme(mode = settings.themeMode) {
        Box(modifier = Modifier.fillMaxSize()) {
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
                        onUnlockVault = {
                            recordInteraction()
                            isVaultUnlocked = true
                        }
                    )
                } else {
                    BackHandler { lockToCalculator() }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            // Non-consuming global touch/scroll/drag tracker resets the 5s idle lock
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        awaitPointerEvent(PointerEventPass.Initial)
                                        lastInteractionMs = SystemClock.elapsedRealtime()
                                    }
                                }
                            }
                    ) {
                        val user = currentUser
                        if (user == null) {
                            VaultAuthScreen(
                                hasCustomPin = settings.hasCustomPin,
                                onAuthSuccess = {
                                    recordInteraction()
                                    currentUser = Firebase.auth.currentUser
                                },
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
                                    currentVersionName = updateManager.currentVersionName,
                                    onCheckForUpdates = {
                                        scope.launch { updateManager.checkForUpdates(silent = false) }
                                    },
                                    onProfileReadyChanged = { ready -> hasLoadedProfile = ready },
                                    onUserInteraction = { recordInteraction() },
                                    onPauseIdleLock = { paused ->
                                        isExternalFlowActive = paused
                                        if (!paused) recordInteraction()
                                    },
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

            AppUpdateDialog(
                state = updateState,
                currentVersionName = updateManager.currentVersionName,
                skinMode = settings.calcSkinMode,
                onStartDownload = { info ->
                    scope.launch {
                        updateManager.downloadAndInstall(
                            info = info,
                            onBeforeLaunchInstaller = { isExternalFlowActive = true }
                        )
                    }
                },
                onOpenPermissionSettings = {
                    updateManager.openInstallPermissionSettings(
                        onBeforeLaunch = { isExternalFlowActive = true }
                    )
                },
                onInstallNow = { apkFile ->
                    isExternalFlowActive = true
                    updateManager.launchInstaller(apkFile)
                },
                onRetryCheck = {
                    scope.launch { updateManager.checkForUpdates(silent = false) }
                },
                onDismiss = { updateManager.dismiss() }
            )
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
    currentVersionName: String,
    onCheckForUpdates: () -> Unit,
    onProfileReadyChanged: (Boolean) -> Unit,
    onUserInteraction: () -> Unit,
    onPauseIdleLock: (Boolean) -> Unit,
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
                            onOpenChat = { chatId ->
                                onUserInteraction()
                                route = VaultRoute.Chat(chatId)
                            },
                            onOpenSettings = {
                                onUserInteraction()
                                route = VaultRoute.Settings
                            },
                            onLockToCalculator = onLockToCalculator,
                            onUserInteraction = onUserInteraction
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
                            onBack = {
                                onUserInteraction()
                                route = VaultRoute.Inbox
                            },
                            onLockToCalculator = onLockToCalculator,
                            onUserInteraction = onUserInteraction,
                            onPauseIdleLock = onPauseIdleLock
                        )
                    }

                    is VaultRoute.Settings -> {
                        BackHandler { route = VaultRoute.Inbox }
                        SettingsScreen(
                            profile = profile,
                            settings = settings,
                            repository = repository,
                            preferences = preferences,
                            currentVersionName = currentVersionName,
                            onCheckForUpdates = onCheckForUpdates,
                            onBack = {
                                onUserInteraction()
                                route = VaultRoute.Inbox
                            },
                            onLockToCalculator = onLockToCalculator,
                            onSignedOut = onSignedOut
                        )
                    }
                }
            }
        }
    }
}
