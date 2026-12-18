package com.example.custom.core

import android.app.Application
import com.example.custom.performance.LightweightEngine
import com.example.custom.storage.PuregramDatabase
import com.example.custom.storage.SecureVault
import com.example.custom.storage.SettingsDataStore
import com.example.custom.themes.ThemeEngine

class PuregramContainer(application: Application) {
    val database: PuregramDatabase = PuregramDatabase.getInstance(application)
    val vault: SecureVault = SecureVault(application)
    val settingsStore: SettingsDataStore = SettingsDataStore(application)
    val lightweightEngine: LightweightEngine = LightweightEngine(application)
    val themeEngine: ThemeEngine = ThemeEngine(
        themeDao = database.customThemeDao(),
        perChatThemeDao = database.perChatThemeDao()
    )
    val telegramManager: TelegramClientManager = TelegramClientManager(
        context = application,
        vault = vault,
        settingsStore = settingsStore,
        historyDao = database.messageHistoryDao(),
        lightweightEngine = lightweightEngine
    )
}

class PuregramApplication : Application() {
    lateinit var container: PuregramContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = PuregramContainer(this)
    }
}
