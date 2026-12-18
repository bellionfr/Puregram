package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.custom.components.ChatAvatar
import com.example.custom.components.GhostStatusPill
import com.example.custom.core.ChatKind
import com.example.custom.core.ChatSummary
import com.example.custom.core.ConnectionStatus
import com.example.custom.storage.PuregramSettings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatsListScreen(
    chats: List<ChatSummary>,
    hiddenChatIds: Set<Long>,
    settings: PuregramSettings,
    connectionStatus: ConnectionStatus,
    onToggleGhostMode: () -> Unit,
    onLockApp: () -> Unit,
    onOpenChat: (Long) -> Unit,
    onHideChat: (ChatSummary) -> Unit,
    onCreateSecretChat: (Long) -> Unit,
    onSearch: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHiddenVault: () -> Unit
) {
    var searchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember(settings.startTab) { mutableStateOf(settings.startTab) }
    var contextMenuChat by remember { mutableStateOf<ChatSummary?>(null) }

    val visibleChats = remember(chats, hiddenChatIds, activeFilter, searchQuery) {
        chats
            .filterNot { it.id in hiddenChatIds }
            .filter { chat ->
                when (activeFilter) {
                    "unread" -> chat.unreadCount > 0
                    "channels" -> chat.kind == ChatKind.CHANNEL
                    "groups" -> chat.kind == ChatKind.GROUP
                    else -> true
                }
            }
            .filter { chat ->
                searchQuery.isBlank() || chat.title.contains(searchQuery, ignoreCase = true)
            }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    if (searchActive) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = {
                                searchQuery = it
                                onSearch(it)
                            },
                            placeholder = { Text("Chatlarni qidirish...") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Column(
                            modifier = Modifier.combinedClickable(
                                onClick = {},
                                onLongClick = onOpenHiddenVault
                            )
                        ) {
                            Text(
                                text = "Puregram",
                                fontWeight = FontWeight.Bold,
                                style = if (settings.compactHeaderMode) MaterialTheme.typography.titleMedium
                                else MaterialTheme.typography.titleLarge
                            )
                            val connLabel = when (connectionStatus) {
                                ConnectionStatus.READY -> "Ulangan"
                                ConnectionStatus.CONNECTING -> "Ulanmoqda..."
                                ConnectionStatus.UPDATING -> "Yangilanmoqda..."
                                ConnectionStatus.WAITING_FOR_NETWORK -> "Tarmoq kutilmoqda..."
                            }
                            Text(
                                text = connLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                actions = {
                    if (!searchActive) {
                        GhostStatusPill(
                            isGhostActive = settings.ghostModeEnabled,
                            onClick = onToggleGhostMode
                        )
                    }
                    IconButton(
                        onClick = {
                            if (searchActive) {
                                searchQuery = ""
                                onSearch("")
                            }
                            searchActive = !searchActive
                        },
                        modifier = Modifier.testTag("search_toggle_button")
                    ) {
                        Icon(
                            if (searchActive) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = "Qidirish"
                        )
                    }
                    if (hiddenChatIds.isNotEmpty()) {
                        IconButton(
                            onClick = onOpenHiddenVault,
                            modifier = Modifier.testTag("hidden_vault_button")
                        ) {
                            Icon(Icons.Default.VisibilityOff, contentDescription = "Yashirin chatlar")
                        }
                    }
                    if (settings.pinLockEnabled) {
                        IconButton(
                            onClick = onLockApp,
                            modifier = Modifier.testTag("lock_now_button")
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = "Qulflash")
                        }
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("open_settings_button")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = "Sozlamalar")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val tabs = listOf(
                    "all" to "Barchasi",
                    "unread" to "O'qilmagan",
                    "groups" to "Guruhlar",
                    "channels" to "Kanallar"
                )
                items(tabs) { (key, label) ->
                    FilterChip(
                        selected = activeFilter == key,
                        onClick = { activeFilter = key },
                        label = { Text(label) }
                    )
                }
            }

            if (visibleChats.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Text("Chatlar topilmadi", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Telegram serveridan chatlar ro'yxatini yangilash uchun pastdagi tugmani bosing.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = onRefresh) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Yangilash")
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(visibleChats, key = { it.id }) { chat ->
                        ChatRowItem(
                            chat = chat,
                            showAvatar = settings.showChatAvatars,
                            use24h = settings.use24HourTime,
                            onClick = { onOpenChat(chat.id) },
                            onLongClick = { contextMenuChat = chat }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(start = if (settings.showChatAvatars) 76.dp else 16.dp),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                        )
                    }
                }
            }
        }
    }

    contextMenuChat?.let { target ->
        AlertDialog(
            onDismissRequest = { contextMenuChat = null },
            title = { Text(target.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Ushbu chat uchun amalni tanlang:")
                    TextButton(onClick = {
                        onHideChat(target)
                        contextMenuChat = null
                    }) {
                        Icon(Icons.Default.VisibilityOff, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Yashirin chatlarga o'tkazish")
                    }
                    if (target.kind == ChatKind.PRIVATE && target.peerUserId > 0L && settings.enableSecretChatsSupport) {
                        TextButton(onClick = {
                            onCreateSecretChat(target.peerUserId)
                            contextMenuChat = null
                        }) {
                            Icon(Icons.Default.Security, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Maxfiy chat (Secret Chat) boshlash")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { contextMenuChat = null }) { Text("Yopish") }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatRowItem(
    chat: ChatSummary,
    showAvatar: Boolean,
    use24h: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = 11.dp)
            .testTag("chat_item_${chat.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (showAvatar) {
            ChatAvatar(title = chat.title, avatarPath = chat.avatarPath, size = 50.dp)
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (chat.kind == ChatKind.SECRET) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Secret Chat",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = chat.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (chat.isMuted) {
                        Icon(
                            imageVector = Icons.Default.NotificationsOff,
                            contentDescription = "Ovoz o'chirilgan",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Text(
                    text = formatTime(chat.lastMessageTimeSec, use24h),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(3.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = chat.lastMessagePreview.ifBlank { "Xabar yo'q" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (chat.isPinned) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = "Mahkamlangan",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    if (chat.unreadCount > 0) {
                        Surface(
                            shape = CircleShape,
                            color = if (chat.isMuted) MaterialTheme.colorScheme.surfaceVariant
                            else MaterialTheme.colorScheme.primary
                        ) {
                            Text(
                                text = chat.unreadCount.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                fontSize = 11.sp,
                                color = if (chat.isMuted) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatTime(epochSec: Int, use24h: Boolean): String {
    if (epochSec <= 0) return ""
    val pattern = if (use24h) "HH:mm" else "hh:mm a"
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(epochSec.toLong() * 1000L))
}
