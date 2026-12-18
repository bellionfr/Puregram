package com.example.custom.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.custom.components.ThemePreviewCard
import com.example.custom.storage.CustomThemeEntity
import com.example.custom.themes.PuregramFonts
import com.example.custom.themes.ThemeEngine

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeEditorDialog(
    initialTheme: CustomThemeEntity,
    onDismiss: () -> Unit,
    onSave: (CustomThemeEntity) -> Unit
) {
    var name by remember { mutableStateOf(if (initialTheme.isBuiltIn) "${initialTheme.name} Custom" else initialTheme.name) }
    var isDark by remember { mutableStateOf(initialTheme.isDark) }
    var primaryHex by remember { mutableStateOf(initialTheme.primaryHex) }
    var accentHex by remember { mutableStateOf(initialTheme.accentHex) }
    var bgHex by remember { mutableStateOf(initialTheme.backgroundHex) }
    var surfaceHex by remember { mutableStateOf(initialTheme.surfaceHex) }
    var outHex by remember { mutableStateOf(initialTheme.outgoingBubbleHex) }
    var inHex by remember { mutableStateOf(initialTheme.incomingBubbleHex) }
    var fontKey by remember { mutableStateOf(initialTheme.fontKey) }
    var cornerDp by remember { mutableIntStateOf(initialTheme.bubbleCornerDp) }

    val previewTheme = CustomThemeEntity(
        id = if (initialTheme.isBuiltIn) "custom_${System.currentTimeMillis()}" else initialTheme.id,
        name = name.ifBlank { "Custom Theme" },
        author = "Foydalanuvchi",
        isDark = isDark,
        primaryHex = ThemeEngine.normalizeHex(primaryHex, "#22D3EE"),
        accentHex = ThemeEngine.normalizeHex(accentHex, "#6366F1"),
        backgroundHex = ThemeEngine.normalizeHex(bgHex, "#080F22"),
        surfaceHex = ThemeEngine.normalizeHex(surfaceHex, "#111B36"),
        outgoingBubbleHex = ThemeEngine.normalizeHex(outHex, "#154D66"),
        incomingBubbleHex = ThemeEngine.normalizeHex(inHex, "#182547"),
        fontKey = fontKey,
        bubbleCornerDp = cornerDp,
        isBuiltIn = false
    )

    val quickSwatches = listOf("#22D3EE", "#6366F1", "#10B981", "#F59E0B", "#FB7185", "#38BDF8", "#A855F7")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Mavzuni qo'lda sozlash") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ThemePreviewCard(theme = previewTheme)

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Mavzu nomi") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Tungi (Dark) rejim")
                    Switch(checked = isDark, onCheckedChange = { isDark = it })
                }

                Text("Tezkor asosiy rang", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    quickSwatches.forEach { hex ->
                        val color = ThemeEngine.parseHexColor(hex, Color.Cyan)
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (primaryHex.equals(hex, true)) 3.dp else 1.dp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    shape = CircleShape
                                )
                                .clickable { primaryHex = hex }
                        )
                    }
                }

                HexInputRow("Asosiy (Primary)", primaryHex) { primaryHex = it }
                HexInputRow("Urg'u (Accent)", accentHex) { accentHex = it }
                HexInputRow("Fon (Background)", bgHex) { bgHex = it }
                HexInputRow("Yuza (Surface)", surfaceHex) { surfaceHex = it }
                HexInputRow("Chiquvchi xabar", outHex) { outHex = it }
                HexInputRow("Kiruvchi xabar", inHex) { inHex = it }

                Text("Shrift", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PuregramFonts.availableFonts.forEach { (key, label) ->
                        FilterChip(
                            selected = fontKey == key,
                            onClick = { fontKey = key },
                            label = { Text(label) }
                        )
                    }
                }

                Text("Bubble burchagi: ${cornerDp}dp", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = cornerDp.toFloat(),
                    onValueChange = { cornerDp = it.toInt() },
                    valueRange = 6f..28f
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(previewTheme) },
                modifier = Modifier.testTag("save_custom_theme_button")
            ) {
                Text("Saqlash va qo'llash")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Bekor qilish")
            }
        }
    )
}

@Composable
private fun HexInputRow(
    label: String,
    value: String,
    onChange: (String) -> Unit
) {
    val swatchColor = ThemeEngine.parseHexColor(value, Color.Gray)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(swatchColor)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
        )
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            label = { Text(label) },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun ThemeImportDialog(
    onDismiss: () -> Unit,
    onImportRaw: (name: String, raw: String) -> Boolean,
    onPickFileClick: () -> Unit
) {
    var name by remember { mutableStateOf("Imported Puregram Theme") }
    var rawText by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Theme import (.attheme / JSON)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onPickFileClick,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Fayldan tanlash (.attheme / .json)")
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Mavzu nomi") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it; error = null },
                    label = { Text("Yoki .attheme / JSON matnini joylashtiring") },
                    minLines = 4,
                    maxLines = 7,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (!onImportRaw(name, rawText)) {
                    error = "Format noto'g'ri. Telegram .attheme yoki Puregram JSON kiriting."
                } else {
                    onDismiss()
                }
            }) {
                Text("Import qilish")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Yopish") }
        }
    )
}
