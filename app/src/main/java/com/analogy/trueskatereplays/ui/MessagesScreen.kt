package com.analogy.trueskatereplays.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.analogy.trueskatereplays.ChatMessage
import com.analogy.trueskatereplays.sdk.core.trueskate.DirectThread
import com.google.firebase.Timestamp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ChatThread(
    val id: String,
    val title: String,
)

data class ChatFriend(
    val id: String,
    val displayName: String,
    val handle: String,
)

object StubChatFriends {
    val all = listOf(
        ChatFriend("friend-1", "SkateBro", "skatebro"),
        ChatFriend("friend-2", "LineHunter", "linehunter"),
        ChatFriend("friend-3", "GrindGuru", "grindguru"),
        ChatFriend("friend-4", "BoardLab", "boardlab"),
        ChatFriend("friend-5", "TrueSkateMia", "trueskatemia"),
        ChatFriend("friend-6", "CrewChief", "crewchief"),
    )
}

private data class ChatInboxItem(
    val id: String,
    val title: String,
    val preview: String,
    val timestampMillis: Long?,
    val unreadCount: Int,
    val thread: ChatThread,
)

@Composable
fun MessagesScreen(viewModel: TrueSkateReplaysViewModel) {
    val activeThread by viewModel.activeChatThread.collectAsStateWithLifecycle()
    var newChatVisible by rememberSaveable { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(TrueSkateReplaysBlack.Canvas)) {
        val thread = activeThread
        if (thread == null) {
            ChatInboxScreen(viewModel, onNewChat = { newChatVisible = true })
        } else {
            ChatThreadScreen(viewModel, thread)
        }

        if (newChatVisible) {
            NewChatSheet(
                viewModel = viewModel,
                onDismiss = { newChatVisible = false },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun ChatInboxScreen(
    viewModel: TrueSkateReplaysViewModel,
    onNewChat: () -> Unit,
) {
    val threads by viewModel.threads.collectAsStateWithLifecycle()
    val messages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val notice by viewModel.message.collectAsStateWithLifecycle()
    val hiddenChatIds by viewModel.hiddenChatIds.collectAsStateWithLifecycle()
    val inboxItems = remember(threads, messages, hiddenChatIds) {
        buildInboxItems(threads, messages).filterNot { it.id in hiddenChatIds }
    }
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(notice) {
        if (notice != null) {
            delay(2_500)
            viewModel.clearMessage()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(TrueSkateReplaysBlack.Canvas)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(TrueSkateReplaysBlack.Canvas)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Text(
                    "Messages",
                    color = TrueSkateReplaysBlack.TextPrimary,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 88.dp),
            ) {
            items(inboxItems, key = { it.id }) { item ->
                val dismissState = rememberSwipeToDismissBoxState(
                    confirmValueChange = { value ->
                        if (value == SwipeToDismissBoxValue.EndToStart) {
                            pendingDeleteId = item.id
                            false
                        } else {
                            false
                        }
                    },
                )
                SwipeToDismissBox(
                    state = dismissState,
                    enableDismissFromStartToEnd = false,
                    backgroundContent = {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xFFC62828))
                                .padding(horizontal = 20.dp),
                            contentAlignment = Alignment.CenterEnd,
                        ) {
                            Text("Delete", color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                    },
                ) {
                    ChatInboxRow(
                        item = item,
                        onClick = { viewModel.openChatThread(item.thread) },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            pendingDeleteId = item.id
                        },
                    )
                }
            }
        }
        }

        if (notice != null) {
            Text(
                notice.orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = TrueSkateReplaysBlack.TextSecondary,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp, vertical = 84.dp),
            )
        }

        FloatingActionButton(
            onClick = onNewChat,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            containerColor = TrueSkateReplaysBlack.ChatSurface,
            contentColor = TrueSkateReplaysBlack.TextPrimary,
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "New chat",
            )
        }

        if (pendingDeleteId != null) {
            AlertDialog(
                onDismissRequest = { pendingDeleteId = null },
                containerColor = TrueSkateReplaysBlack.ChatSurface,
                title = { Text("Delete chat?", color = TrueSkateReplaysBlack.TextPrimary) },
                text = { Text("Are you sure you want to delete this chat?", color = TrueSkateReplaysBlack.TextSecondary) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val id = pendingDeleteId
                            pendingDeleteId = null
                            if (id != null) viewModel.deleteChatThread(id)
                        },
                    ) {
                        Text("Delete", color = Color(0xFFFF5252))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDeleteId = null }) {
                        Text("Cancel", color = TrueSkateReplaysBlack.TextPrimary)
                    }
                },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatInboxRow(
    item: ChatInboxItem,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(TrueSkateReplaysBlack.ChatSurface)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AvatarBadge(item.title)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                item.title,
                style = MaterialTheme.typography.titleSmall,
                color = TrueSkateReplaysBlack.TextPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                item.preview,
                style = MaterialTheme.typography.bodySmall,
                color = TrueSkateReplaysBlack.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                formatInboxTimestamp(item.timestampMillis),
                style = MaterialTheme.typography.labelSmall,
                color = TrueSkateReplaysBlack.TextTertiary,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.height(6.dp))
            if (item.unreadCount > 0) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .background(TrueSkateReplaysBlack.Accent, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        item.unreadCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = TrueSkateReplaysBlack.Canvas,
                    )
                }
            } else {
                Spacer(modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun AvatarBadge(title: String) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .background(TrueSkateReplaysBlack.ChatBorder, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            initials(title),
            style = MaterialTheme.typography.titleSmall,
            color = TrueSkateReplaysBlack.TextPrimary,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewChatSheet(
    viewModel: TrueSkateReplaysViewModel,
    onDismiss: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val friends = remember(query) {
        val term = query.trim()
        if (term.isBlank()) {
            StubChatFriends.all
        } else {
            StubChatFriends.all.filter { friend ->
                friend.displayName.contains(term, ignoreCase = true) ||
                    friend.handle.contains(term, ignoreCase = true)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = TrueSkateReplaysBlack.ChatSurface,
        contentColor = TrueSkateReplaysBlack.TextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.82f)
                .background(TrueSkateReplaysBlack.ChatSurface)
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(
                "New Chat",
                style = MaterialTheme.typography.titleLarge,
                color = TrueSkateReplaysBlack.TextPrimary,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(12.dp))
            TextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text("Search friends or skaters...", color = TrueSkateReplaysBlack.TextTertiary) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search friends",
                        tint = TrueSkateReplaysBlack.TextTertiary,
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                tint = TrueSkateReplaysBlack.TextSecondary,
                            )
                        }
                    }
                },
                colors = chatFieldColors(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                "Friends",
                style = MaterialTheme.typography.labelLarge,
                color = TrueSkateReplaysBlack.TextPrimary,
            )
            Text(
                "Preview contacts",
                style = MaterialTheme.typography.labelSmall,
                color = TrueSkateReplaysBlack.TextTertiary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(friends, key = { it.id }) { friend ->
                    FriendRow(
                        friend = friend,
                        onClick = {
                            viewModel.startDirectChat(friend)
                            onDismiss()
                        },
                    )
                }
                if (friends.isEmpty()) {
                    item {
                        Text(
                            "No friends match that search.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TrueSkateReplaysBlack.TextTertiary,
                            modifier = Modifier.padding(vertical = 16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FriendRow(
    friend: ChatFriend,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .border(BorderStroke(1.dp, TrueSkateReplaysBlack.ChatBorder), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AvatarBadge(friend.displayName)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                friend.displayName,
                style = MaterialTheme.typography.titleSmall,
                color = TrueSkateReplaysBlack.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "@${friend.handle}",
                style = MaterialTheme.typography.labelSmall,
                color = TrueSkateReplaysBlack.TextTertiary,
                maxLines = 1,
            )
        }
        Text(
            "Chat",
            style = MaterialTheme.typography.labelMedium,
            color = TrueSkateReplaysBlack.Accent,
        )
    }
}

@Composable
private fun ChatThreadScreen(
    viewModel: TrueSkateReplaysViewModel,
    thread: ChatThread,
) {
    val messages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val handle by viewModel.chatHandle.collectAsStateWithLifecycle()
    val mutedUsers by viewModel.mutedUsers.collectAsStateWithLifecycle()
    val uid by viewModel.authUid.collectAsStateWithLifecycle()
    val canSendChat by viewModel.canSendChat.collectAsStateWithLifecycle()
    val notice by viewModel.message.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var draft by rememberSaveable { mutableStateOf("") }
    var handleDraft by rememberSaveable { mutableStateOf(handle) }
    var handleEditing by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(handle) { handleDraft = handle }
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }
    LaunchedEffect(notice) {
        if (notice != null) {
            delay(2_500)
            viewModel.clearMessage()
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(TrueSkateReplaysBlack.Canvas)) {
        Row(
            modifier = Modifier.fillMaxWidth().background(TrueSkateReplaysBlack.Canvas).padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = viewModel::closeChatThread) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to chats",
                    tint = TrueSkateReplaysBlack.TextPrimary,
                )
            }
            Text(
                thread.title,
                style = MaterialTheme.typography.titleLarge,
                color = TrueSkateReplaysBlack.TextPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { handleEditing = !handleEditing }) {
                Text(handle, color = TrueSkateReplaysBlack.Accent, maxLines = 1)
            }
        }

        if (handleEditing) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextField(
                    value = handleDraft,
                    onValueChange = { if (it.length <= 24) handleDraft = it },
                    singleLine = true,
                    colors = chatFieldColors(),
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        viewModel.setChatHandle(handleDraft)
                        handleEditing = false
                    },
                    colors = chatButtonColors(),
                ) {
                    Text("Save", color = TrueSkateReplaysBlack.Canvas)
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(messages, key = { it.id }) { message ->
                ChatMessageCard(
                    message = message,
                    isOwn = message.uid.isNotBlank() && message.uid == uid,
                    isMuted = message.uid.isNotBlank() && message.uid in mutedUsers,
                    onToggleMute = { viewModel.toggleMuteUser(message.uid) },
                )
            }
        }

        if (notice != null) {
            Text(
                notice.orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = TrueSkateReplaysBlack.TextSecondary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(TrueSkateReplaysBlack.Canvas)
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .imePadding(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value = draft,
                onValueChange = { if (it.length <= 280) draft = it },
                enabled = canSendChat && uid != null,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = TrueSkateReplaysBlack.TextPrimary),
                cursorBrush = SolidColor(TrueSkateReplaysBlack.TextPrimary),
                modifier = Modifier.weight(1f).height(44.dp),
                decorationBox = { innerTextField ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(TrueSkateReplaysBlack.ChatSurface, RoundedCornerShape(20.dp))
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (draft.isEmpty()) {
                                Text("Message", color = TrueSkateReplaysBlack.TextTertiary, style = MaterialTheme.typography.bodyMedium)
                            }
                            innerTextField()
                        }
                    }
                },
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = {
                    viewModel.sendChat(draft)
                    draft = ""
                },
                enabled = canSendChat && uid != null && draft.trim().length in 1..280,
                colors = chatButtonColors(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(
                    if (uid == null) "..." else if (canSendChat) "Send" else "Wait",
                    color = TrueSkateReplaysBlack.Canvas,
                )
            }
        }
    }
}

@Composable
private fun ChatMessageCard(
    message: ChatMessage,
    isOwn: Boolean,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (isOwn) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(0.78f),
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isOwn) 16.dp else 4.dp,
                bottomEnd = if (isOwn) 4.dp else 16.dp,
            ),
            colors = CardDefaults.cardColors(
                containerColor = if (isOwn) TrueSkateReplaysBlack.Accent else TrueSkateReplaysBlack.ChatSurface,
                contentColor = if (isOwn) TrueSkateReplaysBlack.Canvas else TrueSkateReplaysBlack.TextPrimary,
            ),
            border = if (isOwn) null else BorderStroke(1.dp, TrueSkateReplaysBlack.ChatBorder),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (!isOwn) {
                    Text(
                        message.username.ifBlank { "Skater" },
                        style = MaterialTheme.typography.labelSmall,
                        color = TrueSkateReplaysBlack.Accent,
                        maxLines = 1,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }
                Text(
                    if (isMuted) "Message from a muted skater." else message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isMuted) TrueSkateReplaysBlack.TextTertiary else if (isOwn) TrueSkateReplaysBlack.Canvas else TrueSkateReplaysBlack.TextPrimary,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    formatTimestamp(message.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isOwn) TrueSkateReplaysBlack.Canvas.copy(alpha = 0.75f) else TrueSkateReplaysBlack.TextTertiary,
                    modifier = Modifier.align(Alignment.End),
                )
                if (!isOwn && message.uid.isNotBlank()) {
                    TextButton(
                        onClick = onToggleMute,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.height(20.dp),
                    ) {
                        Text(
                            if (isMuted) "Unmute" else "Mute",
                            style = MaterialTheme.typography.labelSmall,
                            color = TrueSkateReplaysBlack.TextSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun chatFieldColors() = TextFieldDefaults.colors(
    focusedContainerColor = TrueSkateReplaysBlack.ChatSurface,
    unfocusedContainerColor = TrueSkateReplaysBlack.ChatSurface,
    disabledContainerColor = TrueSkateReplaysBlack.ChatSurface,
    focusedTextColor = TrueSkateReplaysBlack.TextPrimary,
    unfocusedTextColor = TrueSkateReplaysBlack.TextPrimary,
    disabledTextColor = TrueSkateReplaysBlack.TextTertiary,
    cursorColor = TrueSkateReplaysBlack.TextPrimary,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    disabledIndicatorColor = Color.Transparent,
)

@Composable
private fun chatButtonColors() = ButtonDefaults.buttonColors(
    containerColor = TrueSkateReplaysBlack.Accent,
    contentColor = TrueSkateReplaysBlack.Canvas,
    disabledContainerColor = TrueSkateReplaysBlack.ChatSurface,
    disabledContentColor = TrueSkateReplaysBlack.TextTertiary,
)

private fun buildInboxItems(
    threads: List<DirectThread>,
    messages: List<ChatMessage>,
): List<ChatInboxItem> {
    val globalLast = messages.lastOrNull()
    val global = ChatInboxItem(
        id = "skater-chat",
        title = "Skater Chat",
        preview = globalLast?.text?.takeIf { it.isNotBlank() } ?: "Live skater chat",
        timestampMillis = globalLast?.createdAt?.toDate()?.time,
        unreadCount = 0,
        thread = ChatThread("skater-chat", "Skater Chat"),
    )
    val direct = threads.map { thread ->
        val last = thread.messages.lastOrNull()
        val preview = when {
            last == null -> "Start a conversation"
            last.clip != null && last.text.isBlank() -> "Shared a clip"
            last.author.equals("You", ignoreCase = true) -> "You: ${last.text}"
            else -> last.text
        }
        ChatInboxItem(
            id = thread.id,
            title = thread.peer,
            preview = preview,
            timestampMillis = last?.timestampMillis,
            unreadCount = thread.unreadCount,
            thread = ChatThread(thread.id, thread.peer),
        )
    }
    return (listOf(global) + direct).sortedByDescending { it.timestampMillis ?: 0L }
}

private fun initials(title: String): String =
    title.trim().split(Regex("\\s+"), limit = 2)
        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
        .joinToString("")
        .ifBlank { "S" }

private fun formatInboxTimestamp(timestampMillis: Long?): String {
    if (timestampMillis == null || timestampMillis <= 0L) return ""
    val date = Date(timestampMillis)
    val pattern = if (System.currentTimeMillis() - timestampMillis < 86_400_000L) "HH:mm" else "MMM d"
    return SimpleDateFormat(pattern, Locale.getDefault()).format(date)
}

private fun formatTimestamp(timestamp: Timestamp?): String {
    if (timestamp == null) return ""
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp.toDate().time))
}
