package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.custom.performance.LightweightEngine
import com.example.custom.privacy.PrivacyEngine
import com.example.custom.storage.AnimationMode
import com.example.custom.storage.CustomThemeDao
import com.example.custom.storage.CustomThemeEntity
import com.example.custom.storage.PerChatThemeDao
import com.example.custom.storage.PerChatThemeEntity
import com.example.custom.storage.PuregramSettings
import com.example.custom.storage.ScreenshotProtectionMode
import com.example.custom.themes.ThemeEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private class FakeCustomThemeDao : CustomThemeDao {
    private val flow = MutableStateFlow<List<CustomThemeEntity>>(emptyList())
    override fun observeAll(): Flow<List<CustomThemeEntity>> = flow
    override suspend fun getById(id: String): CustomThemeEntity? = flow.value.firstOrNull { it.id == id }
    override suspend fun upsert(theme: CustomThemeEntity) {
        flow.value = flow.value.filterNot { it.id == theme.id } + theme
    }
    override suspend fun insertAllIgnore(themes: List<CustomThemeEntity>) {
        val existing = flow.value.map { it.id }.toSet()
        flow.value = flow.value + themes.filter { it.id !in existing }
    }
    override suspend fun deleteCustomTheme(id: String) {
        flow.value = flow.value.filterNot { it.id == id && !it.isBuiltIn }
    }
}

private class FakePerChatThemeDao : PerChatThemeDao {
    private val flow = MutableStateFlow<List<PerChatThemeEntity>>(emptyList())
    override fun observeAll(): Flow<List<PerChatThemeEntity>> = flow
    override suspend fun assignTheme(entity: PerChatThemeEntity) {
        flow.value = flow.value.filterNot { it.chatId == entity.chatId } + entity
    }
    override suspend fun clearTheme(chatId: Long) {
        flow.value = flow.value.filterNot { it.chatId == chatId }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PuregramEngineTests {

    @Test
    fun `privacy engine masks IDs and controls ghost and screenshot flags`() {
        val settings = PuregramSettings(
            ghostModeEnabled = true,
            ghostSuppressOnline = true,
            ghostBlockReadReceipts = true,
            ghostBlockTyping = false,
            hideNumericId = true,
            screenshotProtectionMode = ScreenshotProtectionMode.HIDDEN_ONLY
        )
        assertTrue(PrivacyEngine.isGhostOnlineSuppressed(settings))
        assertTrue(PrivacyEngine.isGhostReadBlocked(settings))
        assertFalse(PrivacyEngine.isGhostTypingBlocked(settings))
        assertEquals("Yashirilgan (••••••)", PrivacyEngine.maskNumericId(123456789L, settings))
        assertFalse(PrivacyEngine.shouldEnableFlagSecure(settings, isViewingHiddenVaultOrSecretChat = false))
        assertTrue(PrivacyEngine.shouldEnableFlagSecure(settings, isViewingHiddenVaultOrSecretChat = true))
    }

    @Test
    fun `theme engine exports and parses both puregram json and telegram attheme`() {
        val engine = ThemeEngine(FakeCustomThemeDao(), FakePerChatThemeDao())
        val base = ThemeEngine.builtInThemes().first()

        val jsonPayload = engine.exportToJson(base)
        val parsedJson = engine.parseImportedTheme(jsonPayload, "My JSON")
        assertNotNull(parsedJson)
        assertEquals(base.primaryHex, parsedJson?.primaryHex)
        assertEquals(base.backgroundHex, parsedJson?.backgroundHex)

        val atthemePayload = engine.exportToAttheme(base)
        val parsedAttheme = engine.parseImportedTheme(atthemePayload, "Imported Attheme")
        assertNotNull(parsedAttheme)
        assertEquals(base.primaryHex, parsedAttheme?.primaryHex)
        assertEquals(base.outgoingBubbleHex, parsedAttheme?.outgoingBubbleHex)
    }

    @Test
    fun `lightweight engine scales animation duration and formats sizes`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = LightweightEngine(context)

        assertEquals(260, engine.animationDurationMs(PuregramSettings(animationMode = AnimationMode.FULL)))
        assertEquals(117, engine.animationDurationMs(PuregramSettings(animationMode = AnimationMode.REDUCED)))
        assertEquals(0, engine.animationDurationMs(PuregramSettings(animationMode = AnimationMode.OFF)))
        assertEquals("512 B", engine.formatBytes(512L))
        assertTrue(engine.formatBytes(2L * 1024L * 1024L).contains("MB"))
    }
}
