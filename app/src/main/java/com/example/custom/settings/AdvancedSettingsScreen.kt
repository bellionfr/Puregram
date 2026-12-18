package com.example.custom.settings

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.custom.components.ThemePreviewCard
import com.example.custom.privacy.PrivacyEngine
import com.example.custom.storage.AnimationMode
import com.example.custom.storage.AutoPlayPolicy
import com.example.custom.storage.CustomThemeEntity
import com.example.custom.storage.ScreenshotProtectionMode
import com.example.custom.storage.ThemeMode
import com.example.custom.themes.PuregramFonts
import com.example.custom.themes.ThemeEngine

enum class SettingsCategory(
    val title: String,
    val subtitle: String,
    val icon: ImageVector
) {
    GENERAL("Umumiy", "Hisob, start ekrani, ID yashirish va vaqt", Icons.Default.Tune),
    PRIVACY("Maxfiylik", "Ghost Mode, PIN/Biometrika, Yashirin chatlar, Tarix", Icons.Default.Lock),
    PERFORMANCE("Ishlash tezligi", "Lightweight Engine, animatsiya va xotira", Icons.Default.Speed),
    APPEARANCE("Tashqi ko'rinish", "Bepul mavzular, ranglar, shrift va import/export", Icons.Default.Palette),
    CHATS("Chatlar", "Xabar o'lchami, burchaklar, swipe va tarix belgilari", Icons.AutoMirrored.Filled.Chat),
    MEDIA("Media", "Auto-play, auto-yuklash va kesh boshqaruvi", Icons.Default.PermMedia),
    NOTIFICATIONS("Bildirishnomalar", "Preview maxfiyligi, ovoz va Ghost sukunati", Icons.Default.Notifications),
    EXPERIMENTAL("Eksperimental funksiyalar", "TDLib diagnostika, Secret Chat va ixcham sarlavha", Icons.Default.Science)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdvancedSettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onOpenHiddenVault: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val themes by viewModel.themes.collectAsStateWithLifecycle()
    val hiddenChats by viewModel.hiddenChats.collectAsStateWithLifecycle()
    val historyCount by viewModel.historyCount.collectAsStateWithLifecycle()
    val cacheMetrics by viewModel.cacheMetrics.collectAsStateWithLifecycle()
    val tdlibBytes by viewModel.tdlibBytes.collectAsStateWithLifecycle()
    val hasPin by viewModel.hasPinConfigured.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnosticsLog.collectAsStateWithLifecycle()
    val banner by viewModel.statusBanner.collectAsStateWithLifecycle()

    var selectedCategory by remember { mutableStateOf<SettingsCategory?>(null) }
    var showPinSetupDialog by remember { mutableStateOf(false) }
    var editingTheme by remember { mutableStateOf<CustomThemeEntity?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }
    var pendingExportText by remember { mutableStateOf<String?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(banner) {
        banner?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearBanner()
        }
    }

    val importDocumentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val raw = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (raw != null && viewModel.importThemeText(raw, "Imported File Theme")) {
                Toast.makeText(context, "Mavzu import qilindi!", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Faylni o'qib bo'lmadi.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val exportDocumentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val content = pendingExportText
        pendingExportText = null
        if (uri != null && content != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(content) }
            }
            Toast.makeText(context, "Mavzu eksport qilindi!", Toast.LENGTH_SHORT).show()
        }
    }

    BackHandler {
        if (selectedCategory != null) {
            selectedCategory = null
        } else {
            onBack()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(selectedCategory?.title ?: "Puregram Sozlamalar")
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (selectedCategory != null) selectedCategory = null else onBack()
                        },
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Orqaga")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (selectedCategory == null) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = currentUser?.fullName ?: "Puregram Foydalanuvchisi",
                                style = MaterialTheme.typography.titleMedium
                            )
                            val idText = currentUser?.let { PrivacyEngine.maskNumericId(it.id, settings) } ?: "—"
                            Text(
                                text = "${currentUser?.phoneNumber.orEmpty()} • ID: $idText",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                items(SettingsCategory.entries) { category ->
                    Card(
                        onClick = {
                            selectedCategory = category
                            if (category == SettingsCategory.PERFORMANCE || category == SettingsCategory.MEDIA) {
                                viewModel.refreshCacheMetrics()
                            }
                        },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_cat_${category.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = category.icon,
                                    contentDescription = category.title,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(category.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    category.subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (selectedCategory!!) {
                    SettingsCategory.GENERAL -> {
                        item {
                            SectionLabel("Start ekrani")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("all" to "Barchasi", "unread" to "O'qilmagan", "channels" to "Kanallar").forEach { (key, label) ->
                                    FilterChip(
                                        selected = settings.startTab == key,
                                        onClick = { viewModel.setStartTab(key) },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }
                        item {
                            SettingToggleRow(
                                title = "Hide ID (Raqamli ID ni yashirish)",
                                subtitle = "Profil va chat sarlavhalarida Telegram ID ni yashiradi (server protokolidagi ID o'zgarmaydi)",
                                checked = settings.hideNumericId,
                                onCheckedChange = viewModel::setHideNumericId
                            )
                        }
                        item {
                            SettingToggleRow(
                                title = "Media yuborishdan oldin tasdiqlash",
                                subtitle = "Tasodifiy rasm yuborilishining oldini oladi",
                                checked = settings.confirmBeforeMediaSend,
                                onCheckedChange = viewModel::setConfirmBeforeMediaSend
                            )
                        }
                        item {
                            SettingToggleRow(
                                title = "24 soatlik vaqt formati",
                                subtitle = "Xabar vaqtini HH:mm formatida ko'rsatish",
                                checked = settings.use24HourTime,
                                onCheckedChange = viewModel::setUse24HourTime
                            )
                        }
                        item {
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = viewModel::logOutTelegram,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Telegram hisobidan chiqish (Log Out)")
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = viewModel::resetApiCredentials,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("API ID / API Hash ni qayta sozlash")
                            }
                        }
                    }

                    SettingsCategory.PRIVACY -> {
                        item {
                            SectionLabel("Ghost Mode (Ko'rinmas rejim)")
                            SettingToggleRow(
                                title = "Ghost Mode",
                                subtitle = "Online, o'qilganlik va yozish statuslarini nazorat qilish",
                                checked = settings.ghostModeEnabled,
                                onCheckedChange = viewModel::setGhostMode
                            )
                        }
                        item {
                            SettingToggleRow(
                                title = "Online statusni yashirish",
                                subtitle = "TDLib ga doim offline signalini yuboradi",
                                checked = settings.ghostSuppressOnline,
                                enabled = settings.ghostModeEnabled,
                                onCheckedChange = viewModel::setGhostSuppressOnline
                            )
                        }
                        item {
                            SettingToggleRow(
                                title = "Read Receipt ni bloklash",
                                subtitle = "Chat ochilganda xabarlarni o'qilgan deb belgilamaydi",
                                checked = settings.ghostBlockReadReceipts,
                                enabled = settings.ghostModeEnabled,
                                onCheckedChange = viewModel::setGhostBlockReadReceipts
                            )
                        }
                        item {
                            SettingToggleRow(
                                title = "Javob yozganda o'qilgan deb belgilash",
                                subtitle = "Ghost Mode da faqat javob yuborilganida read receipt jo'natadi",
                                checked = settings.ghostReadOnReply,
                                enabled = settings.ghostModeEnabled && settings.ghostBlockReadReceipts,
                                onCheckedChange = viewModel::setGhostReadOnReply
                            )
                        }
                        item {
                            SettingToggleRow(
                                title = "Yozish (Typing...) statusini bloklash",
                                subtitle = "Matn terayotganingizni boshqalarga ko'rsatmaydi",
                                checked = settings.ghostBlockTyping,
                                enabled = settings.ghostModeEnabled,
                                onCheckedChange = viewModel::setGhostBlockTyping
                            )
                        }
                        item { HorizontalDivider() }
                        item {
                            SectionLabel("Qulf va Biometrika")
                            SettingToggleRow(
                                title = "PIN Lock himoyasi",
                                subtitle = if (hasPin) "4 xonali PBKDF2-SHA256 PIN o'rnatilgan" else "Ilova va yashirin chatlar uchun PIN o'rnatish",
                                checked = settings.pinLockEnabled && hasPin,
                                onCheckedChange = { enable ->
                                    if (enable) showPinSetupDialog = true else viewModel.disablePin()
                                }
                            )
                        }
                        item {
                            val bioAvailable = activity?.let { PrivacyEngine.canUseBiometrics(it) } == true
                            SettingToggleRow(
                                title = "Biometrik himoya (Barmoq izi / Yuz)",
                                subtitle = if (bioAvailable) "Qurilma biometriyasi bilan tezkor ochish" else "Qurilmada biometrika sozlanmagan",
                                checked = settings.biometricLockEnabled,
                                enabled = hasPin && bioAvailable,
                                onCheckedChange = viewModel::setBiometricLock
                            )
                        }
                        item {
                            SectionLabel("Screenshot himoyasi (FLAG_SECURE)")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    ScreenshotProtectionMode.OFF to "O'chiq",
                                    ScreenshotProtectionMode.HIDDEN_ONLY to "Faqat yashirin/Secret",
                                    ScreenshotProtectionMode.ALWAYS to "Doim yoqiq"
                                ).forEach { (mode, label) ->
                                    FilterChip(
                                        selected = settings.screenshotProtectionMode == mode,
                                        onClick = { viewModel.setScreenshotProtection(mode) },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }
                        item { HorizontalDivider() }
                        item {
                            SectionLabel("Xabarlar tarixi va Yashirin chatlar")
                            SettingToggleRow(
                                title = "O'chirilgan xabarlarni lokal saqlash",
                                subtitle = "Suhbatdosh o'chirgan xabarlarni mahalliy Room bazasida saqlaydi",
                                checked = settings.saveDeletedMessages,
                                onCheckedChange = viewModel::setSaveDeletedMessages
                            )
                            SettingToggleRow(
                                title = "Tahrirlangan xabarlar tarixini saqlash",
                                subtitle = "Xabar tahrirlanganda avvalgi matnini saqlab qoladi",
                                checked = settings.saveEditedHistory,
                                onCheckedChange = viewModel::setSaveEditedHistory
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(onClick = onOpenHiddenVault) {
                                    Text("Yashirin chatlar (${hiddenChats.size})")
                                }
                                OutlinedButton(onClick = viewModel::clearMessageHistory) {
                                    Text("Tarixni tozalash ($historyCount)")
                                }
                            }
                        }
                    }

                    SettingsCategory.PERFORMANCE -> {
                        item {
                            SectionLabel("Lightweight Engine")
                            Text("Animatsiyalar darajasi", style = MaterialTheme.typography.titleMedium)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    AnimationMode.FULL to "To'liq",
                                    AnimationMode.REDUCED to "Yengil",
                                    AnimationMode.OFF to "O'chiq"
                                ).forEach { (mode, label) ->
                                    FilterChip(
                                        selected = settings.animationMode == mode,
                                        onClick = { viewModel.setAnimationMode(mode) },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }
                        item {
                            SettingToggleRow(
                                title = "Tezkor start rejimi (Lightweight Startup)",
                                subtitle = "Ortiqcha vizual effektlarsiz tezkor ishga tushish",
                                checked = settings.lightweightStartup,
                                onCheckedChange = viewModel::setLightweightStartup
                            )
                            SettingToggleRow(
                                title = "Fon media prefetch",
                                subtitle = "Chat ochilganda medialarni oldindan yuklashni cheklash",
                                checked = settings.backgroundPrefetch,
                                onCheckedChange = viewModel::setBackgroundPrefetch
                            )
                        }
                        item {
                            Text("Bir vaqtdagi yuklash oqimlari: ${settings.maxConcurrentDownloads}")
                            Slider(
                                value = settings.maxConcurrentDownloads.toFloat(),
                                onValueChange = { viewModel.setMaxConcurrentDownloads(it.toInt()) },
                                valueRange = 1f..4f,
                                steps = 2
                            )
                        }
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Real xotira va kesh holati", style = MaterialTheme.typography.titleMedium)
                                    Text("Lokal kesh: ${viewModel.formatBytes(cacheMetrics.totalBytes)} / ${settings.mediaCacheLimitMb} MB")
                                    Text("TDLib ma'lumotlari: ${viewModel.formatBytes(tdlibBytes)}")
                                    LinearProgressIndicator(
                                        progress = { cacheMetrics.usageFraction },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Button(onClick = viewModel::purgeAllCache) {
                                        Text("Keshni darhol tozalash")
                                    }
                                }
                            }
                        }
                    }

                    SettingsCategory.APPEARANCE -> {
                        val activeTheme = themes.firstOrNull { it.id == settings.activeThemeId }
                            ?: ThemeEngine.builtInThemes().first()

                        item {
                            ThemePreviewCard(theme = activeTheme)
                        }
                        item {
                            SectionLabel("Rejim va Shriftlar")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    ThemeMode.SYSTEM to "Tizim",
                                    ThemeMode.LIGHT to "Kunduzgi",
                                    ThemeMode.DARK to "Tungi"
                                ).forEach { (mode, label) ->
                                    FilterChip(
                                        selected = settings.themeMode == mode,
                                        onClick = { viewModel.setThemeMode(mode) },
                                        label = { Text(label) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("Maxsus shrift", style = MaterialTheme.typography.labelMedium)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PuregramFonts.availableFonts.forEach { (key, label) ->
                                    FilterChip(
                                        selected = settings.selectedFontKey == key,
                                        onClick = { viewModel.selectFont(key) },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { editingTheme = activeTheme },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Ranglarni tahrirlash")
                                }
                                OutlinedButton(
                                    onClick = { showImportDialog = true },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Import")
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        pendingExportText = viewModel.exportThemeAttheme(activeTheme)
                                        exportDocumentLauncher.launch("${activeTheme.name.replace(" ", "_")}.attheme")
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Export .attheme")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val jsonText = viewModel.exportThemeJson(activeTheme)
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, jsonText)
                                        }
                                        context.startActivity(Intent.createChooser(intent, "Theme ulashish"))
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Ulashish (JSON)")
                                }
                            }
                        }
                        item { SectionLabel("Bepul Theme Kutubxonasi") }
                        items(themes, key = { it.id }) { theme ->
                            val selected = theme.id == settings.activeThemeId
                            Card(
                                onClick = { viewModel.selectTheme(theme) },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    else MaterialTheme.colorScheme.surface
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(ThemeEngine.parseHexColor(theme.primaryHex, MaterialTheme.colorScheme.primary))
                                            .border(2.dp, ThemeEngine.parseHexColor(theme.accentHex, MaterialTheme.colorScheme.secondary), CircleShape)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(theme.name, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "${theme.author} • ${if (theme.isDark) "Dark" else "Light"}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (!theme.isBuiltIn) {
                                        IconButton(onClick = { viewModel.deleteCustomTheme(theme.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "O'chirish")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    SettingsCategory.CHATS -> {
                        item {
                            Text("Xabar matni o'lchami: ${settings.chatFontSizeSp}sp")
                            Slider(
                                value = settings.chatFontSizeSp.toFloat(),
                                onValueChange = { viewModel.setChatFontSize(it.toInt()) },
                                valueRange = 12f..22f
                            )
                            Text("Xabar burchagi radiusi: ${settings.bubbleCornerRadiusDp}dp")
                            Slider(
                                value = settings.bubbleCornerRadiusDp.toFloat(),
                                onValueChange = { viewModel.setBubbleCornerRadius(it.toInt()) },
                                valueRange = 6f..28f
                            )
                        }
                        item {
                            SettingToggleRow(
                                title = "Chat avatarlarini ko'rsatish",
                                subtitle = "Chatlar ro'yxati va sarlavhalarda profil rasmlari",
                                checked = settings.showChatAvatars,
                                onCheckedChange = viewModel::setShowChatAvatars
                            )
                            SettingToggleRow(
                                title = "Tezkor javob (Reply) rejimi",
                                subtitle = "Xabar ustiga bosib tezkor javob tanlash",
                                checked = settings.swipeToReply,
                                onCheckedChange = viewModel::setSwipeToReply
                            )
                            SettingToggleRow(
                                title = "O'chirilgan xabar belgisini ko'rsatish",
                                subtitle = "Arxivlangan o'chirilgan xabarlarda belgi ko'rsatish",
                                checked = settings.showDeletedBadge,
                                onCheckedChange = viewModel::setShowDeletedBadge
                            )
                            SettingToggleRow(
                                title = "Tahrirlangan xabar tarixi belgisi",
                                subtitle = "Tahrirlangan xabarlarda avvalgi versiyalarni ochish imkoniyati",
                                checked = settings.showEditedBadge,
                                onCheckedChange = viewModel::setShowEditedBadge
                            )
                        }
                    }

                    SettingsCategory.MEDIA -> {
                        item {
                            SectionLabel("GIF avtomatik ijro")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AutoPlayPolicy.entries.forEach { policy ->
                                    FilterChip(
                                        selected = settings.autoplayGifs == policy,
                                        onClick = { viewModel.setAutoPlayGifs(policy) },
                                        label = { Text(policyLabel(policy)) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            SectionLabel("Video avtomatik ijro")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AutoPlayPolicy.entries.forEach { policy ->
                                    FilterChip(
                                        selected = settings.autoplayVideos == policy,
                                        onClick = { viewModel.setAutoPlayVideos(policy) },
                                        label = { Text(policyLabel(policy)) }
                                    )
                                }
                            }
                        }
                        item {
                            SettingToggleRow(
                                title = "Wi-Fi da media auto-yuklash",
                                subtitle = "Rasm va fayllarni Wi-Fi tarmog'ida avtomatik yuklash",
                                checked = settings.autoDownloadWifi,
                                onCheckedChange = viewModel::setAutoDownloadWifi
                            )
                            SettingToggleRow(
                                title = "Mobil internetda media auto-yuklash",
                                subtitle = "Trafikni tejash uchun o'chirib qo'yish tavsiya etiladi",
                                checked = settings.autoDownloadMobile,
                                onCheckedChange = viewModel::setAutoDownloadMobile
                            )
                        }
                        item {
                            SectionLabel("Media cache limiti")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(256, 512, 1024, 2048).forEach { mb ->
                                    FilterChip(
                                        selected = settings.mediaCacheLimitMb == mb,
                                        onClick = { viewModel.setMediaCacheLimitMb(mb) },
                                        label = { Text(if (mb >= 1024) "${mb / 1024} GB" else "$mb MB") }
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = viewModel::purgeAllCache) {
                                Text("Media keshini tozalash (${viewModel.formatBytes(cacheMetrics.totalBytes)})")
                            }
                        }
                    }

                    SettingsCategory.NOTIFICATIONS -> {
                        item {
                            SettingToggleRow(
                                title = "Bildirishnomalarni yoqish",
                                subtitle = "Yangi xabarlar haqida ogohlantirish",
                                checked = settings.notificationsEnabled,
                                onCheckedChange = viewModel::setNotificationsEnabled
                            )
                            SettingToggleRow(
                                title = "Xabar matnini bildirishnomada ko'rsatish",
                                subtitle = "O'chirilsa, faqat 'Yangi xabar' ko'rinadi",
                                checked = settings.showNotificationPreview,
                                enabled = settings.notificationsEnabled,
                                onCheckedChange = viewModel::setShowNotificationPreview
                            )
                            SettingToggleRow(
                                title = "Ovoz",
                                subtitle = "Bildirishnoma tovushi",
                                checked = settings.notificationSound,
                                enabled = settings.notificationsEnabled,
                                onCheckedChange = viewModel::setNotificationSound
                            )
                            SettingToggleRow(
                                title = "Vibratsiya",
                                subtitle = "Xabar kelganda tebranish",
                                checked = settings.notificationVibration,
                                enabled = settings.notificationsEnabled,
                                onCheckedChange = viewModel::setNotificationVibration
                            )
                            SettingToggleRow(
                                title = "Ghost Mode da bildirishnomalarni jim qilish",
                                subtitle = "Ko'rinmas rejimda ovoz va tebranishni to'xtatish",
                                checked = settings.suppressNotificationsInGhost,
                                onCheckedChange = viewModel::setSuppressNotificationsInGhost
                            )
                        }
                    }

                    SettingsCategory.EXPERIMENTAL -> {
                        item {
                            SettingToggleRow(
                                title = "Secret Chat qo'llab-quvvatlash",
                                subtitle = "End-to-End shifrlangan Secret Chat yaratish imkoniyati",
                                checked = settings.enableSecretChatsSupport,
                                onCheckedChange = viewModel::setEnableSecretChats
                            )
                            SettingToggleRow(
                                title = "Ixcham sarlavha rejimi",
                                subtitle = "Chatlar ro'yxati sarlavhasini ixchamlashtiradi",
                                checked = settings.compactHeaderMode,
                                onCheckedChange = viewModel::setCompactHeaderMode
                            )
                            SettingToggleRow(
                                title = "Xabarlarda texnik diagnostika",
                                subtitle = "Har bir xabar tagida TDLib msgId va turini ko'rsatish",
                                checked = settings.showRawDiagnostics,
                                onCheckedChange = viewModel::setShowRawDiagnostics
                            )
                        }
                        item {
                            SectionLabel("TDLib log darajasi")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(0 to "FATAL", 1 to "ERROR", 2 to "WARN").forEach { (lvl, label) ->
                                    FilterChip(
                                        selected = settings.tdlibLogLevel == lvl,
                                        onClick = { viewModel.setTdlibLogLevel(lvl) },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }
                        if (diagnostics.isNotEmpty()) {
                            item { SectionLabel("Jonli TDLib / Privacy hodisalari") }
                            items(diagnostics.reversed()) { line ->
                                Text(
                                    text = line,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPinSetupDialog) {
        var newPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinSetupDialog = false },
            title = { Text("4 xonali PIN o'rnatish") },
            text = {
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) newPin = it },
                    label = { Text("4 raqamli PIN") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    enabled = newPin.length == 4,
                    onClick = {
                        viewModel.configurePin(newPin)
                        showPinSetupDialog = false
                    }
                ) { Text("Saqlash") }
            },
            dismissButton = {
                TextButton(onClick = { showPinSetupDialog = false }) { Text("Bekor qilish") }
            }
        )
    }

    editingTheme?.let { target ->
        ThemeEditorDialog(
            initialTheme = target,
            onDismiss = { editingTheme = null },
            onSave = { saved ->
                viewModel.saveCustomTheme(saved)
                editingTheme = null
            }
        )
    }

    if (showImportDialog) {
        ThemeImportDialog(
            onDismiss = { showImportDialog = false },
            onImportRaw = { name, raw -> viewModel.importThemeText(raw, name) },
            onPickFileClick = {
                showImportDialog = false
                importDocumentLauncher.launch(arrayOf("*/*"))
            }
        )
    }
}

private fun policyLabel(policy: AutoPlayPolicy): String = when (policy) {
    AutoPlayPolicy.ALWAYS -> "Doim"
    AutoPlayPolicy.WIFI_ONLY -> "Faqat Wi-Fi"
    AutoPlayPolicy.NEVER -> "O'chiq"
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled
            )
        }
    }
}
