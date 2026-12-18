package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.custom.components.ChatAvatar
import com.example.custom.components.GhostStatusPill
import com.example.custom.core.ChatKind
import com.example.custom.core.ChatSummary
import com.example.custom.core.MessageItem
import com.example.custom.core.MessageMediaType
import com.example.custom.privacy.PrivacyEngine
import com.example.custom.storage.CustomThemeEntity
import com.example.custom.storage.MessageHistoryEntity
import com.example.custom.storage.PuregramSettings
import com.example.custom.themes.LocalPuregramBubbles
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    chat: ChatSummary?,
    chatId: Long,
    messages: List<MessageItem>,
    historyArchive: List<MessageHistoryEntity>,
    settings: PuregramSettings,
    allThemes: List<CustomThemeEntity>,
    assignedThemeId: String?,
    onBack: () -> Unit,
    onToggleGhostMode: () -> Unit,
    onTyping: () -> Unit,
    onSendText: (String, Long) -> Unit,
    onSendPhoto: (String, String) -> Unit,
    onEditMessage: (Long, String) -> Unit,
    onDeleteMessage: (Long, Boolean) -> Unit,
    onDownloadMedia: (Int) -> Unit,
    onAssignPerChatTheme: (String?) -> Unit
) {
    val context = LocalContext.current
    var inputText by remember { mutableStateOf("") }
    var replyingTo by remember { mutableStateOf<MessageItem?>(null) }
    var editingMessage by remember { mutableStateOf<MessageItem?>(null) }
    var selectedMessage by remember { mutableStateOf<MessageItem?>(null) }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var showPerChatThemeDialog by remember { mutableStateOf(false) }
    var pendingPhotoPath by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val tempFile = File(context.cacheDir, "send_photo_${System.currentTimeMillis()}.jpg")
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    tempFile.outputStream().use { output -> input.copyTo(output) }
                }
            }
            if (tempFile.exists() && tempFile.length() > 0L) {
                if (settings.confirmBeforeMediaSend) {
                    pendingPhotoPath = tempFile.absolutePath
                } else {
                    onSendPhoto(tempFile.absolutePath, "")
                }
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (settings.showChatAvatars) {
                            ChatAvatar(
                                title = chat?.title ?: "Chat",
                                avatarPath = chat?.avatarPath,
                                size = 38.dp
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = chat?.title ?: "Chat",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleMedium
                            )
                            val idLabel = PrivacyEngine.maskNumericId(chatId, settings)
                            val status = buildString {
                                if (chat?.kind == ChatKind.SECRET) append("Secret • ")
                                val online = chat?.onlineLabel
                                if (!online.isNullOrBlank()) append("$online • ")
                                append("ID: $idLabel")
                            }
                            Text(
                                text = status,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Orqaga")
                    }
                },
                actions = {
                    GhostStatusPill(isGhostActive = settings.ghostModeEnabled, onClick = onToggleGhostMode)
                    IconButton(onClick = { showHistoryDialog = true }) {
                        Icon(Icons.Default.History, contentDescription = "O'chirilgan/Tahrirlangan tarix")
                    }
                    IconButton(onClick = { showPerChatThemeDialog = true }) {
                        Icon(Icons.Default.Palette, contentDescription = "Chat mavzusi")
                    }
                }
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                replyingTo?.let { reply ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Javob: ${reply.senderName}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(reply.text, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                        }
                        IconButton(onClick = { replyingTo = null }) {
                            Icon(Icons.Default.Close, contentDescription = "Bekor qilish")
                        }
                    }
                }

                editingMessage?.let { target ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Xabarni tahrirlash", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        IconButton(onClick = {
                            editingMessage = null
                            inputText = ""
                        }) {
                            Icon(Icons.Default.Close, contentDescription = "Bekor qilish")
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.testTag("attach_photo_button")
                    ) {
                        Icon(Icons.Default.Image, contentDescription = "Rasm biriktirish")
                    }
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = {
                            inputText = it
                            if (it.isNotEmpty()) onTyping()
                        },
                        placeholder = { Text("Xabar yozing...") },
                        maxLines = 4,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input")
                    )
                    IconButton(
                        onClick = {
                            val edit = editingMessage
                            if (edit != null) {
                                onEditMessage(edit.id, inputText)
                                editingMessage = null
                                inputText = ""
                            } else {
                                onSendText(inputText, replyingTo?.id ?: 0L)
                                replyingTo = null
                                inputText = ""
                            }
                        },
                        enabled = inputText.isNotBlank(),
                        modifier = Modifier.testTag("send_message_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Yuborish",
                            tint = if (inputText.isNotBlank()) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages, key = { "${it.id}_${it.isDeletedLocally}" }) { msg ->
                MessageBubbleRow(
                    message = msg,
                    settings = settings,
                    onClick = {
                        if (settings.swipeToReply) replyingTo = msg
                    },
                    onLongClick = { selectedMessage = msg },
                    onDownloadMedia = { onDownloadMedia(msg.mediaFileId) }
                )
            }
        }
    }

    selectedMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { selectedMessage = null },
            title = { Text(msg.senderName) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (msg.editHistory.isNotEmpty()) {
                        Text("Tahrirlash tarixi:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                        msg.editHistory.forEachIndexed { idx, old ->
                            Text("${idx + 1}. $old", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    TextButton(onClick = {
                        replyingTo = msg
                        selectedMessage = null
                    }) {
                        Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Javob berish")
                    }
                    if (msg.isOutgoing && !msg.isDeletedLocally) {
                        TextButton(onClick = {
                            editingMessage = msg
                            inputText = msg.text
                            selectedMessage = null
                        }) {
                            Icon(Icons.Default.Edit, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Tahrirlash")
                        }
                    }
                    if (!msg.isDeletedLocally) {
                        TextButton(onClick = {
                            onDeleteMessage(msg.id, true)
                            selectedMessage = null
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Hamma uchun o'chirish")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedMessage = null }) { Text("Yopish") }
            }
        )
    }

    if (showHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showHistoryDialog = false },
            title = { Text("Lokal xabarlar tarixi (${historyArchive.size})") },
            text = {
                if (historyArchive.isEmpty()) {
                    Text("Bu chatda saqlangan o'chirilgan yoki tahrirlangan xabarlar yo'q.")
                } else {
                    LazyColumn(modifier = Modifier.height(280.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(historyArchive, key = { it.id }) { entry ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = "${entry.senderName} • ${if (entry.eventType == "DELETED") "O'chirilgan" else "Avvalgi tahrir"}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(entry.contentText, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHistoryDialog = false }) { Text("Yopish") }
            }
        )
    }

    if (showPerChatThemeDialog) {
        AlertDialog(
            onDismissRequest = { showPerChatThemeDialog = false },
            title = { Text("Ushbu chat uchun mavzu") },
            text = {
                LazyColumn(modifier = Modifier.height(280.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        OutlinedButton(
                            onClick = {
                                onAssignPerChatTheme(null)
                                showPerChatThemeDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Global mavzudan foydalanish")
                        }
                    }
                    items(allThemes, key = { it.id }) { theme ->
                        val active = theme.id == assignedThemeId
                        Card(
                            onClick = {
                                onAssignPerChatTheme(theme.id)
                                showPerChatThemeDialog = false
                            },
                            colors = CardDefaults.cardColors(
                                containerColor = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                else MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${theme.name} (${if (theme.isDark) "Dark" else "Light"})",
                                modifier = Modifier.padding(12.dp),
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPerChatThemeDialog = false }) { Text("Yopish") }
            }
        )
    }

    pendingPhotoPath?.let { path ->
        AlertDialog(
            onDismissRequest = { pendingPhotoPath = null },
            title = { Text("Rasmni yuborishni tasdiqlang") },
            text = { Text("Tanlangan rasm ushbu chatga yuborilsinmi?") },
            confirmButton = {
                Button(onClick = {
                    onSendPhoto(path, "")
                    pendingPhotoPath = null
                }) { Text("Yuborish") }
            },
            dismissButton = {
                TextButton(onClick = { pendingPhotoPath = null }) { Text("Bekor qilish") }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubbleRow(
    message: MessageItem,
    settings: PuregramSettings,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDownloadMedia: () -> Unit
) {
    val bubbles = LocalPuregramBubbles.current
    val bgColor = when {
        message.isDeletedLocally -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
        message.isOutgoing -> bubbles.outgoingBubble
        else -> bubbles.incomingBubble
    }
    val textColor = when {
        message.isDeletedLocally -> MaterialTheme.colorScheme.onErrorContainer
        message.isOutgoing -> bubbles.outgoingText
        else -> bubbles.incomingText
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isOutgoing) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = bgColor,
            shape = RoundedCornerShape(settings.bubbleCornerRadiusDp.dp),
            modifier = Modifier
                .widthIn(max = 310.dp)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (!message.isOutgoing) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(2.dp))
                }

                if (message.mediaType == MessageMediaType.PHOTO) {
                    if (!message.mediaLocalPath.isNullOrBlank() && File(message.mediaLocalPath).exists()) {
                        AsyncImage(
                            model = File(message.mediaLocalPath),
                            contentDescription = "Rasm",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(Modifier.height(6.dp))
                    } else if (message.mediaFileId > 0) {
                        OutlinedButton(onClick = onDownloadMedia) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Rasmni yuklash")
                        }
                    }
                }

                Text(
                    text = message.text,
                    color = textColor,
                    fontSize = settings.chatFontSizeSp.sp,
                    lineHeight = (settings.chatFontSizeSp + 6).sp,
                    fontStyle = if (message.isDeletedLocally) FontStyle.Italic else FontStyle.Normal
                )

                Spacer(Modifier.height(3.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (message.isDeletedLocally && settings.showDeletedBadge) {
                        Text(
                            text = "O'chirilgan • saqlandi",
                            style = MaterialTheme.typography.labelMedium,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (message.isEdited && settings.showEditedBadge) {
                        Text(
                            text = if (message.editHistory.isNotEmpty()) "tahrirlangan (${message.editHistory.size})" else "tahrirlangan",
                            style = MaterialTheme.typography.labelMedium,
                            fontSize = 10.sp,
                            color = textColor.copy(alpha = 0.72f)
                        )
                    }
                    val pattern = if (settings.use24HourTime) "HH:mm" else "hh:mm a"
                    val timeStr = SimpleDateFormat(pattern, Locale.getDefault())
                        .format(Date(message.timestampSec.toLong() * 1000L))
                    Text(
                        text = timeStr,
                        style = MaterialTheme.typography.labelMedium,
                        fontSize = 10.sp,
                        color = textColor.copy(alpha = 0.7f)
                    )
                }

                if (settings.showRawDiagnostics && message.rawDebugInfo.isNotBlank()) {
                    Text(
                        text = message.rawDebugInfo,
                        fontSize = 9.sp,
                        color = textColor.copy(alpha = 0.55f)
                    )
                }
            }
        }
    }
}
