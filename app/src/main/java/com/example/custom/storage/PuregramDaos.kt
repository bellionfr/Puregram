package com.example.custom.storage

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageHistoryDao {
    @Query("SELECT * FROM message_history WHERE chatId = :chatId ORDER BY originalTimestampSec DESC, recordedAtMillis DESC")
    fun observeForChat(chatId: Long): Flow<List<MessageHistoryEntity>>

    @Query("SELECT * FROM message_history WHERE chatId = :chatId AND messageId = :messageId ORDER BY recordedAtMillis DESC")
    fun observeForMessage(chatId: Long, messageId: Long): Flow<List<MessageHistoryEntity>>

    @Query("SELECT COUNT(*) FROM message_history")
    fun observeTotalCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: MessageHistoryEntity)

    @Query("DELETE FROM message_history")
    suspend fun clearAll()
}

@Dao
interface HiddenChatDao {
    @Query("SELECT * FROM hidden_chats ORDER BY hiddenAtMillis DESC")
    fun observeAll(): Flow<List<HiddenChatEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun hideChat(entity: HiddenChatEntity)

    @Query("DELETE FROM hidden_chats WHERE chatId = :chatId")
    suspend fun unhideChat(chatId: Long)
}

@Dao
interface CustomThemeDao {
    @Query("SELECT * FROM custom_themes ORDER BY isBuiltIn DESC, name ASC")
    fun observeAll(): Flow<List<CustomThemeEntity>>

    @Query("SELECT * FROM custom_themes WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CustomThemeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(theme: CustomThemeEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(themes: List<CustomThemeEntity>)

    @Query("DELETE FROM custom_themes WHERE id = :id AND isBuiltIn = 0")
    suspend fun deleteCustomTheme(id: String)
}

@Dao
interface PerChatThemeDao {
    @Query("SELECT * FROM per_chat_themes")
    fun observeAll(): Flow<List<PerChatThemeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun assignTheme(entity: PerChatThemeEntity)

    @Query("DELETE FROM per_chat_themes WHERE chatId = :chatId")
    suspend fun clearTheme(chatId: Long)
}
