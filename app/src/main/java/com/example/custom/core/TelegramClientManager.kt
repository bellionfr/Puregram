package com.example.custom.core

import android.content.Context
import android.os.Build
import com.example.BuildConfig
import com.example.custom.performance.LightweightEngine
import com.example.custom.privacy.PrivacyEngine
import com.example.custom.storage.MessageHistoryDao
import com.example.custom.storage.MessageHistoryEntity
import com.example.custom.storage.PuregramSettings
import com.example.custom.storage.SecureVault
import com.example.custom.storage.SettingsDataStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

class TelegramClientManager(
    private val context: Context,
    private val vault: SecureVault,
    private val settingsStore: SettingsDataStore,
    private val historyDao: MessageHistoryDao,
    private val lightweightEngine: LightweightEngine
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _authStep = MutableStateFlow<AuthStep>(AuthStep.NeedApiCredentials)
    val authStep: StateFlow<AuthStep> = _authStep.asStateFlow()

    private val _connectionStatus = MutableStateFlow(ConnectionStatus.CONNECTING)
    val connectionStatus: StateFlow<ConnectionStatus> = _connectionStatus.asStateFlow()

    private val _chats = MutableStateFlow<List<ChatSummary>>(emptyList())
    val chats: StateFlow<List<ChatSummary>> = _chats.asStateFlow()

    private val _activeChatId = MutableStateFlow<Long?>(null)
    val activeChatId: StateFlow<Long?> = _activeChatId.asStateFlow()

    private val _activeMessages = MutableStateFlow<List<MessageItem>>(emptyList())
    val activeMessages: StateFlow<List<MessageItem>> = _activeMessages.asStateFlow()

    private val _currentUser = MutableStateFlow<UserProfile?>(null)
    val currentUser: StateFlow<UserProfile?> = _currentUser.asStateFlow()

    private val _tdlibStorageBytes = MutableStateFlow(0L)
    val tdlibStorageBytes: StateFlow<Long> = _tdlibStorageBytes.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _diagnosticsLog = MutableStateFlow<List<String>>(emptyList())
    val diagnosticsLog: StateFlow<List<String>> = _diagnosticsLog.asStateFlow()

    private val rawChats = ConcurrentHashMap<Long, TdApi.Chat>()
    private val usersCache = ConcurrentHashMap<Long, TdApi.User>()
    private val filePaths = ConcurrentHashMap<Int, String>()
    private val messageCacheByChat = ConcurrentHashMap<Long, ConcurrentHashMap<Long, TdApi.Message>>()
    private val deletedArchiveByChat = ConcurrentHashMap<Long, MutableList<MessageItem>>()
    private val editHistoryByMessage = ConcurrentHashMap<Pair<Long, Long>, MutableList<String>>()

    @Volatile
    private var nativeClient: Client? = null
    @Volatile
    private var currentSettings = PuregramSettings()
    @Volatile
    private var configuredApiId: Int = 0
    @Volatile
    private var configuredApiHash: String = ""

    init {
        scope.launch {
            settingsStore.settingsFlow.collect { updated ->
                val prev = currentSettings
                currentSettings = updated
                if (nativeClient != null) {
                    if (prev.ghostModeEnabled != updated.ghostModeEnabled ||
                        prev.ghostSuppressOnline != updated.ghostSuppressOnline
                    ) {
                        applyOnlineOption(updated)
                    }
                    if (prev.tdlibLogLevel != updated.tdlibLogLevel) {
                        runCatching {
                            Client.execute(TdApi.SetLogVerbosityLevel(updated.tdlibLogLevel))
                        }
                    }
                }
            }
        }
        bootstrapIfCredentialsPresent()
    }

    fun getBuildConfiguredCredentials(): Pair<Int, String>? {
        val envId = runCatching {
            BuildConfig::class.java.getField("TELEGRAM_API_ID").get(null)?.toString()?.trim()?.toIntOrNull()
        }.getOrNull()
        val envHash = runCatching {
            BuildConfig::class.java.getField("TELEGRAM_API_HASH").get(null)?.toString()?.trim().orEmpty()
        }.getOrDefault("")
        if (envId != null && envId > 0 && envHash.isNotEmpty() && !envHash.startsWith("YOUR_")) {
            return envId to envHash
        }
        return vault.getApiCredentials()
    }

    fun bootstrapIfCredentialsPresent() {
        val creds = getBuildConfiguredCredentials()
        if (creds != null) {
            startWithApiCredentials(creds.first, creds.second, persist = false)
        } else {
            _authStep.value = AuthStep.NeedApiCredentials
        }
    }

    @Synchronized
    fun startWithApiCredentials(apiId: Int, apiHash: String, persist: Boolean = true) {
        if (apiId <= 0 || apiHash.isBlank()) {
            _lastError.value = "API ID va API Hash to'g'ri kiritilishi shart."
            return
        }
        if (persist) {
            vault.saveApiCredentials(apiId, apiHash)
        }
        if (nativeClient != null && configuredApiId == apiId && configuredApiHash == apiHash) {
            return
        }
        configuredApiId = apiId
        configuredApiHash = apiHash.trim()
        _lastError.value = null
        _authStep.value = AuthStep.Initializing

        runCatching {
            Client.execute(TdApi.SetLogVerbosityLevel(currentSettings.tdlibLogLevel))
        }

        nativeClient = Client.create(
            { obj ->
                if (obj is TdApi.Update) {
                    handleUpdate(obj)
                }
            },
            { err -> appendDiag("Update err: ${err.message}") },
            { err -> appendDiag("Client err: ${err.message}") }
        )
    }

    fun clearError() {
        _lastError.value = null
    }

    fun submitPhoneNumber(phone: String) {
        scope.launch {
            runCatching {
                send(TdApi.SetAuthenticationPhoneNumber(phone.trim(), null))
            }.onFailure { _lastError.value = it.message }
        }
    }

    fun requestQrAuth() {
        scope.launch {
            runCatching {
                send(TdApi.RequestQrCodeAuthentication())
            }.onFailure { _lastError.value = it.message }
        }
    }

    fun submitAuthCode(code: String) {
        scope.launch {
            runCatching {
                send(TdApi.CheckAuthenticationCode(code.trim()))
            }.onFailure { _lastError.value = it.message }
        }
    }

    fun submitAuthPassword(password: String) {
        scope.launch {
            runCatching {
                send(TdApi.CheckAuthenticationPassword(password))
            }.onFailure { _lastError.value = it.message }
        }
    }

    fun logOut() {
        scope.launch {
            _authStep.value = AuthStep.LoggingOut
            runCatching {
                send(TdApi.LogOut())
            }.onFailure { _lastError.value = it.message }
        }
    }

    fun resetApiCredentials() {
        vault.clearApiCredentials()
        runCatching { nativeClient?.send(TdApi.Close(), null, null) }
        nativeClient = null
        configuredApiId = 0
        configuredApiHash = ""
        rawChats.clear()
        _chats.value = emptyList()
        _activeMessages.value = emptyList()
        _currentUser.value = null
        _authStep.value = AuthStep.NeedApiCredentials
    }

    fun refreshChats(limit: Int = 50) {
        scope.launch {
            runCatching {
                send(TdApi.LoadChats(TdApi.ChatListMain(), limit))
            }
            runCatching {
                val result = send(TdApi.GetChats(TdApi.ChatListMain(), limit))
                result.chatIds.forEach { chatId ->
                    if (!rawChats.containsKey(chatId)) {
                        runCatching {
                            val chat = send(TdApi.GetChat(chatId))
                            rawChats[chat.id] = chat
                        }
                    }
                }
                publishChats()
            }
        }
    }

    fun searchChats(query: String) {
        if (query.isBlank()) {
            publishChats()
            return
        }
        scope.launch {
            runCatching {
                val result = send(TdApi.SearchChats(query.trim(), null, 30))
                val ids = result.chatIds.toSet()
                publishChats(filterIds = ids)
            }
        }
    }

    fun openChat(chatId: Long) {
        _activeChatId.value = chatId
        scope.launch {
            loadPersistedHistory(chatId)
            if (!PrivacyEngine.isGhostReadBlocked(currentSettings)) {
                runCatching { send(TdApi.OpenChat(chatId)) }
            } else {
                appendDiag("Ghost Mode: OpenChat bloklandi ($chatId)")
            }
            loadChatMessages(chatId)
        }
    }

    fun closeChat(chatId: Long) {
        if (_activeChatId.value == chatId) {
            _activeChatId.value = null
            _activeMessages.value = emptyList()
        }
        scope.launch {
            if (!PrivacyEngine.isGhostReadBlocked(currentSettings)) {
                runCatching { send(TdApi.CloseChat(chatId)) }
            }
        }
    }

    fun loadChatMessages(chatId: Long, fromMessageId: Long = 0L, limit: Int = 40) {
        scope.launch {
            runCatching {
                val messages = send(TdApi.GetChatHistory(chatId, fromMessageId, 0, limit, false))
                val chatMap = messageCacheByChat.getOrPut(chatId) { ConcurrentHashMap() }
                messages.messages.forEach { msg ->
                    chatMap[msg.id] = msg
                    maybePreloadMedia(msg)
                }
                if (!PrivacyEngine.isGhostReadBlocked(currentSettings) && messages.messages.isNotEmpty()) {
                    val ids = messages.messages.map { it.id }.toLongArray()
                    runCatching {
                        send(TdApi.ViewMessages(chatId, ids, TdApi.MessageSourceChatHistory(), true))
                    }
                }
                publishActiveMessages(chatId)
            }.onFailure { _lastError.value = it.message }
        }
    }

    fun notifyTyping(chatId: Long) {
        if (PrivacyEngine.isGhostTypingBlocked(currentSettings)) {
            appendDiag("Ghost Mode: Typing status yuborilmadi")
            return
        }
        scope.launch {
            runCatching {
                send(TdApi.SendChatAction(chatId, null, "", TdApi.ChatActionTyping()))
            }
        }
    }

    fun sendTextMessage(chatId: Long, text: String, replyToMessageId: Long = 0L) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        scope.launch {
            runCatching {
                val reply = if (replyToMessageId > 0L) {
                    TdApi.InputMessageReplyToMessage(replyToMessageId, null, 0, "")
                } else null
                val content = TdApi.InputMessageText(TdApi.FormattedText(clean, null), null, true)
                val sent = send(TdApi.SendMessage(chatId, null, reply, null, null, content))
                messageCacheByChat.getOrPut(chatId) { ConcurrentHashMap() }[sent.id] = sent
                if (currentSettings.ghostModeEnabled &&
                    currentSettings.ghostBlockReadReceipts &&
                    currentSettings.ghostReadOnReply
                ) {
                    val unreadIds = messageCacheByChat[chatId]?.keys?.toLongArray() ?: longArrayOf(sent.id)
                    runCatching {
                        send(TdApi.ViewMessages(chatId, unreadIds, TdApi.MessageSourceChatHistory(), true))
                    }
                }
                publishActiveMessages(chatId)
            }.onFailure { _lastError.value = it.message }
        }
    }

    fun sendPhotoMessage(chatId: Long, localPath: String, caption: String = "") {
        scope.launch {
            runCatching {
                val inputPhoto = TdApi.InputPhoto(
                    TdApi.InputFileLocal(localPath),
                    null,
                    null,
                    intArrayOf(),
                    0,
                    0
                )
                val content = TdApi.InputMessagePhoto(
                    inputPhoto,
                    TdApi.FormattedText(caption.trim(), null),
                    false,
                    null,
                    false
                )
                val sent = send(TdApi.SendMessage(chatId, null, null, null, null, content))
                messageCacheByChat.getOrPut(chatId) { ConcurrentHashMap() }[sent.id] = sent
                publishActiveMessages(chatId)
            }.onFailure { _lastError.value = it.message }
        }
    }

    fun editTextMessage(chatId: Long, messageId: Long, newText: String) {
        val clean = newText.trim()
        if (clean.isEmpty()) return
        scope.launch {
            runCatching {
                val content = TdApi.InputMessageText(TdApi.FormattedText(clean, null), null, false)
                val updated = send(TdApi.EditMessageText(chatId, messageId, null, content))
                messageCacheByChat.getOrPut(chatId) { ConcurrentHashMap() }[updated.id] = updated
                publishActiveMessages(chatId)
            }.onFailure { _lastError.value = it.message }
        }
    }

    fun deleteMessage(chatId: Long, messageId: Long, revokeForAll: Boolean) {
        scope.launch {
            runCatching {
                send(TdApi.DeleteMessages(chatId, longArrayOf(messageId), revokeForAll))
            }.onFailure { _lastError.value = it.message }
        }
    }

    fun createSecretChat(userId: Long, onOpened: (Long) -> Unit) {
        if (!currentSettings.enableSecretChatsSupport) {
            _lastError.value = "Secret Chat qo'llab-quvvatlashi Eksperimental sozlamalarda o'chirilgan."
            return
        }
        scope.launch {
            runCatching {
                val chat = send(TdApi.CreateNewSecretChat(userId))
                rawChats[chat.id] = chat
                publishChats()
                onOpened(chat.id)
            }.onFailure { _lastError.value = it.message }
        }
    }

    fun requestFileDownload(fileId: Int, priority: Int = 16) {
        if (fileId <= 0) return
        scope.launch {
            runCatching {
                val file = send(TdApi.DownloadFile(fileId, priority, 0L, 0L, false))
                if (file.local.isDownloadingCompleted && file.local.path.isNotEmpty()) {
                    filePaths[file.id] = file.local.path
                    publishChats()
                    _activeChatId.value?.let { publishActiveMessages(it) }
                }
            }
        }
    }

    fun refreshStorageMetrics() {
        scope.launch {
            runCatching {
                val stats = send(TdApi.GetStorageStatistics(20))
                _tdlibStorageBytes.value = stats.size
            }
        }
    }

    fun optimizeTdlibStorage(targetLimitMb: Int) {
        scope.launch {
            runCatching {
                val sizeBytes = if (targetLimitMb <= 0) 0L else targetLimitMb.toLong() * 1024L * 1024L
                val ttl = if (targetLimitMb <= 0) 0 else 60 * 60 * 24 * 7
                val stats = send(TdApi.OptimizeStorage(sizeBytes, ttl, -1, 0, null, null, null, true, 20))
                _tdlibStorageBytes.value = stats.size
            }.onFailure { _lastError.value = it.message }
        }
    }

    fun getUserSummary(userId: Long): String {
        val u = usersCache[userId] ?: return PrivacyEngine.maskNumericId(userId, currentSettings)
        val status = formatUserStatus(u.status)
        val uname = u.usernames?.activeUsernames?.firstOrNull()?.let { "@$it" } ?: ""
        return listOfNotNull(
            "${u.firstName} ${u.lastName}".trim(),
            uname.takeIf { it.isNotEmpty() },
            status.takeIf { it.isNotEmpty() },
            "ID: ${PrivacyEngine.maskNumericId(u.id, currentSettings)}"
        ).joinToString(" • ")
    }

    private fun handleUpdate(update: TdApi.Update) {
        when (update) {
            is TdApi.UpdateAuthorizationState -> handleAuthState(update.authorizationState)
            is TdApi.UpdateConnectionState -> {
                _connectionStatus.value = when (update.state) {
                    is TdApi.ConnectionStateReady -> ConnectionStatus.READY
                    is TdApi.ConnectionStateUpdating -> ConnectionStatus.UPDATING
                    is TdApi.ConnectionStateWaitingForNetwork -> ConnectionStatus.WAITING_FOR_NETWORK
                    else -> ConnectionStatus.CONNECTING
                }
            }
            is TdApi.UpdateNewChat -> {
                rawChats[update.chat.id] = update.chat
                update.chat.photo?.small?.let { trackAndDownloadAvatar(it) }
                publishChats()
            }
            is TdApi.UpdateChatLastMessage -> {
                rawChats[update.chatId]?.let { chat ->
                    chat.lastMessage = update.lastMessage
                    if (update.positions.isNotEmpty()) chat.positions = update.positions
                }
                publishChats()
            }
            is TdApi.UpdateChatPosition -> {
                rawChats[update.chatId]?.let { chat ->
                    val rest = chat.positions.filterNot {
                        it.list.constructor == update.position.list.constructor
                    }.toMutableList()
                    if (update.position.order != 0L) rest.add(update.position)
                    chat.positions = rest.toTypedArray()
                }
                publishChats()
            }
            is TdApi.UpdateChatReadInbox -> {
                rawChats[update.chatId]?.let { chat ->
                    chat.lastReadInboxMessageId = update.lastReadInboxMessageId
                    chat.unreadCount = update.unreadCount
                }
                publishChats()
            }
            is TdApi.UpdateChatTitle -> {
                rawChats[update.chatId]?.title = update.title
                publishChats()
            }
            is TdApi.UpdateUser -> {
                usersCache[update.user.id] = update.user
                if (_currentUser.value?.id == update.user.id) {
                    publishCurrentUser(update.user)
                }
                publishChats()
            }
            is TdApi.UpdateUserStatus -> {
                usersCache[update.userId]?.status = update.status
                publishChats()
            }
            is TdApi.UpdateFile -> {
                if (update.file.local.isDownloadingCompleted && update.file.local.path.isNotEmpty()) {
                    filePaths[update.file.id] = update.file.local.path
                    publishChats()
                    _activeChatId.value?.let { publishActiveMessages(it) }
                }
            }
            is TdApi.UpdateNewMessage -> {
                val msg = update.message
                messageCacheByChat.getOrPut(msg.chatId) { ConcurrentHashMap() }[msg.id] = msg
                maybePreloadMedia(msg)
                if (_activeChatId.value == msg.chatId) {
                    publishActiveMessages(msg.chatId)
                }
            }
            is TdApi.UpdateMessageContent -> {
                val chatMap = messageCacheByChat[update.chatId]
                val existing = chatMap?.get(update.messageId)
                if (existing != null) {
                    val prevText = extractMessageText(existing.content)
                    if (currentSettings.saveEditedHistory && prevText.isNotBlank()) {
                        val key = update.chatId to update.messageId
                        editHistoryByMessage.getOrPut(key) { mutableListOf() }.add(prevText)
                        val senderName = resolveSenderName(existing.senderId)
                        scope.launch {
                            historyDao.insert(
                                MessageHistoryEntity(
                                    chatId = update.chatId,
                                    messageId = update.messageId,
                                    senderName = senderName,
                                    contentText = prevText,
                                    originalTimestampSec = existing.date,
                                    eventType = "EDITED_PREVIOUS"
                                )
                            )
                        }
                    }
                    existing.content = update.newContent
                    existing.editDate = (System.currentTimeMillis() / 1000L).toInt()
                    if (_activeChatId.value == update.chatId) {
                        publishActiveMessages(update.chatId)
                    }
                }
            }
            is TdApi.UpdateDeleteMessages -> {
                if (!update.fromCache) {
                    val chatMap = messageCacheByChat[update.chatId]
                    update.messageIds.forEach { msgId ->
                        val removed = chatMap?.remove(msgId)
                        if (removed != null && currentSettings.saveDeletedMessages) {
                            val text = extractMessageText(removed.content)
                            val senderName = resolveSenderName(removed.senderId)
                            val archived = MessageItem(
                                id = removed.id,
                                chatId = removed.chatId,
                                senderId = extractSenderId(removed.senderId),
                                senderName = senderName,
                                isOutgoing = removed.isOutgoing,
                                text = text.ifBlank { "[Media xabar o'chirildi]" },
                                timestampSec = removed.date,
                                isDeletedLocally = true
                            )
                            deletedArchiveByChat.getOrPut(update.chatId) { mutableListOf() }.add(archived)
                            scope.launch {
                                historyDao.insert(
                                    MessageHistoryEntity(
                                        chatId = update.chatId,
                                        messageId = removed.id,
                                        senderName = senderName,
                                        contentText = archived.text,
                                        originalTimestampSec = removed.date,
                                        eventType = "DELETED"
                                    )
                                )
                            }
                        }
                    }
                    if (_activeChatId.value == update.chatId) {
                        publishActiveMessages(update.chatId)
                    }
                }
            }
            else -> Unit
        }
    }

    private fun handleAuthState(state: TdApi.AuthorizationState) {
        appendDiag("Auth: ${state.javaClass.simpleName}")
        when (state) {
            is TdApi.AuthorizationStateWaitTdlibParameters -> {
                scope.launch {
                    val dbDir = File(context.filesDir, "tdlib").apply { mkdirs() }.absolutePath
                    val filesDir = File(dbDir, "files").apply { mkdirs() }.absolutePath
                    runCatching {
                        send(
                            TdApi.SetTdlibParameters(
                                false,
                                dbDir,
                                filesDir,
                                ByteArray(0),
                                true,
                                true,
                                true,
                                currentSettings.enableSecretChatsSupport,
                                configuredApiId,
                                configuredApiHash,
                                Locale.getDefault().language.ifBlank { "en" },
                                Build.MODEL ?: "Android",
                                Build.VERSION.RELEASE ?: "14",
                                BuildConfig.VERSION_NAME
                            )
                        )
                    }.onFailure { _lastError.value = it.message }
                }
            }
            is TdApi.AuthorizationStateWaitPhoneNumber -> _authStep.value = AuthStep.WaitPhoneNumber
            is TdApi.AuthorizationStateWaitOtherDeviceConfirmation -> {
                _authStep.value = AuthStep.WaitQrConfirmation(state.link)
            }
            is TdApi.AuthorizationStateWaitCode -> {
                val len = state.codeInfo?.type?.let {
                    when (it) {
                        is TdApi.AuthenticationCodeTypeTelegramMessage -> it.length
                        is TdApi.AuthenticationCodeTypeSms -> it.length
                        else -> 5
                    }
                } ?: 5
                val delivery = state.codeInfo?.type?.javaClass?.simpleName
                    ?.removePrefix("AuthenticationCodeType") ?: "Telegram"
                _authStep.value = AuthStep.WaitCode(len, delivery)
            }
            is TdApi.AuthorizationStateWaitPassword -> {
                _authStep.value = AuthStep.WaitPassword(state.passwordHint.orEmpty())
            }
            is TdApi.AuthorizationStateReady -> {
                _authStep.value = AuthStep.Ready
                onAuthorized()
            }
            is TdApi.AuthorizationStateLoggingOut -> _authStep.value = AuthStep.LoggingOut
            is TdApi.AuthorizationStateClosed -> {
                nativeClient = null
                rawChats.clear()
                _chats.value = emptyList()
                bootstrapIfCredentialsPresent()
            }
            else -> Unit
        }
    }

    private fun onAuthorized() {
        scope.launch {
            applyOnlineOption(currentSettings)
            runCatching {
                send(TdApi.SetOption("use_storage_optimizer", TdApi.OptionValueBoolean(true)))
            }
            runCatching {
                val me = send(TdApi.GetMe())
                usersCache[me.id] = me
                publishCurrentUser(me)
            }
            refreshChats(60)
            refreshStorageMetrics()
        }
    }

    private fun applyOnlineOption(settings: PuregramSettings) {
        scope.launch {
            val online = !PrivacyEngine.isGhostOnlineSuppressed(settings)
            runCatching {
                send(TdApi.SetOption("online", TdApi.OptionValueBoolean(online)))
                appendDiag("SetOption(online=$online)")
            }
        }
    }

    private fun publishCurrentUser(me: TdApi.User) {
        val avatarId = me.profilePhoto?.small?.id ?: 0
        val avatarPath = filePaths[avatarId] ?: me.profilePhoto?.small?.local?.path?.takeIf { it.isNotEmpty() }
        if (avatarId > 0 && avatarPath == null) requestFileDownload(avatarId, priority = 8)
        _currentUser.value = UserProfile(
            id = me.id,
            fullName = "${me.firstName} ${me.lastName}".trim(),
            username = me.usernames?.activeUsernames?.firstOrNull().orEmpty(),
            phoneNumber = me.phoneNumber.orEmpty(),
            avatarPath = avatarPath
        )
    }

    private fun publishChats(filterIds: Set<Long>? = null) {
        val items = rawChats.values
            .filter { chat ->
                val mainPos = chat.positions.firstOrNull { it.list is TdApi.ChatListMain }
                (filterIds == null || filterIds.contains(chat.id)) &&
                    (mainPos != null || chat.lastMessage != null)
            }
            .map { chat ->
                val mainPos = chat.positions.firstOrNull { it.list is TdApi.ChatListMain }
                val archivePos = chat.positions.firstOrNull { it.list is TdApi.ChatListArchive }
                val kind = when (chat.type) {
                    is TdApi.ChatTypeSecret -> ChatKind.SECRET
                    is TdApi.ChatTypeBasicGroup -> ChatKind.GROUP
                    is TdApi.ChatTypeSupergroup ->
                        if ((chat.type as TdApi.ChatTypeSupergroup).isChannel) ChatKind.CHANNEL else ChatKind.GROUP
                    else -> ChatKind.PRIVATE
                }
                val peerUserId = when (val t = chat.type) {
                    is TdApi.ChatTypePrivate -> t.userId
                    is TdApi.ChatTypeSecret -> t.userId
                    else -> 0L
                }
                val avatarFile = chat.photo?.small
                val avatarPath = avatarFile?.let { f ->
                    filePaths[f.id] ?: f.local.path.takeIf { f.local.isDownloadingCompleted && it.isNotEmpty() }
                }
                val lastPreview = chat.lastMessage?.let { extractMessageText(it.content) }.orEmpty()
                val onlineLabel = if (peerUserId > 0L) {
                    usersCache[peerUserId]?.let { formatUserStatus(it.status) }.orEmpty()
                } else ""
                ChatSummary(
                    id = chat.id,
                    title = chat.title.ifBlank { "Puregram Chat" },
                    kind = kind,
                    lastMessagePreview = lastPreview,
                    lastMessageTimeSec = chat.lastMessage?.date ?: 0,
                    unreadCount = chat.unreadCount,
                    isPinned = mainPos?.isPinned == true,
                    isMuted = (chat.notificationSettings?.muteFor ?: 0) > 0,
                    isArchived = archivePos != null && mainPos == null,
                    peerUserId = peerUserId,
                    avatarPath = avatarPath,
                    avatarFileId = avatarFile?.id ?: 0,
                    order = mainPos?.order ?: 0L,
                    onlineLabel = onlineLabel
                )
            }
            .sortedByDescending { it.order }

        _chats.value = items
    }

    private suspend fun loadPersistedHistory(chatId: Long) {
        val entries = historyDao.observeForChat(chatId).first()
        val deletedList = deletedArchiveByChat.getOrPut(chatId) { mutableListOf() }
        deletedList.clear()
        entries.forEach { e ->
            if (e.eventType == "DELETED") {
                deletedList.add(
                    MessageItem(
                        id = e.messageId,
                        chatId = e.chatId,
                        senderId = 0L,
                        senderName = e.senderName,
                        isOutgoing = false,
                        text = e.contentText,
                        timestampSec = e.originalTimestampSec,
                        isDeletedLocally = true
                    )
                )
            } else if (e.eventType == "EDITED_PREVIOUS") {
                val list = editHistoryByMessage.getOrPut(e.chatId to e.messageId) { mutableListOf() }
                if (!list.contains(e.contentText)) list.add(e.contentText)
            }
        }
    }

    private fun publishActiveMessages(chatId: Long) {
        val live = messageCacheByChat[chatId]?.values.orEmpty().map { msg ->
            val (mediaType, fileId, localPath) = extractMediaInfo(msg.content)
            val edits = editHistoryByMessage[chatId to msg.id]?.toList().orEmpty()
            val replyId = (msg.replyTo as? TdApi.MessageReplyToMessage)?.messageId ?: 0L
            MessageItem(
                id = msg.id,
                chatId = msg.chatId,
                senderId = extractSenderId(msg.senderId),
                senderName = resolveSenderName(msg.senderId),
                isOutgoing = msg.isOutgoing,
                text = extractMessageText(msg.content),
                timestampSec = msg.date,
                isEdited = msg.editDate > 0 || edits.isNotEmpty(),
                isDeletedLocally = false,
                editHistory = edits,
                mediaType = mediaType,
                mediaFileId = fileId,
                mediaLocalPath = localPath,
                replyToMessageId = replyId,
                rawDebugInfo = "msgId=${msg.id} • ${msg.content.javaClass.simpleName}"
            )
        }
        val liveIds = live.map { it.id }.toSet()
        val deletedOnly = if (currentSettings.saveDeletedMessages) {
            deletedArchiveByChat[chatId].orEmpty().filterNot { it.id in liveIds }
        } else emptyList()

        _activeMessages.value = (live + deletedOnly).sortedBy { it.timestampSec }
    }

    private fun trackAndDownloadAvatar(file: TdApi.File) {
        if (file.local.isDownloadingCompleted && file.local.path.isNotEmpty()) {
            filePaths[file.id] = file.local.path
        } else if (file.id > 0 && lightweightEngine.shouldAutoDownload(currentSettings)) {
            requestFileDownload(file.id, priority = 4)
        }
    }

    private fun maybePreloadMedia(msg: TdApi.Message) {
        if (!currentSettings.backgroundPrefetch) return
        if (!lightweightEngine.shouldAutoDownload(currentSettings)) return
        val (_, fileId, localPath) = extractMediaInfo(msg.content)
        if (fileId > 0 && localPath == null) {
            requestFileDownload(fileId, priority = 6)
        }
    }

    private fun extractMediaInfo(content: TdApi.MessageContent): Triple<MessageMediaType, Int, String?> {
        return when (content) {
            is TdApi.MessagePhoto -> {
                val photoFile = content.photo.sizes.lastOrNull()?.photo
                val path = photoFile?.let {
                    filePaths[it.id] ?: it.local.path.takeIf { it.isNotEmpty() && photoFile.local.isDownloadingCompleted }
                }
                Triple(MessageMediaType.PHOTO, photoFile?.id ?: 0, path)
            }
            is TdApi.MessageVideo -> Triple(MessageMediaType.VIDEO, content.video.video.id, filePaths[content.video.video.id])
            is TdApi.MessageAnimation -> Triple(MessageMediaType.ANIMATION, content.animation.animation.id, filePaths[content.animation.animation.id])
            is TdApi.MessageDocument -> Triple(MessageMediaType.DOCUMENT, content.document.document.id, filePaths[content.document.document.id])
            is TdApi.MessageVoiceNote -> Triple(MessageMediaType.VOICE, content.voiceNote.voice.id, filePaths[content.voiceNote.voice.id])
            is TdApi.MessageSticker -> Triple(MessageMediaType.STICKER, content.sticker.sticker.id, filePaths[content.sticker.sticker.id])
            else -> Triple(MessageMediaType.NONE, 0, null)
        }
    }

    private fun extractMessageText(content: TdApi.MessageContent): String = when (content) {
        is TdApi.MessageText -> content.text.text
        is TdApi.MessagePhoto -> content.caption.text.ifBlank { "[Rasm]" }
        is TdApi.MessageVideo -> content.caption.text.ifBlank { "[Video]" }
        is TdApi.MessageAnimation -> content.caption.text.ifBlank { "[GIF]" }
        is TdApi.MessageDocument -> content.document.fileName.ifBlank { "[Fayl]" }
        is TdApi.MessageVoiceNote -> "[Ovozli xabar • ${content.voiceNote.duration}s]"
        is TdApi.MessageSticker -> "${content.sticker.emoji} [Stiker]"
        else -> "[${content.javaClass.simpleName.removePrefix("Message")}]"
    }

    private fun resolveSenderName(sender: TdApi.MessageSender): String = when (sender) {
        is TdApi.MessageSenderUser -> {
            usersCache[sender.userId]?.let { "${it.firstName} ${it.lastName}".trim() }
                ?: "User ${PrivacyEngine.maskNumericId(sender.userId, currentSettings)}"
        }
        is TdApi.MessageSenderChat -> rawChats[sender.chatId]?.title ?: "Chat"
        else -> "Telegram"
    }

    private fun extractSenderId(sender: TdApi.MessageSender): Long = when (sender) {
        is TdApi.MessageSenderUser -> sender.userId
        is TdApi.MessageSenderChat -> sender.chatId
        else -> 0L
    }

    private fun formatUserStatus(status: TdApi.UserStatus?): String = when (status) {
        is TdApi.UserStatusOnline -> "online"
        is TdApi.UserStatusRecently -> "yaqinda onlayn"
        is TdApi.UserStatusLastWeek -> "o'tgan hafta"
        is TdApi.UserStatusLastMonth -> "o'tgan oy"
        is TdApi.UserStatusOffline -> "offline"
        else -> ""
    }

    private fun appendDiag(line: String) {
        _diagnosticsLog.value = (_diagnosticsLog.value + line).takeLast(40)
    }

    @Suppress("UNCHECKED_CAST")
    private suspend fun <T : TdApi.Object> send(function: TdApi.Function<T>): T {
        val client = nativeClient ?: throw IllegalStateException("TDLib klienti ishga tushmagan.")
        val deferred = CompletableDeferred<TdApi.Object>()
        client.send(function) { result ->
            when (result) {
                is TdApi.Error -> deferred.completeExceptionally(
                    IllegalStateException("TDLib ${result.code}: ${result.message}")
                )
                else -> deferred.complete(result)
            }
        }
        return try {
            deferred.await() as T
        } catch (ce: CancellationException) {
            throw ce
        }
    }
}
