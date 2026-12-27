package com.example.ui.inbox

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.crypto.E2eeManager
import com.example.data.crypto.E2eeVaultState
import com.example.data.model.ChatThread
import com.example.data.model.FriendRequest
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.UserAvatar
import com.example.ui.components.VaultEmptyState
import com.example.ui.components.VaultErrorBanner
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.LocalVaultPalette
import com.example.ui.theme.SpaceGroteskFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    currentUserId: String,
    myProfile: UserProfile,
    viewModel: InboxViewModel,
    e2eeManager: E2eeManager? = null,
    onOpenChat: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onLockToCalculator: () -> Unit,
    onUserInteraction: () -> Unit = {}
) {
    val palette = LocalVaultPalette.current
    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val requestsState by viewModel.requestsState.collectAsStateWithLifecycle()
    val discoveryState by viewModel.discoveryState.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Messages, 1 = Requests
    var showDiscoverySheet by remember { mutableStateOf(false) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var inboxFilterQuery by remember { mutableStateOf("") }

    LaunchedEffect(feedback) {
        feedback?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val chats = (chatsState as? UiState.Success)?.data.orEmpty()
    val allRequests = (requestsState as? UiState.Success)?.data.orEmpty()
    val e2eeState = e2eeManager?.state?.collectAsStateWithLifecycle()?.value
    var keyCacheTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(chats, e2eeState) {
        if (e2eeManager != null && e2eeState is E2eeVaultState.Ready) {
            chats.forEach { chat ->
                val otherUid = chat.otherUid(currentUserId)
                e2eeManager.fetchPartnerPublicKey(otherUid)
            }
            keyCacheTick++
        }
    }

    val incomingPending = remember(allRequests, currentUserId) {
        allRequests.filter { it.toUid == currentUserId && it.status == "pending" }
    }
    val filteredChats = remember(chats, inboxFilterQuery, currentUserId) {
        val q = inboxFilterQuery.trim().lowercase()
        if (q.isEmpty()) chats
        else chats.filter {
            it.otherName(currentUserId).lowercase().contains(q) ||
                it.otherUsername(currentUserId).lowercase().contains(q) ||
                it.lastMessageText.lowercase().contains(q)
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        containerColor = palette.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 32.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = palette.primary,
                    contentColor = palette.onPrimary,
                    shape = RoundedCornerShape(50),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .height(52.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable { onLockToCalculator() }
                        .testTag("inbox_large_lock_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Lock back to calculator",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Lock",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }

                FloatingActionButton(
                    onClick = {
                        onUserInteraction()
                        viewModel.loadSuggestedUsers()
                        showDiscoverySheet = true
                    },
                    containerColor = palette.primary,
                    contentColor = palette.onPrimary,
                    shape = CircleShape,
                    modifier = Modifier.testTag("inbox_new_chat_fab")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PersonSearch,
                        contentDescription = "Find friends by username"
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Top Header (Instagram-DM-style)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 8.dp, top = 10.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "@${myProfile.username}",
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = SpaceGroteskFamily,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(palette.online)
                        )
                    }
                    Text(
                        text = myProfile.displayName,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }

                IconButton(
                    onClick = {
                        viewModel.loadSuggestedUsers()
                        showDiscoverySheet = true
                    },
                    modifier = Modifier.testTag("inbox_search_friends_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GroupAdd,
                        contentDescription = "Find friends",
                        tint = palette.textPrimary
                    )
                }

                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("inbox_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings and themes",
                        tint = palette.textPrimary
                    )
                }

                IconButton(
                    onClick = onLockToCalculator,
                    modifier = Modifier.testTag("inbox_panic_lock_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Calculate,
                        contentDescription = "Lock back to calculator",
                        tint = palette.primary
                    )
                }
            }

            // Quick inbox filter bar
            OutlinedTextField(
                value = inboxFilterQuery,
                onValueChange = {
                    onUserInteraction()
                    inboxFilterQuery = it
                },
                placeholder = { Text("Search chats or @username...", color = palette.textSecondary) },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.textSecondary)
                },
                trailingIcon = {
                    if (inboxFilterQuery.isNotEmpty()) {
                        IconButton(onClick = { inboxFilterQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = palette.textSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = palette.surfaceElevated,
                    unfocusedContainerColor = palette.surface,
                    focusedBorderColor = palette.primary.copy(alpha = 0.6f),
                    unfocusedBorderColor = palette.border,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary,
                    cursorColor = palette.primary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("inbox_filter_input")
            )

            // Active / Mood Notes Strip (Instagram Notes style)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "my_note") {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(72.dp)
                            .clickable { showNoteDialog = true }
                            .testTag("inbox_my_note_item")
                    ) {
                        Box(contentAlignment = Alignment.TopCenter) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Surface(
                                    color = palette.surfaceElevated,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, palette.border)
                                ) {
                                    Text(
                                        text = myProfile.statusNote.ifBlank { "Note..." },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (myProfile.statusNote.isBlank()) palette.textSecondary else palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Box {
                                    UserAvatar(
                                        displayName = myProfile.displayName,
                                        colorIndex = myProfile.avatarColorIndex,
                                        size = 54.dp,
                                        ringBorderColor = palette.primary.copy(alpha = 0.6f)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(palette.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = "Edit note",
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Your note",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            maxLines = 1
                        )
                    }
                }

                items(chats.take(10), key = { "strip_${it.id}" }) { chat ->
                    val name = chat.otherName(currentUserId)
                    val colorIdx = chat.otherColorIndex(currentUserId)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(68.dp)
                            .clickable { onOpenChat(chat.id) }
                    ) {
                        Spacer(modifier = Modifier.height(22.dp))
                        UserAvatar(
                            displayName = name,
                            colorIndex = colorIdx,
                            size = 54.dp,
                            showOnlineDot = true,
                            isOnline = chat.otherUid(currentUserId) in chat.typingUids,
                            ringBorderColor = if (chat.vanishMode) palette.secondary else null
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = name.substringBefore(" "),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Messages / Requests Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                InboxTabPill(
                    title = "Messages",
                    count = chats.count { it.unreadCountFor(currentUserId) > 0 },
                    selected = selectedTab == 0,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("inbox_tab_messages")
                ) { selectedTab = 0 }

                InboxTabPill(
                    title = "Requests",
                    count = incomingPending.size,
                    selected = selectedTab == 1,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("inbox_tab_requests")
                ) { selectedTab = 1 }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Main content list
            if (selectedTab == 0) {
                when (val s = chatsState) {
                    is UiState.Loading -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = palette.primary)
                        }
                    }
                    is UiState.Error -> {
                        VaultErrorBanner(message = s.message)
                    }
                    is UiState.Success -> {
                        if (filteredChats.isEmpty()) {
                            VaultEmptyState(
                                icon = Icons.Rounded.ChatBubbleOutline,
                                title = if (inboxFilterQuery.isNotBlank()) "No matching chats" else "No conversations yet",
                                subtitle = "Search your partner's @username to send a request and start chatting privately.",
                                actionLabel = "Find Friends",
                                onAction = {
                                    viewModel.loadSuggestedUsers()
                                    showDiscoverySheet = true
                                }
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(bottom = 88.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(
                                    items = filteredChats,
                                    key = { it.id },
                                    contentType = { "chat_row" }
                                ) { chat ->
                                    val previewText = remember(chat.id, chat.lastMessageText, keyCacheTick, e2eeState) {
                                        if (e2eeManager != null) {
                                            e2eeManager.decryptTextForDisplay(
                                                chatId = chat.id,
                                                partnerUid = chat.otherUid(currentUserId),
                                                rawText = chat.lastMessageText
                                            )
                                        } else {
                                            chat.lastMessageText
                                        }
                                    }
                                    ChatRowItem(
                                        chat = chat,
                                        myUid = currentUserId,
                                        decryptedPreview = previewText,
                                        onClick = { onOpenChat(chat.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                when (val r = requestsState) {
                    is UiState.Loading -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = palette.primary)
                        }
                    }
                    is UiState.Error -> {
                        VaultErrorBanner(message = r.message)
                    }
                    is UiState.Success -> {
                        val outgoingPending = allRequests.filter {
                            it.fromUid == currentUserId && it.status == "pending"
                        }
                        if (incomingPending.isEmpty() && outgoingPending.isEmpty()) {
                            VaultEmptyState(
                                icon = Icons.Rounded.AutoAwesome,
                                title = "No pending requests",
                                subtitle = "When someone sends you a message request by @username, it will appear right here."
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (incomingPending.isNotEmpty()) {
                                    item {
                                        Text(
                                            text = "Incoming Requests",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = palette.textSecondary,
                                            modifier = Modifier.padding(vertical = 4.dp)
                                        )
                                    }
                                    items(
                                        items = incomingPending,
                                        key = { it.id },
                                        contentType = { "incoming_req" }
                                    ) { req ->
                                        IncomingRequestCard(
                                            request = req,
                                            onAccept = {
                                                viewModel.respondToRequest(req, true) { chatId ->
                                                    onOpenChat(chatId)
                                                }
                                            },
                                            onDecline = {
                                                viewModel.respondToRequest(req, false) {}
                                            }
                                        )
                                    }
                                }
                                if (outgoingPending.isNotEmpty()) {
                                    item {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "Sent Requests",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = palette.textSecondary,
                                            modifier = Modifier.padding(vertical = 4.dp)
                                        )
                                    }
                                    items(
                                        items = outgoingPending,
                                        key = { it.id },
                                        contentType = { "outgoing_req" }
                                    ) { req ->
                                        Surface(
                                            color = palette.surface,
                                            shape = RoundedCornerShape(16.dp),
                                            border = BorderStroke(1.dp, palette.border)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(14.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                UserAvatar(
                                                    displayName = req.toDisplayName,
                                                    colorIndex = req.toAvatarColorIndex,
                                                    size = 44.dp
                                                )
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = req.toDisplayName,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = palette.textPrimary
                                                    )
                                                    Text(
                                                        text = "@${req.toUsername}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = palette.textSecondary
                                                    )
                                                }
                                                Surface(
                                                    color = palette.surfaceElevated,
                                                    shape = RoundedCornerShape(50)
                                                ) {
                                                    Text(
                                                        text = "Pending",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = palette.textSecondary,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Status Note Dialog
    if (showNoteDialog) {
        var noteText by remember(myProfile.statusNote) { mutableStateOf(myProfile.statusNote) }
        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            containerColor = palette.surface,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text("Share a Note") },
            text = {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = {
                        onUserInteraction()
                        noteText = it.take(60)
                    },
                    placeholder = { Text("What's on your mind?") },
                    singleLine = true,
                    supportingText = { Text("${noteText.length}/60") },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUserInteraction()
                        viewModel.updateStatusNote(noteText)
                        showNoteDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = {
                    onUserInteraction()
                    showNoteDialog = false
                }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }

    // Find Friends by @username Sheet
    if (showDiscoverySheet) {
        ModalBottomSheet(
            onDismissRequest = {
                onUserInteraction()
                showDiscoverySheet = false
            },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = palette.surface,
            contentColor = palette.textPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent(PointerEventPass.Initial)
                                onUserInteraction()
                            }
                        }
                    }
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = "Find Friends",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Search by exact or starting @username",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = discoveryState.query,
                    onValueChange = {
                        onUserInteraction()
                        viewModel.onDiscoveryQueryChange(it)
                    },
                    placeholder = { Text("Type @username...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.primary,
                        unfocusedBorderColor = palette.border,
                        focusedContainerColor = palette.surfaceElevated,
                        unfocusedContainerColor = palette.surfaceElevated,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("discover_username_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                discoveryState.error?.let { err ->
                    VaultErrorBanner(message = err)
                }

                if (discoveryState.isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = palette.primary, modifier = Modifier.size(28.dp))
                    }
                } else if (discoveryState.results.isEmpty()) {
                    Text(
                        text = if (discoveryState.query.isBlank()) {
                            "No other users have joined yet. Share the app with your partner!"
                        } else {
                            "No users found matching '@${discoveryState.query.removePrefix("@")}'."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(
                            items = discoveryState.results,
                            key = { it.uid },
                            contentType = { "user_row" }
                        ) { user ->
                            val existingChat = chats.firstOrNull { user.uid in it.memberUids }
                            val outgoingReq = allRequests.firstOrNull {
                                it.fromUid == currentUserId && it.toUid == user.uid
                            }
                            val incomingReq = allRequests.firstOrNull {
                                it.fromUid == user.uid && it.toUid == currentUserId
                            }

                            Surface(
                                color = palette.surfaceElevated,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, palette.border)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    UserAvatar(
                                        displayName = user.displayName,
                                        colorIndex = user.avatarColorIndex,
                                        size = 46.dp,
                                        showOnlineDot = user.showActivityStatus,
                                        isOnline = user.online
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = user.displayName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "@${user.username}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.primary
                                        )
                                        if (user.bio.isNotBlank()) {
                                            Text(
                                                text = user.bio,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))

                                    when {
                                        existingChat != null -> {
                                            Button(
                                                onClick = {
                                                    showDiscoverySheet = false
                                                    onOpenChat(existingChat.id)
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                            ) {
                                                Text("Message", fontSize = 13.sp)
                                            }
                                        }
                                        incomingReq != null && incomingReq.status == "pending" -> {
                                            Button(
                                                onClick = {
                                                    viewModel.respondToRequest(incomingReq, true) { chatId ->
                                                        showDiscoverySheet = false
                                                        onOpenChat(chatId)
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                            ) {
                                                Text("Accept", fontSize = 13.sp)
                                            }
                                        }
                                        outgoingReq != null && outgoingReq.status == "accepted" -> {
                                            Button(
                                                onClick = {
                                                    viewModel.openDirectChat(myProfile, user) { chatId ->
                                                        showDiscoverySheet = false
                                                        onOpenChat(chatId)
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                            ) {
                                                Text("Message", fontSize = 13.sp)
                                            }
                                        }
                                        outgoingReq != null && outgoingReq.status == "pending" -> {
                                            OutlinedButton(
                                                onClick = {},
                                                enabled = false,
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                            ) {
                                                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Sent", fontSize = 12.sp)
                                            }
                                        }
                                        else -> {
                                            Button(
                                                onClick = { viewModel.sendFriendRequest(myProfile, user) },
                                                colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                            ) {
                                                Text("Add", fontSize = 13.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InboxTabPill(
    title: String,
    count: Int,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalVaultPalette.current
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = if (selected) palette.primary.copy(alpha = 0.16f) else palette.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) palette.primary else palette.border
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) palette.primary else palette.textSecondary
            )
            if (count > 0) {
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(palette.primary)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = count.toString(),
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatRowItem(
    chat: ChatThread,
    myUid: String,
    decryptedPreview: String = chat.lastMessageText,
    onClick: () -> Unit
) {
    val palette = LocalVaultPalette.current
    val otherUid = chat.otherUid(myUid)
    val otherName = chat.otherName(myUid)
    val otherColor = chat.otherColorIndex(myUid)
    val unread = chat.unreadCountFor(myUid)
    val isPinned = myUid in chat.pinnedBy
    val isMuted = myUid in chat.mutedBy
    val isOtherTyping = otherUid in chat.typingUids

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        UserAvatar(
            displayName = otherName,
            colorIndex = otherColor,
            size = 54.dp,
            ringBorderColor = if (chat.vanishMode) palette.secondary else null
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = otherName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (unread > 0) FontWeight.Bold else FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isPinned) {
                    Spacer(modifier = Modifier.width(5.dp))
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = "Pinned",
                        tint = palette.primary,
                        modifier = Modifier.size(14.dp)
                    )
                }
                if (isMuted) {
                    Spacer(modifier = Modifier.width(5.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = "Muted",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                }
                if (chat.vanishMode) {
                    Spacer(modifier = Modifier.width(5.dp))
                    Icon(
                        imageVector = Icons.Rounded.VisibilityOff,
                        contentDescription = "Vanish mode",
                        tint = palette.secondary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isOtherTyping) {
                    Text(
                        text = "typing...",
                        style = MaterialTheme.typography.bodySmall,
                        fontStyle = FontStyle.Italic,
                        color = palette.primary
                    )
                } else {
                    if (chat.lastMessageType == "image") {
                        Icon(
                            imageVector = Icons.Rounded.Image,
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    val prefix = if (chat.lastMessageSenderUid == myUid && chat.lastMessageType != "system") "You: " else ""
                    Text(
                        text = "$prefix${decryptedPreview.ifBlank { "Say hi!" }}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (unread > 0) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (unread > 0) palette.textPrimary else palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = formatRelativeTime(chat.lastMessageAt ?: chat.updatedAt),
                style = MaterialTheme.typography.labelSmall,
                color = if (unread > 0) palette.primary else palette.textSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            if (unread > 0) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(palette.sentBubbleStart, palette.sentBubbleEnd)))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (unread > 99) "99+" else unread.toString(),
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun IncomingRequestCard(
    request: FriendRequest,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val palette = LocalVaultPalette.current
    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, palette.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(
                displayName = request.fromDisplayName,
                colorIndex = request.fromAvatarColorIndex,
                size = 48.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = request.fromDisplayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
                Text(
                    text = "@${request.fromUsername}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.primary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onAccept,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text("Accept", fontSize = 13.sp)
                    }
                    OutlinedButton(
                        onClick = onDecline,
                        border = BorderStroke(1.dp, palette.border),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text("Decline", color = palette.textSecondary, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}
