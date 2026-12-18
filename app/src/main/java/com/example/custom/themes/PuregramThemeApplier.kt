package com.example.custom.themes

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.custom.storage.CustomThemeEntity
import com.example.custom.storage.ThemeMode

data class PuregramBubblePalette(
    val outgoingBubble: Color,
    val incomingBubble: Color,
    val outgoingText: Color,
    val incomingText: Color,
    val accent: Color,
    val isDark: Boolean
)

val LocalPuregramBubbles = staticCompositionLocalOf {
    PuregramBubblePalette(
        outgoingBubble = Color(0xFF154D66),
        incomingBubble = Color(0xFF182547),
        outgoingText = Color.White,
        incomingText = Color.White,
        accent = Color(0xFF6366F1),
        isDark = true
    )
}

object PuregramFonts {
    val plusJakarta = FontFamily(Font(R.font.plus_jakarta_sans, FontWeight.Normal))
    val inter = FontFamily(Font(R.font.inter, FontWeight.Normal))
    val spaceGrotesk = FontFamily(Font(R.font.space_grotesk, FontWeight.Normal))
    val jetbrainsMono = FontFamily(Font(R.font.jetbrains_mono, FontWeight.Normal))
    val playfair = FontFamily(Font(R.font.playfair_display, FontWeight.Normal))

    val availableFonts = listOf(
        "plus_jakarta" to "Plus Jakarta Sans",
        "inter" to "Inter",
        "space_grotesk" to "Space Grotesk",
        "jetbrains_mono" to "JetBrains Mono",
        "playfair" to "Playfair Display"
    )

    fun resolve(key: String): FontFamily = when (key) {
        "inter" -> inter
        "space_grotesk" -> spaceGrotesk
        "jetbrains_mono" -> jetbrainsMono
        "playfair" -> playfair
        else -> plusJakarta
    }
}

@Composable
fun PuregramThemeWrapper(
    themeEntity: CustomThemeEntity,
    themeMode: ThemeMode,
    fontKeyOverride: String,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }

    val primary = ThemeEngine.parseHexColor(themeEntity.primaryHex, Color(0xFF22D3EE))
    val accent = ThemeEngine.parseHexColor(themeEntity.accentHex, Color(0xFF6366F1))
    val customBg = ThemeEngine.parseHexColor(themeEntity.backgroundHex, Color(0xFF080F22))
    val customSurface = ThemeEngine.parseHexColor(themeEntity.surfaceHex, Color(0xFF111B36))
    val customOut = ThemeEngine.parseHexColor(themeEntity.outgoingBubbleHex, Color(0xFF154D66))
    val customIn = ThemeEngine.parseHexColor(themeEntity.incomingBubbleHex, Color(0xFF182547))

    val matchesThemePolarity = useDark == themeEntity.isDark
    val bg = if (matchesThemePolarity) customBg else if (useDark) Color(0xFF0B1120) else Color(0xFFF6F8FC)
    val surface = if (matchesThemePolarity) customSurface else if (useDark) Color(0xFF131C31) else Color(0xFFFFFFFF)
    val outBubble = if (matchesThemePolarity) customOut else if (useDark) Color(0xFF154D66) else Color(0xFFD6EEFF)
    val inBubble = if (matchesThemePolarity) customIn else if (useDark) Color(0xFF182547) else Color(0xFFE7EDF6)

    val colorScheme: ColorScheme = if (useDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = Color(0xFF04131B),
            secondary = accent,
            onSecondary = Color.White,
            background = bg,
            onBackground = Color(0xFFEAF0FA),
            surface = surface,
            onSurface = Color(0xFFEAF0FA),
            surfaceVariant = Color(0xFF1D2947),
            onSurfaceVariant = Color(0xFFA9B7D0),
            outline = Color(0xFF31426B)
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            secondary = accent,
            onSecondary = Color.White,
            background = bg,
            onBackground = Color(0xFF0F172A),
            surface = surface,
            onSurface = Color(0xFF0F172A),
            surfaceVariant = Color(0xFFE5ECF6),
            onSurfaceVariant = Color(0xFF475569),
            outline = Color(0xFFCBD5E1)
        )
    }

    val family = PuregramFonts.resolve(fontKeyOverride.ifBlank { themeEntity.fontKey })
    val typography = Typography(
        headlineMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp),
        titleLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp),
        titleMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
        bodyLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
        bodyMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 13.5.sp, lineHeight = 19.sp),
        labelMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp)
    )

    val bubbles = PuregramBubblePalette(
        outgoingBubble = outBubble,
        incomingBubble = inBubble,
        outgoingText = if (useDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
        incomingText = if (useDark) Color(0xFFE2E8F0) else Color(0xFF0F172A),
        accent = accent,
        isDark = useDark
    )

    CompositionLocalProvider(LocalPuregramBubbles provides bubbles) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}
