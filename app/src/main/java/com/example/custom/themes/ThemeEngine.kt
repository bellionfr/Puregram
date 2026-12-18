package com.example.custom.themes

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.custom.storage.CustomThemeDao
import com.example.custom.storage.CustomThemeEntity
import com.example.custom.storage.PerChatThemeDao
import com.example.custom.storage.PerChatThemeEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class PuregramThemeTransfer(
    val name: String,
    val author: String = "Puregram",
    val isDark: Boolean = true,
    val primaryHex: String,
    val accentHex: String,
    val backgroundHex: String,
    val surfaceHex: String,
    val outgoingBubbleHex: String,
    val incomingBubbleHex: String,
    val fontKey: String = "plus_jakarta",
    val bubbleCornerDp: Int = 18
)

class ThemeEngine(
    private val themeDao: CustomThemeDao,
    private val perChatThemeDao: PerChatThemeDao
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    val themesFlow: Flow<List<CustomThemeEntity>> = themeDao.observeAll()
    val perChatThemesFlow: Flow<List<PerChatThemeEntity>> = perChatThemeDao.observeAll()

    init {
        scope.launch {
            themeDao.insertAllIgnore(builtInThemes())
        }
    }

    suspend fun saveCustomTheme(theme: CustomThemeEntity) {
        themeDao.upsert(theme)
    }

    suspend fun deleteCustomTheme(id: String) {
        themeDao.deleteCustomTheme(id)
    }

    suspend fun assignPerChatTheme(chatId: Long, themeId: String?) {
        if (themeId == null) {
            perChatThemeDao.clearTheme(chatId)
        } else {
            perChatThemeDao.assignTheme(PerChatThemeEntity(chatId = chatId, themeId = themeId))
        }
    }

    fun exportToJson(theme: CustomThemeEntity): String {
        val dto = PuregramThemeTransfer(
            name = theme.name,
            author = theme.author,
            isDark = theme.isDark,
            primaryHex = theme.primaryHex,
            accentHex = theme.accentHex,
            backgroundHex = theme.backgroundHex,
            surfaceHex = theme.surfaceHex,
            outgoingBubbleHex = theme.outgoingBubbleHex,
            incomingBubbleHex = theme.incomingBubbleHex,
            fontKey = theme.fontKey,
            bubbleCornerDp = theme.bubbleCornerDp
        )
        return json.encodeToString(dto)
    }

    fun exportToAttheme(theme: CustomThemeEntity): String {
        fun argbInt(hex: String): Int = parseHexColor(hex, Color.Black).toArgb()
        return buildString {
            appendLine("// Puregram Telegram-compatible theme: ${theme.name}")
            appendLine("windowBackgroundWhite=${argbInt(theme.backgroundHex)}")
            appendLine("windowBackgroundGray=${argbInt(theme.surfaceHex)}")
            appendLine("actionBarDefault=${argbInt(theme.surfaceHex)}")
            appendLine("actionBarActionModeDefault=${argbInt(theme.primaryHex)}")
            appendLine("chats_actionBackground=${argbInt(theme.primaryHex)}")
            appendLine("chats_unreadCounter=${argbInt(theme.accentHex)}")
            appendLine("chat_outBubble=${argbInt(theme.outgoingBubbleHex)}")
            appendLine("chat_inBubble=${argbInt(theme.incomingBubbleHex)}")
            appendLine("chat_messagePanelSend=${argbInt(theme.primaryHex)}")
        }
    }

    fun parseImportedTheme(raw: String, customName: String = "Imported Theme"): CustomThemeEntity? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith("{")) {
            return runCatching {
                val dto = json.decodeFromString<PuregramThemeTransfer>(trimmed)
                CustomThemeEntity(
                    id = "custom_${System.currentTimeMillis()}",
                    name = dto.name.ifBlank { customName },
                    author = dto.author,
                    isDark = dto.isDark,
                    primaryHex = normalizeHex(dto.primaryHex, "#22D3EE"),
                    accentHex = normalizeHex(dto.accentHex, "#818CF8"),
                    backgroundHex = normalizeHex(dto.backgroundHex, "#0B132B"),
                    surfaceHex = normalizeHex(dto.surfaceHex, "#16223F"),
                    outgoingBubbleHex = normalizeHex(dto.outgoingBubbleHex, "#1E4E68"),
                    incomingBubbleHex = normalizeHex(dto.incomingBubbleHex, "#1B294B"),
                    fontKey = dto.fontKey,
                    bubbleCornerDp = dto.bubbleCornerDp.coerceIn(6, 28),
                    isBuiltIn = false
                )
            }.getOrNull()
        }

        // Parse Telegram .attheme key=intColor format
        val map = mutableMapOf<String, Int>()
        trimmed.lineSequence().forEach { line ->
            val clean = line.substringBefore("//").trim()
            if ('=' in clean) {
                val k = clean.substringBefore('=').trim()
                val v = clean.substringAfter('=').trim().toIntOrNull()
                if (v != null) map[k] = v
            }
        }
        if (map.isEmpty()) return null

        fun intToHex(key: String, fallback: String): String {
            val v = map[key] ?: return fallback
            return String.format("#%06X", v and 0xFFFFFF)
        }

        val bgHex = intToHex("windowBackgroundWhite", "#0B132B")
        val bgColor = parseHexColor(bgHex, Color(0xFF0B132B))
        val luminance = (0.299f * bgColor.red + 0.587f * bgColor.green + 0.114f * bgColor.blue)

        return CustomThemeEntity(
            id = "attheme_${System.currentTimeMillis()}",
            name = customName,
            author = "Telegram .attheme",
            isDark = luminance < 0.5f,
            primaryHex = intToHex("chats_actionBackground", intToHex("chat_messagePanelSend", "#22D3EE")),
            accentHex = intToHex("chats_unreadCounter", "#818CF8"),
            backgroundHex = bgHex,
            surfaceHex = intToHex("actionBarDefault", intToHex("windowBackgroundGray", "#16223F")),
            outgoingBubbleHex = intToHex("chat_outBubble", "#1E4E68"),
            incomingBubbleHex = intToHex("chat_inBubble", "#1B294B"),
            fontKey = "inter",
            bubbleCornerDp = 18,
            isBuiltIn = false
        )
    }

    companion object {
        fun parseHexColor(hex: String, fallback: Color): Color = runCatching {
            val clean = hex.trim().removePrefix("#")
            val parsed = clean.toLong(16)
            when (clean.length) {
                6 -> Color(0xFF000000L or parsed)
                8 -> Color(parsed)
                else -> fallback
            }
        }.getOrElse { fallback }

        fun normalizeHex(hex: String, fallback: String): String {
            val clean = hex.trim().removePrefix("#").uppercase()
            return if (clean.length == 6 || clean.length == 8) "#$clean" else fallback
        }

        fun builtInThemes(): List<CustomThemeEntity> = listOf(
            CustomThemeEntity(
                id = "pure_midnight",
                name = "Pure Midnight",
                author = "Puregram Core",
                isDark = true,
                primaryHex = "#22D3EE",
                accentHex = "#6366F1",
                backgroundHex = "#080F22",
                surfaceHex = "#111B36",
                outgoingBubbleHex = "#154D66",
                incomingBubbleHex = "#182547",
                fontKey = "plus_jakarta",
                bubbleCornerDp = 18,
                isBuiltIn = true
            ),
            CustomThemeEntity(
                id = "arctic_slate",
                name = "Arctic Slate",
                author = "Puregram Core",
                isDark = false,
                primaryHex = "#0284C7",
                accentHex = "#4F46E5",
                backgroundHex = "#F3F7FC",
                surfaceHex = "#FFFFFF",
                outgoingBubbleHex = "#D6EEFF",
                incomingBubbleHex = "#E6ECF5",
                fontKey = "inter",
                bubbleCornerDp = 18,
                isBuiltIn = true
            ),
            CustomThemeEntity(
                id = "emerald_ghost",
                name = "Emerald Ghost",
                author = "Ayu-inspired",
                isDark = true,
                primaryHex = "#10B981",
                accentHex = "#34D399",
                backgroundHex = "#061410",
                surfaceHex = "#0D241D",
                outgoingBubbleHex = "#114A39",
                incomingBubbleHex = "#132E26",
                fontKey = "space_grotesk",
                bubbleCornerDp = 16,
                isBuiltIn = true
            ),
            CustomThemeEntity(
                id = "obsidian_neon",
                name = "Obsidian Mono",
                author = "Nekogram-inspired",
                isDark = true,
                primaryHex = "#38BDF8",
                accentHex = "#A855F7",
                backgroundHex = "#000000",
                surfaceHex = "#121216",
                outgoingBubbleHex = "#1E3A5F",
                incomingBubbleHex = "#1A1A22",
                fontKey = "jetbrains_mono",
                bubbleCornerDp = 14,
                isBuiltIn = true
            ),
            CustomThemeEntity(
                id = "solar_sand",
                name = "Solar Sand",
                author = "Free Themes",
                isDark = false,
                primaryHex = "#D97706",
                accentHex = "#EA580C",
                backgroundHex = "#FDF8F0",
                surfaceHex = "#FFFDF9",
                outgoingBubbleHex = "#FDE6C4",
                incomingBubbleHex = "#F3EAD8",
                fontKey = "playfair",
                bubbleCornerDp = 20,
                isBuiltIn = true
            ),
            CustomThemeEntity(
                id = "rose_quartz",
                name = "Rose Quartz",
                author = "Free Themes",
                isDark = true,
                primaryHex = "#FB7185",
                accentHex = "#F472B6",
                backgroundHex = "#170C14",
                surfaceHex = "#241320",
                outgoingBubbleHex = "#5A1F3C",
                incomingBubbleHex = "#2D1928",
                fontKey = "plus_jakarta",
                bubbleCornerDp = 22,
                isBuiltIn = true
            )
        )
    }
}
