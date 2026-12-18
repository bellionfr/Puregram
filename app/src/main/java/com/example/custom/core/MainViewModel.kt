package com.example.custom.core

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.custom.storage.CustomThemeEntity
import com.example.custom.storage.HiddenChatEntity
import com.example.custom.storage.MessageHistoryEntity
import com.example.custom.storage.PerChatThemeEntity
import com.example.custom.storage.PuregramSettings
import com.example.custom.storage.SettingsDataStore
import com.example.custom.themes.ThemeEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as PuregramApplication).container
    val telegram = container.telegramManager
    val vault = container.vault
    val themeEngine = container.themeEngine
    val lightweightEngine = container.lightweightEngine
    private val store = container.settingsStore
    private val db = container.database

    val authStep = telegram.authStep
    val connectionStatus = telegram.connectionStatus
    val chats = telegram.chats
    val activeMessages = telegram.activeMessages
    val currentUser = telegram.currentUser
    val lastError = telegram.lastError

    val settings: StateFlow<PuregramSettings> = store.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PuregramSettings()
    )

    val themes: StateFlow<List<CustomThemeEntity>> = themeEngine.themesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ThemeEngine.builtInThemes()
    )

    val perChatThemes: StateFlow<List<PerChatThemeEntity>> = themeEngine.perChatThemesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val hiddenChats: StateFlow<List<HiddenChatEntity>> = db.hiddenChatDao().observeAll().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _isAppLocked = MutableStateFlow(vault.hasPin())
    val isAppLocked: StateFlow<Boolean> = _isAppLocked.asStateFlow()

    private val _pinError = MutableStateFlow<String?>(null)
    val pinError: StateFlow<String?> = _pinError.asStateFlow()

    init {
        viewModelScope.launch {
            settings.collect { s ->
                if (!s.pinLockEnabled || !vault.hasPin()) {
                    _isAppLocked.value = false
                }
            }
        }
    }

    fun tryUnlockWithPin(pin: String): Boolean {
        return if (vault.verifyPin(pin)) {
            _isAppLocked.value = false
            _pinError.value = null
            true
        } else {
            _pinError.value = "Noto'g'ri PIN-kod"
            false
        }
    }

    fun unlockViaBiometric() {
        _isAppLocked.value = false
        _pinError.value = null
    }

    fun lockAppNow() {
        if (settings.value.pinLockEnabled && vault.hasPin()) {
            _isAppLocked.value = true
        }
    }

    fun toggleGhostMode() {
        viewModelScope.launch {
            store.updateBoolean(SettingsDataStore.Keys.GHOST_MODE, !settings.value.ghostModeEnabled)
        }
    }

    fun hideChat(chat: ChatSummary) {
        viewModelScope.launch {
            db.hiddenChatDao().hideChat(HiddenChatEntity(chatId = chat.id, titleSnapshot = chat.title))
        }
    }

    fun unhideChat(chatId: Long) {
        viewModelScope.launch {
            db.hiddenChatDao().unhideChat(chatId)
        }
    }

    fun assignPerChatTheme(chatId: Long, themeId: String?) {
        viewModelScope.launch {
            themeEngine.assignPerChatTheme(chatId, themeId)
        }
    }

    fun observeHistoryForChat(chatId: Long): Flow<List<MessageHistoryEntity>> =
        db.messageHistoryDao().observeForChat(chatId)
}
