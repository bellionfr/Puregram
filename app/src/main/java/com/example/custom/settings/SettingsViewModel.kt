package com.example.custom.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.custom.core.PuregramApplication
import com.example.custom.performance.CacheMetrics
import com.example.custom.storage.AnimationMode
import com.example.custom.storage.AutoPlayPolicy
import com.example.custom.storage.CustomThemeEntity
import com.example.custom.storage.HiddenChatEntity
import com.example.custom.storage.PuregramSettings
import com.example.custom.storage.ScreenshotProtectionMode
import com.example.custom.storage.SettingsDataStore
import com.example.custom.storage.ThemeMode
import com.example.custom.themes.ThemeEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as PuregramApplication).container
    private val store = container.settingsStore
    private val vault = container.vault
    private val db = container.database
    private val themeEngine = container.themeEngine
    private val lightweight = container.lightweightEngine
    private val telegram = container.telegramManager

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

    val hiddenChats: StateFlow<List<HiddenChatEntity>> = db.hiddenChatDao().observeAll().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val historyCount: StateFlow<Int> = db.messageHistoryDao().observeTotalCount().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0
    )

    val tdlibBytes = telegram.tdlibStorageBytes
    val diagnosticsLog = telegram.diagnosticsLog
    val currentUser = telegram.currentUser

    private val _cacheMetrics = MutableStateFlow(CacheMetrics(0L, 0L, 0L, 512L * 1024L * 1024L))
    val cacheMetrics: StateFlow<CacheMetrics> = _cacheMetrics.asStateFlow()

    private val _hasPinConfigured = MutableStateFlow(vault.hasPin())
    val hasPinConfigured: StateFlow<Boolean> = _hasPinConfigured.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    init {
        refreshCacheMetrics()
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun refreshCacheMetrics() {
        viewModelScope.launch {
            _cacheMetrics.value = lightweight.measureLocalCache(settings.value)
            telegram.refreshStorageMetrics()
        }
    }

    fun formatBytes(bytes: Long): String = lightweight.formatBytes(bytes)

    fun setStartTab(tab: String) = viewModelScope.launch {
        store.updateString(SettingsDataStore.Keys.START_TAB, tab)
    }

    fun setHideNumericId(enabled: Boolean) = viewModelScope.launch {
        store.updateBoolean(SettingsDataStore.Keys.HIDE_NUMERIC_ID, enabled)
    }

    fun setConfirmBeforeMediaSend(enabled: Boolean) = viewModelScope.launch {
        store.updateBoolean(SettingsDataStore.Keys.CONFIRM_MEDIA_SEND, enabled)
    }

    fun setUse24HourTime(enabled: Boolean) = viewModelScope.launch {
        store.updateBoolean(SettingsDataStore.Keys.USE_24H_TIME, enabled)
    }

    fun setGhostMode(enabled: Boolean) = viewModelScope.launch {
        store.updateBoolean(SettingsDataStore.Keys.GHOST_MODE, enabled)
    }

    fun setGhostSuppressOnline(enabled: Boolean) = viewModelScope.launch {
        store.updateBoolean(SettingsDataStore.Keys.GHOST_ONLINE, enabled)
    }

    fun setGhostBlockReadReceipts(enabled: Boolean) = viewModelScope.launch {
        store.updateBoolean(SettingsDataStore.Keys.GHOST_READ, enabled)
    }

    fun setGhostBlockTyping(enabled: Boolean) = viewModelScope.launch {
        store.updateBoolean(SettingsDataStore.Keys.GHOST_TYPING, enabled)
    }

    fun setGhostReadOnReply(enabled: Boolean) = viewModelScope.launch {
        store.updateBoolean(SettingsDataStore.Keys.GHOST_READ_ON_REPLY, enabled)
    }

    fun configurePin(pin: String) {
        viewModelScope.launch {
            vault.setPin(pin)
            _hasPinConfigured.value = true
            store.updateBoolean(SettingsDataStore.Keys.PIN_LOCK, true)
            _statusBanner.value = "PIN-kod himoyasi yoqildi"
        }
    }

    fun disablePin() {
        viewModelScope.launch {
            vault.clearPin()
            _hasPinConfigured.value = false
            store.updateBoolean(SettingsDataStore.Keys.PIN_LOCK, false)
            store.updateBoolean(SettingsDataStore.Keys.BIOMETRIC_LOCK, false)
            _statusBanner.value = "PIN-kod o'chirildi"
        }
    }

    fun setBiometricLock(enabled: Boolean) = viewModelScope.launch {
        store.updateBoolean(SettingsDataStore.Keys.BIOMETRIC_LOCK, enabled)
    }

    fun setScreenshotProtection(mode: ScreenshotProtectionMode) = viewModelScope.launch {
        store.updateString(SettingsDataStore.Keys.SCREENSHOT_MODE, mode.name)
    }

    fun setSaveDeletedMessages(enabled: Boolean) = viewModelScope.launch {
        store.updateBoolean(SettingsDataStore.Keys.SAVE_DELETED, enabled)
    }

    fun setSaveEditedHistory(enabled: Boolean) = viewModelScope.launch {
        store.updateBoolean(SettingsDataStore.Keys.SAVE_EDITED, enabled)
    }

    fun clearMessageHistory() = viewModelScope.launch {
        db.messageHistoryDao().clearAll()
        _statusBanner.value = "Saqlangan xabarlar tarixi tozalandi"
    }

    fun unhideChat(chatId: Long) = viewModelScope.launch {
        db.hiddenChatDao().unhideChat(chatId)
    }

    fun setAnimationMode(mode: AnimationMode) = viewModelScope.launch {
        store.updateString(SettingsDataStore.Keys.ANIMATION_MODE, mode.name)
    }

    fun setLightweightStartup(enabled: Boolean) = viewModelScope.launch {
        store.updateBoolean(SettingsDataStore.Keys.LIGHTWEIGHT_STARTUP, enabled)
    }

    fun setBackgroundPrefetch(enabled: Boolean) = viewModelScope.launch {
        store.updateBoolean(SettingsDataStore.Keys.BACKGROUND_PREFETCH, enabled)
    }

    fun setMaxConcurrentDownloads(count: Int) = viewModelScope.launch {
        store.updateInt(SettingsDataStore.Keys.MAX_DOWNLOADS, count)
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch {
        store.updateString(SettingsDataStore.Keys.THEME_MODE, mode.name)
    }

    fun selectTheme(theme: CustomThemeEntity) = viewModelScope.launch {
        store.updateString(SettingsDataStore.Keys.ACTIVE_THEME_ID, theme.id)
        store.updateString(SettingsDataStore.Keys.SELECTED_FONT, theme.fontKey)
        store.updateString(
            SettingsDataStore.Keys.THEME_MODE,
            if (theme.isDark) ThemeMode.DARK.name else ThemeMode.LIGHT.name
        )
    }

    fun selectFont(fontKey: String) = viewModelScope.launch {
        store.updateString(SettingsDataStore.Keys.SELECTED_FONT, fontKey)
    }

    fun saveCustomTheme(theme: CustomThemeEntity) = viewModelScope.launch {
        themeEngine.saveCustomTheme(theme)
        selectTheme(theme)
        _statusBanner.value = "'${theme.name}' mavzusi saqlandi va qo'llandi"
    }

    fun importThemeText(raw: String, name: String): Boolean {
        val parsed = themeEngine.parseImportedTheme(raw, name) ?: return false
        saveCustomTheme(parsed)
        return true
    }

    fun exportThemeJson(theme: CustomThemeEntity): String = themeEngine.exportToJson(theme)
    fun exportThemeAttheme(theme: CustomThemeEntity): String = themeEngine.exportToAttheme(theme)

    fun deleteCustomTheme(id: String) = viewModelScope.launch {
        themeEngine.deleteCustomTheme(id)
    }

    fun setBubbleCornerRadius(dp: Int) = viewModelScope.launch {
        store.updateInt(SettingsDataStore.Keys.BUBBLE_CORNER, dp)
    }

    fun setChatFontSize(sp: Int) = viewModelScope.launch {
        store.updateInt(SettingsDataStore.Keys.CHAT_FONT_SIZE, sp)
    }

    fun setShowChatAvatars(enabled: Boolean) = viewModelScope.launch {
        store.updateBoolean(SettingsDataStore.Keys.SHOW_AVATARS, enabled)
    }

    fun setSwipeToReply(enabled: Boolean) = viewModelScope.launch {
        store.updateBoolean(SettingsDataStore.Keys.SWIPE_REPLY, enabled)
    }

    fun setShowDeletedBadge(enabled: Boolean) = viewModelScope.launch {
        store.updateBoolean(SettingsDataStore.Keys.SHOW_DELETED_BADGE, enabled)
    }

    fun setShowEditedBadge(enabled: Boolean) = viewModelScope.launch {
        store.updateBoolean(SettingsDataStore.Keys.SHOW_EDITED_BADGE, enabled)
    }

    fun setAutoPlayGifs(policy: AutoPlayPolicy) = viewModelScope.launch {
        store.updateString(SettingsDataStore.Keys.AUTOPLAY_GIFS, policy.name)
    }

    fun setAutoPlayVideos(policy: AutoPlayPolicy) = viewModelScope.launch {
        store.updateString(SettingsDataStore.Keys.AUTOPLAY_VIDEOS, policy.name)
    }

    fun setAutoDownloadWifi(enabled: Boolean) = viewModelScope.launch {
        store.updateBoolean(SettingsDataStore.Keys.AUTO_DL_WIFI, enabled)
    }

    fun setAutoDownloadMobile(enabled: Boolean) = viewModelScope.launch {
        store.updateBoolean(SettingsDataStore.Keys.AUTO_DL_MOBILE, enabled)
    }

    fun setMediaCacheLimitMb(mb: Int) = viewModelScope.launch {
        store.updateInt(SettingsDataStore.Keys.CACHE_LIMIT_MB, mb)
        telegram.optimizeTdlibStorage(mb)
        refreshCacheMetrics()
    }

    fun purgeAllCache() = viewModelScope.launch {
        val cleared = lightweight.clearAppImageAndTempCache()
        telegram.optimizeTdlibStorage(0)
        refreshCacheMetrics()
        _statusBanner.value = "Kesh tozalandi (${lightweight.formatBytes(cleared)})"
    }

    fun setNotificationsEnabled(enabled: Boolean) = viewModelScope.launch {
        store.updateBoolean(SettingsDataStore.Keys.NOTIFS_ENABLED, enabled)
    }

    fun setShowNotificationPreview(enabled: Boolean) = viewModelScope.launch {
        store.updateBoolean(SettingsDataStore.Keys.NOTIF_PREVIEW, enabled)
    }

    fun setNotificationSound(enabled: Boolean) = viewModelScope.launch {
        store.updateBoolean(SettingsDataStore.Keys.NOTIF_SOUND, enabled)
    }

    fun setNotificationVibration(enabled: Boolean) = viewModelScope.launch {
        store.updateBoolean(SettingsDataStore.Keys.NOTIF_VIBRATION, enabled)
    }

    fun setSuppressNotificationsInGhost(enabled: Boolean) = viewModelScope.launch {
        store.updateBoolean(SettingsDataStore.Keys.SUPPRESS_NOTIF_GHOST, enabled)
    }

    fun setTdlibLogLevel(level: Int) = viewModelScope.launch {
        store.updateInt(SettingsDataStore.Keys.TDLIB_LOG_LEVEL, level)
    }

    fun setShowRawDiagnostics(enabled: Boolean) = viewModelScope.launch {
        store.updateBoolean(SettingsDataStore.Keys.RAW_DIAGNOSTICS, enabled)
    }

    fun setEnableSecretChats(enabled: Boolean) = viewModelScope.launch {
        store.updateBoolean(SettingsDataStore.Keys.SECRET_CHATS, enabled)
    }

    fun setCompactHeaderMode(enabled: Boolean) = viewModelScope.launch {
        store.updateBoolean(SettingsDataStore.Keys.COMPACT_HEADER, enabled)
    }

    fun logOutTelegram() {
        telegram.logOut()
    }

    fun resetApiCredentials() {
        telegram.resetApiCredentials()
    }
}
