package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.custom.components.PinLockScreen
import com.example.custom.core.AuthStep
import com.example.custom.core.ChatKind
import com.example.custom.core.MainViewModel
import com.example.custom.privacy.PrivacyEngine
import com.example.custom.settings.AdvancedSettingsScreen
import com.example.custom.settings.SettingsViewModel
import com.example.custom.themes.PuregramThemeWrapper
import com.example.custom.themes.ThemeEngine
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.ChatsListScreen
import com.example.ui.screens.HiddenVaultScreen
import com.example.ui.screens.TelegramAuthScreen
import kotlinx.serialization.Serializable

@Serializable
sealed interface PuregramRoute {
    @Serializable data object Chats : PuregramRoute
    @Serializable data class ChatDetail(val chatId: Long) : PuregramRoute
    @Serializable data object Settings : PuregramRoute
    @Serializable data object HiddenVault : PuregramRoute
}

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val mainVm: MainViewModel = viewModel()
            val settings by mainVm.settings.collectAsStateWithLifecycle()
            val themes by mainVm.themes.collectAsStateWithLifecycle()
            val perChatThemes by mainVm.perChatThemes.collectAsStateWithLifecycle()
            val authStep by mainVm.authStep.collectAsStateWithLifecycle()
            val connectionStatus by mainVm.connectionStatus.collectAsStateWithLifecycle()
            val chats by mainVm.chats.collectAsStateWithLifecycle()
            val activeMessages by mainVm.activeMessages.collectAsStateWithLifecycle()
            val hiddenChats by mainVm.hiddenChats.collectAsStateWithLifecycle()
            val lastError by mainVm.lastError.collectAsStateWithLifecycle()
            val isAppLocked by mainVm.isAppLocked.collectAsStateWithLifecycle()
            val pinError by mainVm.pinError.collectAsStateWithLifecycle()

            val navController = rememberNavController()
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentRouteStr = backStackEntry?.destination?.route.orEmpty()

            var vaultUnlocked by remember { mutableStateOf(false) }
            var showVaultPinGate by remember { mutableStateOf(false) }

            val notifLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { /* gracefully handled regardless of grant/deny */ }

            LaunchedEffect(authStep, settings.notificationsEnabled) {
                if (authStep is AuthStep.Ready &&
                    settings.notificationsEnabled &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ) {
                    val granted = ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!granted) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }

            // Compute active chat & per-chat theme override
            val activeChatIdArg = remember(backStackEntry) {
                backStackEntry?.arguments?.getLong("chatId")?.takeIf { it != 0L }
            }
            val activeChat = remember(chats, activeChatIdArg) {
                chats.firstOrNull { it.id == activeChatIdArg }
            }
            val hiddenIds = remember(hiddenChats) { hiddenChats.map { it.chatId }.toSet() }
            val isViewingHiddenOrSecret = currentRouteStr.contains("HiddenVault") ||
                (activeChatIdArg != null && (activeChatIdArg in hiddenIds || activeChat?.kind == ChatKind.SECRET))

            // Real Screenshot Protection via FLAG_SECURE
            val flagSecure = PrivacyEngine.shouldEnableFlagSecure(settings, isViewingHiddenOrSecret)
            LaunchedEffect(flagSecure) {
                if (flagSecure) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            val perChatThemeId = remember(perChatThemes, activeChatIdArg) {
                activeChatIdArg?.let { id -> perChatThemes.firstOrNull { it.chatId == id }?.themeId }
            }
            val globalTheme = themes.firstOrNull { it.id == settings.activeThemeId }
                ?: ThemeEngine.builtInThemes().first()
            val effectiveTheme = perChatThemeId?.let { id -> themes.firstOrNull { it.id == id } } ?: globalTheme

            PuregramThemeWrapper(
                themeEntity = effectiveTheme,
                themeMode = settings.themeMode,
                fontKeyOverride = if (perChatThemeId != null) effectiveTheme.fontKey else settings.selectedFontKey
            ) {
                val bioAvailable = remember { PrivacyEngine.canUseBiometrics(this@MainActivity) }

                when {
                    isAppLocked -> {
                        LaunchedEffect(Unit) {
                            if (settings.biometricLockEnabled && bioAvailable) {
                                PrivacyEngine.promptBiometricUnlock(
                                    activity = this@MainActivity,
                                    title = "Puregram himoyasi",
                                    subtitle = "Ilovani ochish uchun biometrik tasdiqlang",
                                    negativeButtonText = "PIN ishlatish",
                                    onSuccess = { mainVm.unlockViaBiometric() },
                                    onError = {}
                                )
                            }
                        }
                        PinLockScreen(
                            title = "Puregram qulflangan",
                            subtitle = "Davom etish uchun 4 xonali PIN kiriting",
                            biometricAvailable = settings.biometricLockEnabled && bioAvailable,
                            errorMessage = pinError,
                            onPinEntered = { mainVm.tryUnlockWithPin(it) },
                            onBiometricRequest = {
                                PrivacyEngine.promptBiometricUnlock(
                                    activity = this@MainActivity,
                                    title = "Puregram himoyasi",
                                    subtitle = "Ilovani ochish uchun tasdiqlang",
                                    negativeButtonText = "Bekor qilish",
                                    onSuccess = { mainVm.unlockViaBiometric() },
                                    onError = {}
                                )
                            }
                        )
                    }

                    showVaultPinGate -> {
                        var vaultError by remember { mutableStateOf<String?>(null) }
                        PinLockScreen(
                            title = "Yashirin chatlar (Vault)",
                            subtitle = "Yashirin chatlarni ochish uchun PIN kiriting",
                            biometricAvailable = settings.biometricLockEnabled && bioAvailable,
                            errorMessage = vaultError,
                            onPinEntered = { pin ->
                                if (mainVm.vault.verifyPin(pin)) {
                                    vaultUnlocked = true
                                    showVaultPinGate = false
                                    navController.navigate(PuregramRoute.HiddenVault)
                                } else {
                                    vaultError = "PIN noto'g'ri"
                                }
                            },
                            onBiometricRequest = {
                                PrivacyEngine.promptBiometricUnlock(
                                    activity = this@MainActivity,
                                    title = "Yashirin chatlar",
                                    subtitle = "Kirish uchun tasdiqlang",
                                    negativeButtonText = "PIN ishlatish",
                                    onSuccess = {
                                        vaultUnlocked = true
                                        showVaultPinGate = false
                                        navController.navigate(PuregramRoute.HiddenVault)
                                    },
                                    onError = {}
                                )
                            },
                            onCancel = { showVaultPinGate = false }
                        )
                    }

                    authStep !is AuthStep.Ready -> {
                        TelegramAuthScreen(
                            authStep = authStep,
                            lastError = lastError,
                            onClearError = { mainVm.telegram.clearError() },
                            onSubmitApiCredentials = { id, hash ->
                                mainVm.telegram.startWithApiCredentials(id, hash, persist = true)
                            },
                            onSubmitPhone = { mainVm.telegram.submitPhoneNumber(it) },
                            onRequestQr = { mainVm.telegram.requestQrAuth() },
                            onSubmitCode = { mainVm.telegram.submitAuthCode(it) },
                            onSubmitPassword = { mainVm.telegram.submitAuthPassword(it) },
                            onResetApiCredentials = { mainVm.telegram.resetApiCredentials() }
                        )
                    }

                    else -> {
                        val animMs = mainVm.lightweightEngine.animationDurationMs(settings)
                        NavHost(
                            navController = navController,
                            startDestination = PuregramRoute.Chats,
                            enterTransition = { fadeIn(animationSpec = tween(animMs)) },
                            exitTransition = { fadeOut(animationSpec = tween(animMs)) },
                            popEnterTransition = { fadeIn(animationSpec = tween(animMs)) },
                            popExitTransition = { fadeOut(animationSpec = tween(animMs)) }
                        ) {
                            composable<PuregramRoute.Chats> {
                                ChatsListScreen(
                                    chats = chats,
                                    hiddenChatIds = hiddenIds,
                                    settings = settings,
                                    connectionStatus = connectionStatus,
                                    onToggleGhostMode = mainVm::toggleGhostMode,
                                    onLockApp = mainVm::lockAppNow,
                                    onOpenChat = { chatId ->
                                        navController.navigate(PuregramRoute.ChatDetail(chatId))
                                    },
                                    onHideChat = mainVm::hideChat,
                                    onCreateSecretChat = { userId ->
                                        mainVm.telegram.createSecretChat(userId) { newChatId ->
                                            navController.navigate(PuregramRoute.ChatDetail(newChatId))
                                        }
                                    },
                                    onSearch = mainVm.telegram::searchChats,
                                    onRefresh = { mainVm.telegram.refreshChats(60) },
                                    onOpenSettings = { navController.navigate(PuregramRoute.Settings) },
                                    onOpenHiddenVault = {
                                        if (settings.pinLockEnabled && mainVm.vault.hasPin() && !vaultUnlocked) {
                                            showVaultPinGate = true
                                        } else {
                                            navController.navigate(PuregramRoute.HiddenVault)
                                        }
                                    }
                                )
                            }

                            composable<PuregramRoute.ChatDetail> { entry ->
                                val route = entry.toRoute<PuregramRoute.ChatDetail>()
                                val chatObj = chats.firstOrNull { it.id == route.chatId }
                                val historyFlow = remember(route.chatId) {
                                    mainVm.observeHistoryForChat(route.chatId)
                                }
                                val historyArchive by historyFlow.collectAsStateWithLifecycle(initialValue = emptyList())
                                val chatThemeId = perChatThemes.firstOrNull { it.chatId == route.chatId }?.themeId

                                DisposableEffect(route.chatId) {
                                    mainVm.telegram.openChat(route.chatId)
                                    onDispose {
                                        mainVm.telegram.closeChat(route.chatId)
                                    }
                                }

                                ChatDetailScreen(
                                    chat = chatObj,
                                    chatId = route.chatId,
                                    messages = activeMessages,
                                    historyArchive = historyArchive,
                                    settings = settings,
                                    allThemes = themes,
                                    assignedThemeId = chatThemeId,
                                    onBack = { navController.popBackStack() },
                                    onToggleGhostMode = mainVm::toggleGhostMode,
                                    onTyping = { mainVm.telegram.notifyTyping(route.chatId) },
                                    onSendText = { text, replyId ->
                                        mainVm.telegram.sendTextMessage(route.chatId, text, replyId)
                                    },
                                    onSendPhoto = { path, caption ->
                                        mainVm.telegram.sendPhotoMessage(route.chatId, path, caption)
                                    },
                                    onEditMessage = { msgId, newText ->
                                        mainVm.telegram.editTextMessage(route.chatId, msgId, newText)
                                    },
                                    onDeleteMessage = { msgId, revoke ->
                                        mainVm.telegram.deleteMessage(route.chatId, msgId, revoke)
                                    },
                                    onDownloadMedia = { fileId ->
                                        mainVm.telegram.requestFileDownload(fileId, priority = 16)
                                    },
                                    onAssignPerChatTheme = { themeId ->
                                        mainVm.assignPerChatTheme(route.chatId, themeId)
                                    }
                                )
                            }

                            composable<PuregramRoute.Settings> {
                                val settingsVm: SettingsViewModel = viewModel()
                                AdvancedSettingsScreen(
                                    viewModel = settingsVm,
                                    onBack = { navController.popBackStack() },
                                    onOpenHiddenVault = {
                                        if (settings.pinLockEnabled && mainVm.vault.hasPin() && !vaultUnlocked) {
                                            showVaultPinGate = true
                                        } else {
                                            navController.navigate(PuregramRoute.HiddenVault)
                                        }
                                    }
                                )
                            }

                            composable<PuregramRoute.HiddenVault> {
                                HiddenVaultScreen(
                                    hiddenChats = hiddenChats,
                                    onBack = { navController.popBackStack() },
                                    onOpenChat = { chatId ->
                                        navController.navigate(PuregramRoute.ChatDetail(chatId))
                                    },
                                    onUnhideChat = mainVm::unhideChat
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
