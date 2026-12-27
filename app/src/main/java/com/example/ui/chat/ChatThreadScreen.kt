package com.example.ui.chat

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SentimentSatisfiedAlt
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.media.ImageCompressor
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.ReactionOptions
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.UserAvatar
import com.example.ui.components.VaultErrorBanner
import com.example.ui.components.formatLastSeen
import com.example.ui.components.formatMessageClock
import com.example.ui.crypto.E2eeSafetyDialog
import com.example.ui.theme.LocalVaultPalette
import com.example.ui.theme.VanishAccent
import com.example.ui.theme.VanishBackground
import com.example.ui.theme.VanishBorder
import com.example.ui.theme.VanishSurface
import com.example.ui.theme.VanishTextPrimary
import com.example.ui.theme.VanishTextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatThreadScreen(
    currentUserId: String,
    myProfile: UserProfile,
    viewModel: ChatThreadViewModel,
    onBack: () -> Unit,
    onLockToCalculator: () -> Unit,
    onUserInteraction: () -> Unit = {},
    onPauseIdleLock: (Boolean) -> Unit = {}
) {
    val palette = LocalVaultPalette.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val clipboard = LocalClipboardManager.current

    val chatState by viewModel.chatState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val otherUser by viewModel.otherUserState.collectAsStateWithLifecycle()
    val replyingTo by viewModel.replyingTo.collectAsStateWithLifecycle()
    val editingMessage by viewModel.editingMessage.collectAsStateWithLifecycle()
    val isSendingPhoto by viewModel.isSendingPhoto.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val isE2eeReady by viewModel.isE2eeReadyForSend.collectAsStateWithLifecycle()
    val safetyFingerprint by viewModel.safetyFingerprint.collectAsStateWithLifecycle()

    val chat = (chatState as? UiState.Success)?.data
    val allMessages = (messagesState as? UiState.Success)?.data.orEmpty()
    val isVanish = chat?.vanishMode == true

    val bgColor = if (isVanish) VanishBackground else palette.background
    val headerBg = if (isVanish) VanishSurface else palette.surface
    val textMain = if (isVanish) VanishTextPrimary else palette.textPrimary
    val textSub = if (isVanish) VanishTextSecondary else palette.textSecondary
    val dividerColor = if (isVanish) VanishBorder else palette.border

    var composerText by remember { mutableStateOf("") }
    var showMenu by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showEmojiStrip by remember { mutableStateOf(false) }
    var showSafetyDialog by remember { mutableStateOf(false) }
    var selectedMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var lightboxBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var showHeartBurstForId by remember { mutableStateOf<String?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        onPauseIdleLock(false)
        onUserInteraction()
        if (uri != null && chat != null) {
            viewModel.sendPickedPhoto(context, chat, uri, composerText, myProfile.displayName)
            composerText = ""
        }
    }

    LaunchedEffect(editingMessage) {
        editingMessage?.let { msg ->
            composerText = msg.text
        }
    }

    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearFeedback()
        }
    }

    LaunchedEffect(chat?.id, allMessages.size) {
        if (chat != null) {
            viewModel.markRead(chat)
        }
    }

    DisposableEffect(chat?.id) {
        onDispose {
            viewModel.stopTyping(chat)
        }
    }

    val clearedCutoff = chat?.clearedAt?.get(currentUserId)?.toDate()?.time ?: 0L
    val visibleMessages = remember(allMessages, clearedCutoff, searchQuery) {
        val afterClear = allMessages.filter {
            val t = it.createdAt?.toDate()?.time ?: Long.MAX_VALUE
            t >= clearedCutoff
        }
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) afterClear
        else afterClear.filter { it.text.lowercase().contains(q) && !it.unsent }
    }

    val isNearBottom by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount == 0 || lastVisible >= info.totalItemsCount - 3
        }
    }
    var previousMessageCount by remember(chat?.id) { mutableIntStateOf(0) }

    LaunchedEffect(visibleMessages.size, chat?.id) {
        val count = visibleMessages.size
        if (count > 0 && searchQuery.isBlank()) {
            val isInitialLoad = previousMessageCount == 0
            val lastIsMine = visibleMessages.lastOrNull()?.senderUid == currentUserId
            if (isInitialLoad) {
                listState.scrollToItem(visibleMessages.lastIndex)
            } else if (count > previousMessageCount && (isNearBottom || lastIsMine)) {
                listState.animateScrollToItem(visibleMessages.lastIndex)
            }
        }
        previousMessageCount = count
    }

    val otherUid = chat?.otherUid(currentUserId).orEmpty()
    val otherName = otherUser?.displayName ?: chat?.otherName(currentUserId) ?: "Chat"
    val otherColor = otherUser?.avatarColorIndex ?: chat?.otherColorIndex(currentUserId) ?: 0
    val isOtherTyping = chat != null && otherUid in chat.typingUids
    val isBlockedByMe = chat != null && currentUserId in chat.blockedBy
    val isBlockedByOther = chat != null && otherUid in chat.blockedBy

    val lastMyMessage = remember(visibleMessages, currentUserId) {
        visibleMessages.lastOrNull { it.senderUid == currentUserId && !it.unsent }
    }
    val otherReadAt = chat?.readBy?.get(otherUid)?.toDate()?.time ?: 0L
    val lastMsgTime = lastMyMessage?.createdAt?.toDate()?.time ?: 0L
    val showSeenReceipt = myProfile.showReadReceipts &&
        (otherUser?.showReadReceipts != false) &&
        lastMyMessage != null &&
        lastMsgTime > 0L &&
        otherReadAt >= lastMsgTime

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
        containerColor = bgColor,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Top Chat Header
            Surface(
                color = headerBg,
                tonalElevation = 2.dp
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("chat_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back to messages",
                                tint = textMain
                            )
                        }

                        UserAvatar(
                            displayName = otherName,
                            colorIndex = otherColor,
                            size = 40.dp,
                            showOnlineDot = otherUser?.showActivityStatus != false,
                            isOnline = otherUser?.online == true,
                            ringBorderColor = if (isVanish) VanishAccent else null
                        )

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    onUserInteraction()
                                    showSafetyDialog = true
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = otherName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = textMain,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (isE2eeReady) {
                                    Icon(
                                        imageVector = Icons.Rounded.VerifiedUser,
                                        contentDescription = "End-to-end encrypted",
                                        tint = palette.online,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            Text(
                                text = when {
                                    isOtherTyping -> "typing..."
                                    isVanish -> "Vanish mode on"
                                    else -> formatLastSeen(
                                        online = otherUser?.online == true,
                                        lastSeen = otherUser?.lastSeenAt,
                                        showStatus = otherUser?.showActivityStatus != false
                                    )
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    isOtherTyping -> palette.primary
                                    isVanish -> VanishAccent
                                    otherUser?.online == true -> palette.online
                                    else -> textSub
                                },
                                fontStyle = if (isOtherTyping) FontStyle.Italic else FontStyle.Normal
                            )
                        }

                        IconButton(
                            onClick = {
                                if (chat != null) {
                                    viewModel.toggleVanishMode(chat, allMessages)
                                }
                            },
                            modifier = Modifier.testTag("chat_vanish_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = "Toggle vanish mode",
                                tint = if (isVanish) VanishAccent else textSub
                            )
                        }

                        IconButton(
                            onClick = {
                                showSearchBar = !showSearchBar
                                if (!showSearchBar) searchQuery = ""
                            },
                            modifier = Modifier.testTag("chat_search_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search in chat",
                                tint = if (showSearchBar) palette.primary else textSub
                            )
                        }

                        Surface(
                            color = palette.primary,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onLockToCalculator()
                                }
                                .testTag("chat_instant_lock_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = "Lock to calculator",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Lock",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }

                        Box {
                            IconButton(
                                onClick = {
                                    onUserInteraction()
                                    showMenu = true
                                },
                                modifier = Modifier.testTag("chat_more_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Chat options",
                                    tint = textMain
                                )
                            }
                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false },
                                containerColor = palette.surface
                            ) {
                                if (chat != null) {
                                    val isPinned = currentUserId in chat.pinnedBy
                                    val isMuted = currentUserId in chat.mutedBy
                                    DropdownMenuItem(
                                        text = { Text(if (isPinned) "Unpin chat" else "Pin chat", color = palette.textPrimary) },
                                        leadingIcon = { Icon(Icons.Rounded.PushPin, null, tint = palette.textSecondary) },
                                        onClick = { showMenu = false; viewModel.togglePin(chat) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (isMuted) "Unmute" else "Mute", color = palette.textPrimary) },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.VolumeOff, null, tint = palette.textSecondary) },
                                        onClick = { showMenu = false; viewModel.toggleMute(chat) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Clear chat", color = palette.textPrimary) },
                                        leadingIcon = { Icon(Icons.Rounded.DeleteSweep, null, tint = palette.textSecondary) },
                                        onClick = { showMenu = false; viewModel.clearChatForMe(chat) }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (isBlockedByMe) "Unblock user" else "Block user",
                                                color = palette.error
                                            )
                                        },
                                        leadingIcon = { Icon(Icons.Rounded.Block, null, tint = palette.error) },
                                        onClick = { showMenu = false; viewModel.toggleBlock(chat) }
                                    )
                                }
                                HorizontalDivider(color = palette.border)
                                DropdownMenuItem(
                                    text = { Text("Lock to calculator", color = palette.primary) },
                                    leadingIcon = { Icon(Icons.Rounded.Calculate, null, tint = palette.primary) },
                                    onClick = { showMenu = false; onLockToCalculator() }
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = showSearchBar) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = {
                                onUserInteraction()
                                searchQuery = it
                            },
                            placeholder = { Text("Search messages...", color = textSub) },
                            singleLine = true,
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Rounded.Close, "Clear", tint = textSub)
                                    }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }

                    HorizontalDivider(color = dividerColor)
                }
            }

            // Vanish mode banner
            AnimatedVisibility(visible = isVanish) {
                Surface(
                    color = VanishSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VisibilityOff,
                            contentDescription = null,
                            tint = VanishAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Vanish Mode • Messages disappear when turned off",
                            style = MaterialTheme.typography.labelSmall,
                            color = VanishTextSecondary
                        )
                    }
                }
            }

            // Message list area
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (val ms = messagesState) {
                    is UiState.Loading -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = palette.primary)
                        }
                    }
                    is UiState.Error -> {
                        VaultErrorBanner(message = ms.message, modifier = Modifier.align(Alignment.TopCenter))
                    }
                    is UiState.Success -> {
                        if (visibleMessages.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                UserAvatar(displayName = otherName, colorIndex = otherColor, size = 72.dp)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = otherName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = textMain
                                )
                                if (chat != null && chat.otherUsername(currentUserId).isNotBlank()) {
                                    Text(
                                        text = "@${chat.otherUsername(currentUserId)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.primary
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = if (isVanish) {
                                        "Send a vanish message — it clears once Vanish Mode is switched off."
                                    } else {
                                        "Double-tap any message to heart it, or long-press to react & reply."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = textSub
                                )
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(
                                    items = visibleMessages,
                                    key = { it.id },
                                    contentType = { if (it.unsent) "unsent" else it.messageType }
                                ) { msg ->
                                    val isMine = msg.senderUid == currentUserId
                                    val showHeart = showHeartBurstForId == msg.id
                                    MessageBubbleRow(
                                        message = msg,
                                        isMine = isMine,
                                        isVanishThread = isVanish,
                                        showHeartBurst = showHeart,
                                        onDoubleTapHeart = {
                                            if (chat != null && !msg.unsent) {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                viewModel.toggleReaction(chat, msg, "❤️")
                                                showHeartBurstForId = msg.id
                                            }
                                        },
                                        onLongPress = {
                                            if (!msg.unsent) {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                selectedMessage = msg
                                            }
                                        },
                                        onImageClick = { bmp -> lightboxBitmap = bmp }
                                    )
                                }

                                if (isOtherTyping) {
                                    item(key = "typing_indicator") {
                                        Row(
                                            modifier = Modifier.padding(start = 6.dp, top = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                color = if (isVanish) VanishSurface else palette.receivedBubble,
                                                shape = RoundedCornerShape(18.dp),
                                                border = if (isVanish) BorderStroke(1.dp, VanishBorder) else null
                                            ) {
                                                Text(
                                                    text = "• • •",
                                                    color = textSub,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                if (showSeenReceipt) {
                                    item(key = "seen_receipt") {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(end = 6.dp, top = 2.dp),
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            Text(
                                                text = "Seen",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = textSub
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            LaunchedEffect(showHeartBurstForId) {
                if (showHeartBurstForId != null) {
                    delay(750L)
                    showHeartBurstForId = null
                }
            }

            // Reply / Edit preview banner
            AnimatedVisibility(visible = replyingTo != null || editingMessage != null) {
                Surface(
                    color = headerBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(34.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(palette.primary)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (editingMessage != null) {
                                    "Editing message"
                                } else {
                                    val sender = if (replyingTo?.senderUid == currentUserId) "yourself" else otherName
                                    "Replying to $sender"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = (editingMessage?.text ?: replyingTo?.let {
                                    if (it.messageType == "image" && it.text.isBlank()) "Photo" else it.text
                                }).orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = textSub,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = {
                                viewModel.cancelComposeMode()
                                if (editingMessage != null) composerText = ""
                            }
                        ) {
                            Icon(Icons.Rounded.Close, "Cancel", tint = textSub)
                        }
                    }
                }
            }

            // Quick emoji strip
            AnimatedVisibility(visible = showEmojiStrip) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(headerBg)
                ) {
                    items(ReactionOptions.composerEmojis) { emoji ->
                        Surface(
                            color = if (isVanish) VanishBackground else palette.surfaceElevated,
                            shape = CircleShape,
                            modifier = Modifier
                                .size(48.dp)
                                .clickable {
                                    composerText += emoji
                                    viewModel.onComposerTextChanged(chat, composerText)
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = emoji, fontSize = 22.sp)
                            }
                        }
                    }
                }
            }

            // Composer Bar
            Surface(
                color = headerBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                if (isBlockedByMe || isBlockedByOther) {
                    Text(
                        text = if (isBlockedByMe) "You blocked this user. Unblock from options to chat."
                        else "You cannot send messages in this conversation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = textSub,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp)
                    )
                } else if (!isE2eeReady && chat != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Waiting for @${chat.otherUsername(currentUserId).ifBlank { otherName }} to update app & set up encryption before sending messages.",
                            style = MaterialTheme.typography.bodySmall,
                            color = textSub
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        IconButton(
                            onClick = {
                                onPauseIdleLock(true)
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isSendingPhoto && chat != null,
                            modifier = Modifier.testTag("chat_pick_photo_button")
                        ) {
                            if (isSendingPhoto) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = palette.primary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Image,
                                    contentDescription = "Send photo",
                                    tint = palette.primary
                                )
                            }
                        }

                        IconButton(
                            onClick = { showEmojiStrip = !showEmojiStrip },
                            modifier = Modifier.testTag("chat_emoji_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SentimentSatisfiedAlt,
                                contentDescription = "Toggle emojis",
                                tint = if (showEmojiStrip) palette.primary else textSub
                            )
                        }

                        OutlinedTextField(
                            value = composerText,
                            onValueChange = {
                                onUserInteraction()
                                composerText = it.take(2000)
                                viewModel.onComposerTextChanged(chat, composerText)
                            },
                            placeholder = {
                                Text(
                                    text = if (isVanish) "Vanish message..." else "Message...",
                                    color = textSub
                                )
                            },
                            maxLines = 4,
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = if (isVanish) VanishBackground else palette.surfaceElevated,
                                unfocusedContainerColor = if (isVanish) VanishBackground else palette.surfaceElevated,
                                focusedBorderColor = if (isVanish) VanishAccent else palette.primary.copy(alpha = 0.6f),
                                unfocusedBorderColor = dividerColor,
                                focusedTextColor = textMain,
                                unfocusedTextColor = textMain,
                                cursorColor = palette.primary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_composer_input")
                        )

                        Spacer(modifier = Modifier.width(6.dp))

                        val canSend = composerText.isNotBlank() && chat != null
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (canSend) {
                                        Brush.linearGradient(listOf(palette.sentBubbleStart, palette.sentBubbleEnd))
                                    } else {
                                        Brush.linearGradient(listOf(dividerColor, dividerColor))
                                    }
                                )
                                .clickable(enabled = canSend) {
                                    if (chat != null) {
                                        viewModel.sendTextOrEdit(chat, composerText, myProfile.displayName)
                                        composerText = ""
                                        showEmojiStrip = false
                                    }
                                }
                                .testTag("chat_send_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send message",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // Long-press Message Action Sheet
    selectedMessage?.let { msg ->
        val isMine = msg.senderUid == currentUserId
        ModalBottomSheet(
            onDismissRequest = { selectedMessage = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = palette.surface,
            contentColor = palette.textPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                // Quick Emoji Reaction Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ReactionOptions.quickEmojis.forEach { emoji ->
                        val active = msg.reactions[currentUserId] == emoji
                        Surface(
                            color = if (active) palette.primary.copy(alpha = 0.24f) else palette.surfaceElevated,
                            shape = CircleShape,
                            modifier = Modifier
                                .size(48.dp)
                                .clickable {
                                    if (chat != null) {
                                        viewModel.toggleReaction(chat, msg, emoji)
                                    }
                                    selectedMessage = null
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = emoji, fontSize = 23.sp)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = palette.border)
                Spacer(modifier = Modifier.height(6.dp))

                ActionSheetRow(Icons.AutoMirrored.Rounded.Reply, "Reply", palette.textPrimary) {
                    viewModel.startReply(msg)
                    selectedMessage = null
                }

                if (msg.text.isNotBlank()) {
                    ActionSheetRow(Icons.Rounded.ContentCopy, "Copy text", palette.textPrimary) {
                        clipboard.setText(AnnotatedString(msg.text))
                        selectedMessage = null
                    }
                }

                if (isMine && msg.messageType == "text") {
                    ActionSheetRow(Icons.Rounded.Edit, "Edit message", palette.textPrimary) {
                        viewModel.startEdit(msg)
                        selectedMessage = null
                    }
                }

                if (isMine) {
                    ActionSheetRow(Icons.Rounded.DeleteOutline, "Unsend for everyone", palette.error) {
                        viewModel.unsendMessage(msg)
                        selectedMessage = null
                    }
                }
            }
        }
    }

    if (showSafetyDialog) {
        E2eeSafetyDialog(
            partnerName = otherName,
            safetyCode = safetyFingerprint,
            onRotatePassphrase = null,
            onDismiss = { showSafetyDialog = false }
        )
    }

    // Full-screen photo lightbox viewer
    lightboxBitmap?.let { bmp ->
        Dialog(
            onDismissRequest = { lightboxBitmap = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.94f))
                    .clickable { lightboxBitmap = null },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = bmp,
                    contentDescription = "Full photo preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                )
                IconButton(
                    onClick = { lightboxBitmap = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(24.dp)
                ) {
                    Icon(Icons.Rounded.Close, "Close preview", tint = Color.White, modifier = Modifier.size(28.dp))
                }
            }
        }
    }
}

@Composable
private fun ActionSheetRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = tint)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubbleRow(
    message: ChatMessage,
    isMine: Boolean,
    isVanishThread: Boolean,
    showHeartBurst: Boolean,
    onDoubleTapHeart: () -> Unit,
    onLongPress: () -> Unit,
    onImageClick: (ImageBitmap) -> Unit
) {
    val palette = LocalVaultPalette.current
    val imageBitmap by produceState<ImageBitmap?>(
        initialValue = ImageCompressor.peekDecodedBitmap(message.imageBase64),
        key1 = message.imageBase64
    ) {
        if (value == null && !message.imageBase64.isNullOrBlank()) {
            value = withContext(Dispatchers.Default) {
                ImageCompressor.decodeBase64ToImageBitmap(message.imageBase64)
            }
        }
    }

    val bubbleShape = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomStart = if (isMine) 20.dp else 6.dp,
        bottomEnd = if (isMine) 6.dp else 20.dp
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 290.dp)
                .clip(bubbleShape)
                .pointerInput(message.id) {
                    detectTapGestures(
                        onDoubleTap = { onDoubleTapHeart() },
                        onLongPress = { onLongPress() }
                    )
                }
                .then(
                    when {
                        message.unsent -> Modifier.background(
                            color = Color.Transparent
                        )
                        isMine && isVanishThread -> Modifier.background(
                            Brush.linearGradient(listOf(Color(0xFF5D53B8), Color(0xFF3E3B82)))
                        )
                        isMine -> Modifier.background(
                            Brush.linearGradient(listOf(palette.sentBubbleStart, palette.sentBubbleEnd))
                        )
                        isVanishThread -> Modifier.background(VanishSurface)
                        else -> Modifier.background(palette.receivedBubble)
                    }
                )
        ) {
            if (message.unsent) {
                Surface(
                    shape = bubbleShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, if (isVanishThread) VanishBorder else palette.border)
                ) {
                    Text(
                        text = "Message unsent",
                        style = MaterialTheme.typography.bodySmall,
                        fontStyle = FontStyle.Italic,
                        color = if (isVanishThread) VanishTextSecondary else palette.textSecondary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                }
            } else {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                    // Quoted Reply Block
                    if (!message.replyToText.isNullOrBlank()) {
                        Surface(
                            color = Color.Black.copy(alpha = if (isMine) 0.22f else 0.12f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                                Box(
                                    modifier = Modifier
                                        .width(2.5.dp)
                                        .height(26.dp)
                                        .background(if (isMine) Color.White else palette.primary)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column {
                                    Text(
                                        text = message.replyToSenderName.orEmpty().ifBlank { "Reply" },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isMine) Color.White else palette.primary,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = message.replyToText.orEmpty(),
                                        fontSize = 12.sp,
                                        color = if (isMine) Color.White.copy(alpha = 0.85f) else palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Compressed Photo Attachment
                    val decodedBmp = imageBitmap
                    if (decodedBmp != null) {
                        Image(
                            bitmap = decodedBmp,
                            contentDescription = "Shared photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 230.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .combinedClickable(
                                    onClick = { onImageClick(decodedBmp) },
                                    onLongClick = { onLongPress() }
                                )
                        )
                        if (message.text.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    } else if (!message.imageBase64.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.Black.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = if (isMine) Color.White else palette.primary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        if (message.text.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }

                    if (message.text.isNotBlank()) {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = when {
                                isMine -> Color.White
                                isVanishThread -> VanishTextPrimary
                                else -> palette.textPrimary
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(3.dp))

                    Row(
                        modifier = Modifier.align(Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (message.vanish) {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = "Vanish",
                                tint = if (isMine) Color.White.copy(alpha = 0.7f) else VanishAccent,
                                modifier = Modifier.size(11.dp)
                            )
                        }
                        if (message.edited) {
                            Text(
                                text = "Edited",
                                fontSize = 10.sp,
                                color = if (isMine) Color.White.copy(alpha = 0.72f) else palette.textSecondary
                            )
                        }
                        Text(
                            text = formatMessageClock(message.createdAt),
                            fontSize = 10.sp,
                            color = if (isMine) Color.White.copy(alpha = 0.76f) else palette.textSecondary
                        )
                    }
                }
            }

            // Double-tap animated heart burst
            androidx.compose.animation.AnimatedVisibility(
                visible = showHeartBurst,
                enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                exit = scaleOut() + fadeOut(),
                modifier = Modifier.align(Alignment.Center)
            ) {
                val scale by animateFloatAsState(
                    targetValue = if (showHeartBurst) 1.15f else 0.7f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy),
                    label = "heart_scale"
                )
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = Color(0xFFFF3B6B),
                    modifier = Modifier
                        .size(48.dp)
                        .scale(scale)
                )
            }
        }

        // Reaction Pills below bubble
        if (message.reactions.isNotEmpty() && !message.unsent) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(top = 2.dp, start = 6.dp, end = 6.dp)
            ) {
                val grouped = message.reactions.values.groupingBy { it }.eachCount()
                grouped.forEach { (emoji, count) ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isVanishThread) VanishSurface else palette.surfaceElevated,
                        border = BorderStroke(1.dp, if (isVanishThread) VanishBorder else palette.border),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { onLongPress() }
                    ) {
                        Text(
                            text = if (count > 1) "$emoji $count" else emoji,
                            fontSize = 12.sp,
                            color = if (isVanishThread) VanishTextPrimary else palette.textPrimary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}
