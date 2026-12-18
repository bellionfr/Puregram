package com.example.custom.storage

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "message_history")
data class MessageHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val chatId: Long,
    val messageId: Long,
    val senderName: String,
    val contentText: String,
    val originalTimestampSec: Int,
    val eventType: String, // "EDITED_PREVIOUS" or "DELETED"
    val recordedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "hidden_chats")
data class HiddenChatEntity(
    @PrimaryKey val chatId: Long,
    val titleSnapshot: String,
    val hiddenAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_themes")
data class CustomThemeEntity(
    @PrimaryKey val id: String,
    val name: String,
    val author: String,
    val isDark: Boolean,
    val primaryHex: String,
    val accentHex: String,
    val backgroundHex: String,
    val surfaceHex: String,
    val outgoingBubbleHex: String,
    val incomingBubbleHex: String,
    val fontKey: String,
    val bubbleCornerDp: Int,
    val isBuiltIn: Boolean = false
)

@Entity(tableName = "per_chat_themes")
data class PerChatThemeEntity(
    @PrimaryKey val chatId: Long,
    val themeId: String
)
