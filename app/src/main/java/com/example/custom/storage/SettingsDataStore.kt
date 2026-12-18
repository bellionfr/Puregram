package com.example.custom.storage

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "puregram_settings")

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class AnimationMode { FULL, REDUCED, OFF }
enum class ScreenshotProtectionMode { OFF, HIDDEN_ONLY, ALWAYS }
enum class AutoPlayPolicy { ALWAYS, WIFI_ONLY, NEVER }

data class PuregramSettings(
    // 1. Umumiy (General)
    val startTab: String = "all", // "all", "unread", "channels"
    val hideNumericId: Boolean = false,
    val confirmBeforeMediaSend: Boolean = true,
    val use24HourTime: Boolean = true,
    // 2. Maxfiylik (Privacy)
    val ghostModeEnabled: Boolean = false,
    val ghostSuppressOnline: Boolean = true,
    val ghostBlockReadReceipts: Boolean = true,
    val ghostBlockTyping: Boolean = true,
    val ghostReadOnReply: Boolean = true,
    val pinLockEnabled: Boolean = false,
    val biometricLockEnabled: Boolean = false,
    val screenshotProtectionMode: ScreenshotProtectionMode = ScreenshotProtectionMode.HIDDEN_ONLY,
    val saveDeletedMessages: Boolean = true,
    val saveEditedHistory: Boolean = true,
    // 3. Ishlash tezligi (Performance / Lightweight Engine)
    val animationMode: AnimationMode = AnimationMode.FULL,
    val lightweightStartup: Boolean = true,
    val backgroundPrefetch: Boolean = true,
    val maxConcurrentDownloads: Int = 2,
    // 4. Tashqi ko'rinish (Appearance)
    val themeMode: ThemeMode = ThemeMode.DARK,
    val activeThemeId: String = "pure_midnight",
    val selectedFontKey: String = "plus_jakarta",
    // 5. Chatlar (Chats)
    val bubbleCornerRadiusDp: Int = 18,
    val chatFontSizeSp: Int = 15,
    val showChatAvatars: Boolean = true,
    val swipeToReply: Boolean = true,
    val showDeletedBadge: Boolean = true,
    val showEditedBadge: Boolean = true,
    // 6. Media
    val autoplayGifs: AutoPlayPolicy = AutoPlayPolicy.WIFI_ONLY,
    val autoplayVideos: AutoPlayPolicy = AutoPlayPolicy.WIFI_ONLY,
    val autoDownloadWifi: Boolean = true,
    val autoDownloadMobile: Boolean = false,
    val mediaCacheLimitMb: Int = 512,
    // 7. Bildirishnomalar (Notifications)
    val notificationsEnabled: Boolean = true,
    val showNotificationPreview: Boolean = true,
    val notificationSound: Boolean = true,
    val notificationVibration: Boolean = true,
    val suppressNotificationsInGhost: Boolean = false,
    // 8. Eksperimental (Experimental)
    val tdlibLogLevel: Int = 1, // 0=FATAL, 1=ERROR, 2=WARN
    val showRawDiagnostics: Boolean = false,
    val enableSecretChatsSupport: Boolean = true,
    val compactHeaderMode: Boolean = false
)

class SettingsDataStore(private val context: Context) {

    val settingsFlow: Flow<PuregramSettings> = context.settingsDataStore.data.map { prefs ->
        PuregramSettings(
            startTab = prefs[Keys.START_TAB] ?: "all",
            hideNumericId = prefs[Keys.HIDE_NUMERIC_ID] ?: false,
            confirmBeforeMediaSend = prefs[Keys.CONFIRM_MEDIA_SEND] ?: true,
            use24HourTime = prefs[Keys.USE_24H_TIME] ?: true,
            ghostModeEnabled = prefs[Keys.GHOST_MODE] ?: false,
            ghostSuppressOnline = prefs[Keys.GHOST_ONLINE] ?: true,
            ghostBlockReadReceipts = prefs[Keys.GHOST_READ] ?: true,
            ghostBlockTyping = prefs[Keys.GHOST_TYPING] ?: true,
            ghostReadOnReply = prefs[Keys.GHOST_READ_ON_REPLY] ?: true,
            pinLockEnabled = prefs[Keys.PIN_LOCK] ?: false,
            biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK] ?: false,
            screenshotProtectionMode = prefs[Keys.SCREENSHOT_MODE]
                ?.let { runCatching { ScreenshotProtectionMode.valueOf(it) }.getOrNull() }
                ?: ScreenshotProtectionMode.HIDDEN_ONLY,
            saveDeletedMessages = prefs[Keys.SAVE_DELETED] ?: true,
            saveEditedHistory = prefs[Keys.SAVE_EDITED] ?: true,
            animationMode = prefs[Keys.ANIMATION_MODE]
                ?.let { runCatching { AnimationMode.valueOf(it) }.getOrNull() }
                ?: AnimationMode.FULL,
            lightweightStartup = prefs[Keys.LIGHTWEIGHT_STARTUP] ?: true,
            backgroundPrefetch = prefs[Keys.BACKGROUND_PREFETCH] ?: true,
            maxConcurrentDownloads = (prefs[Keys.MAX_DOWNLOADS] ?: 2).coerceIn(1, 4),
            themeMode = prefs[Keys.THEME_MODE]
                ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.DARK,
            activeThemeId = prefs[Keys.ACTIVE_THEME_ID] ?: "pure_midnight",
            selectedFontKey = prefs[Keys.SELECTED_FONT] ?: "plus_jakarta",
            bubbleCornerRadiusDp = (prefs[Keys.BUBBLE_CORNER] ?: 18).coerceIn(6, 28),
            chatFontSizeSp = (prefs[Keys.CHAT_FONT_SIZE] ?: 15).coerceIn(12, 22),
            showChatAvatars = prefs[Keys.SHOW_AVATARS] ?: true,
            swipeToReply = prefs[Keys.SWIPE_REPLY] ?: true,
            showDeletedBadge = prefs[Keys.SHOW_DELETED_BADGE] ?: true,
            showEditedBadge = prefs[Keys.SHOW_EDITED_BADGE] ?: true,
            autoplayGifs = prefs[Keys.AUTOPLAY_GIFS]
                ?.let { runCatching { AutoPlayPolicy.valueOf(it) }.getOrNull() }
                ?: AutoPlayPolicy.WIFI_ONLY,
            autoplayVideos = prefs[Keys.AUTOPLAY_VIDEOS]
                ?.let { runCatching { AutoPlayPolicy.valueOf(it) }.getOrNull() }
                ?: AutoPlayPolicy.WIFI_ONLY,
            autoDownloadWifi = prefs[Keys.AUTO_DL_WIFI] ?: true,
            autoDownloadMobile = prefs[Keys.AUTO_DL_MOBILE] ?: false,
            mediaCacheLimitMb = prefs[Keys.CACHE_LIMIT_MB] ?: 512,
            notificationsEnabled = prefs[Keys.NOTIFS_ENABLED] ?: true,
            showNotificationPreview = prefs[Keys.NOTIF_PREVIEW] ?: true,
            notificationSound = prefs[Keys.NOTIF_SOUND] ?: true,
            notificationVibration = prefs[Keys.NOTIF_VIBRATION] ?: true,
            suppressNotificationsInGhost = prefs[Keys.SUPPRESS_NOTIF_GHOST] ?: false,
            tdlibLogLevel = (prefs[Keys.TDLIB_LOG_LEVEL] ?: 1).coerceIn(0, 2),
            showRawDiagnostics = prefs[Keys.RAW_DIAGNOSTICS] ?: false,
            enableSecretChatsSupport = prefs[Keys.SECRET_CHATS] ?: true,
            compactHeaderMode = prefs[Keys.COMPACT_HEADER] ?: false
        )
    }

    suspend fun updateBoolean(key: Preferences.Key<Boolean>, value: Boolean) {
        context.settingsDataStore.edit { it[key] = value }
    }

    suspend fun updateInt(key: Preferences.Key<Int>, value: Int) {
        context.settingsDataStore.edit { it[key] = value }
    }

    suspend fun updateString(key: Preferences.Key<String>, value: String) {
        context.settingsDataStore.edit { it[key] = value }
    }

    object Keys {
        val START_TAB = stringPreferencesKey("start_tab")
        val HIDE_NUMERIC_ID = booleanPreferencesKey("hide_numeric_id")
        val CONFIRM_MEDIA_SEND = booleanPreferencesKey("confirm_media_send")
        val USE_24H_TIME = booleanPreferencesKey("use_24h_time")

        val GHOST_MODE = booleanPreferencesKey("ghost_mode")
        val GHOST_ONLINE = booleanPreferencesKey("ghost_online")
        val GHOST_READ = booleanPreferencesKey("ghost_read")
        val GHOST_TYPING = booleanPreferencesKey("ghost_typing")
        val GHOST_READ_ON_REPLY = booleanPreferencesKey("ghost_read_on_reply")
        val PIN_LOCK = booleanPreferencesKey("pin_lock")
        val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock")
        val SCREENSHOT_MODE = stringPreferencesKey("screenshot_mode")
        val SAVE_DELETED = booleanPreferencesKey("save_deleted")
        val SAVE_EDITED = booleanPreferencesKey("save_edited")

        val ANIMATION_MODE = stringPreferencesKey("animation_mode")
        val LIGHTWEIGHT_STARTUP = booleanPreferencesKey("lightweight_startup")
        val BACKGROUND_PREFETCH = booleanPreferencesKey("background_prefetch")
        val MAX_DOWNLOADS = intPreferencesKey("max_downloads")

        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACTIVE_THEME_ID = stringPreferencesKey("active_theme_id")
        val SELECTED_FONT = stringPreferencesKey("selected_font")

        val BUBBLE_CORNER = intPreferencesKey("bubble_corner")
        val CHAT_FONT_SIZE = intPreferencesKey("chat_font_size")
        val SHOW_AVATARS = booleanPreferencesKey("show_avatars")
        val SWIPE_REPLY = booleanPreferencesKey("swipe_reply")
        val SHOW_DELETED_BADGE = booleanPreferencesKey("show_deleted_badge")
        val SHOW_EDITED_BADGE = booleanPreferencesKey("show_edited_badge")

        val AUTOPLAY_GIFS = stringPreferencesKey("autoplay_gifs")
        val AUTOPLAY_VIDEOS = stringPreferencesKey("autoplay_videos")
        val AUTO_DL_WIFI = booleanPreferencesKey("auto_dl_wifi")
        val AUTO_DL_MOBILE = booleanPreferencesKey("auto_dl_mobile")
        val CACHE_LIMIT_MB = intPreferencesKey("cache_limit_mb")

        val NOTIFS_ENABLED = booleanPreferencesKey("notifs_enabled")
        val NOTIF_PREVIEW = booleanPreferencesKey("notif_preview")
        val NOTIF_SOUND = booleanPreferencesKey("notif_sound")
        val NOTIF_VIBRATION = booleanPreferencesKey("notif_vibration")
        val SUPPRESS_NOTIF_GHOST = booleanPreferencesKey("suppress_notif_ghost")

        val TDLIB_LOG_LEVEL = intPreferencesKey("tdlib_log_level")
        val RAW_DIAGNOSTICS = booleanPreferencesKey("raw_diagnostics")
        val SECRET_CHATS = booleanPreferencesKey("secret_chats")
        val COMPACT_HEADER = booleanPreferencesKey("compact_header")
    }
}
