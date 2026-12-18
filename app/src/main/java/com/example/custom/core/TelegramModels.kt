package com.example.custom.core

sealed class AuthStep {
    data object NeedApiCredentials : AuthStep()
    data object Initializing : AuthStep()
    data object WaitPhoneNumber : AuthStep()
    data class WaitQrConfirmation(val qrLink: String) : AuthStep()
    data class WaitCode(val codeLength: Int, val deliveryType: String) : AuthStep()
    data class WaitPassword(val hint: String) : AuthStep()
    data object Ready : AuthStep()
    data object LoggingOut : AuthStep()
}

enum class ConnectionStatus {
    CONNECTING,
    UPDATING,
    READY,
    WAITING_FOR_NETWORK
}

enum class ChatKind {
    PRIVATE,
    GROUP,
    CHANNEL,
    SECRET
}

data class ChatSummary(
    val id: Long,
    val title: String,
    val kind: ChatKind,
    val lastMessagePreview: String,
    val lastMessageTimeSec: Int,
    val unreadCount: Int,
    val isPinned: Boolean,
    val isMuted: Boolean,
    val isArchived: Boolean = false,
    val peerUserId: Long = 0L,
    val avatarPath: String? = null,
    val avatarFileId: Int = 0,
    val order: Long = 0L,
    val onlineLabel: String = ""
)

enum class MessageMediaType {
    NONE,
    PHOTO,
    VIDEO,
    ANIMATION,
    DOCUMENT,
    VOICE,
    STICKER
}

data class MessageItem(
    val id: Long,
    val chatId: Long,
    val senderId: Long,
    val senderName: String,
    val isOutgoing: Boolean,
    val text: String,
    val timestampSec: Int,
    val isEdited: Boolean = false,
    val isDeletedLocally: Boolean = false,
    val editHistory: List<String> = emptyList(),
    val mediaType: MessageMediaType = MessageMediaType.NONE,
    val mediaFileId: Int = 0,
    val mediaLocalPath: String? = null,
    val replyToMessageId: Long = 0L,
    val rawDebugInfo: String = ""
)

data class UserProfile(
    val id: Long,
    val fullName: String,
    val username: String,
    val phoneNumber: String,
    val avatarPath: String? = null
)
