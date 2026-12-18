package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.custom.components.QrCodeImage
import com.example.custom.core.AuthStep

@Composable
fun TelegramAuthScreen(
    authStep: AuthStep,
    lastError: String?,
    onClearError: () -> Unit,
    onSubmitApiCredentials: (Int, String) -> Unit,
    onSubmitPhone: (String) -> Unit,
    onRequestQr: () -> Unit,
    onSubmitCode: (String) -> Unit,
    onSubmitPassword: (String) -> Unit,
    onResetApiCredentials: () -> Unit
) {
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(172.dp)
                        .clip(RoundedCornerShape(24.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_puregram_hero),
                        contentDescription = "Puregram header",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color(0xCC060C1C))
                                )
                            )
                            .padding(18.dp),
                        contentAlignment = Alignment.BottomStart
                    ) {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Shield,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Puregram",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "MTProto • Ghost Mode • Lightweight Engine",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFCBD5E1)
                            )
                        }
                    }
                }

                if (!lastError.isNullOrBlank()) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = lastError,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onClearError) {
                                Text("OK")
                            }
                        }
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        when (authStep) {
                            AuthStep.NeedApiCredentials -> {
                                var apiIdText by remember { mutableStateOf("") }
                                var apiHashText by remember { mutableStateOf("") }

                                Icon(Icons.Default.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = "Telegram API kalitlarini ulash",
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = "Haqiqiy Telegram hisobingizga ulanish uchun my.telegram.org saytidan API ID va API Hash oling (Android Keystore da shifrlanib saqlanadi).",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = apiIdText,
                                    onValueChange = { if (it.all(Char::isDigit)) apiIdText = it },
                                    label = { Text("API ID (masalan: 1234567)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("api_id_input")
                                )
                                OutlinedTextField(
                                    value = apiHashText,
                                    onValueChange = { apiHashText = it },
                                    label = { Text("API Hash (32 belgili hex)") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("api_hash_input")
                                )
                                Button(
                                    onClick = {
                                        val id = apiIdText.trim().toIntOrNull() ?: 0
                                        onSubmitApiCredentials(id, apiHashText.trim())
                                    },
                                    enabled = (apiIdText.toIntOrNull() ?: 0) > 0 && apiHashText.trim().length >= 16,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("api_credentials_submit_button")
                                ) {
                                    Text("TDLib ulanishini boshlash")
                                }
                            }

                            AuthStep.Initializing, AuthStep.LoggingOut, AuthStep.Ready -> {
                                CircularProgressIndicator()
                                Text(
                                    text = if (authStep == AuthStep.LoggingOut) "Chiqilmoqda..." else "Telegram serverlariga ulanilmoqda...",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }

                            AuthStep.WaitPhoneNumber -> {
                                var phone by remember { mutableStateOf("+998") }
                                Icon(Icons.Default.Phone, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Telegram hisobingizga kiring", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    text = "Xalqaro formatda telefon raqamingizni kiriting yoki QR kod orqali kiring.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = phone,
                                    onValueChange = { phone = it },
                                    label = { Text("Telefon raqam (+998901234567)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("phone_input")
                                )
                                Button(
                                    onClick = { onSubmitPhone(phone) },
                                    enabled = phone.trim().length >= 7,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("phone_submit_button")
                                ) {
                                    Text("Tasdiqlash kodini yuborish")
                                }
                                OutlinedButton(
                                    onClick = onRequestQr,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("qr_login_button")
                                ) {
                                    Icon(Icons.Default.QrCode2, contentDescription = null)
                                    Spacer(Modifier.padding(4.dp))
                                    Text("QR kod orqali kirish")
                                }
                                TextButton(onClick = onResetApiCredentials) {
                                    Text("API ID / Hash ni o'zgartirish")
                                }
                            }

                            is AuthStep.WaitQrConfirmation -> {
                                Text("QR kodni skanerlang", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    text = "Boshqa qurilmangizda Telegram -> Sozlamalar -> Qurilmalar -> Qurilma ulash orqali skanerlang.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                QrCodeImage(content = authStep.qrLink)
                                OutlinedButton(
                                    onClick = onResetApiCredentials,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Telefon raqami bilan kirish")
                                }
                            }

                            is AuthStep.WaitCode -> {
                                var code by remember { mutableStateOf("") }
                                Text("Tasdiqlash kodini kiriting", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    text = "${authStep.deliveryType} orqali kelgan ${authStep.codeLength} xonali kodni kiriting.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = code,
                                    onValueChange = { if (it.all(Char::isDigit)) code = it },
                                    label = { Text("Kod") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_code_input")
                                )
                                Button(
                                    onClick = { onSubmitCode(code) },
                                    enabled = code.length >= 4,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("auth_code_submit_button")
                                ) {
                                    Text("Tasdiqlash")
                                }
                            }

                            is AuthStep.WaitPassword -> {
                                var password by remember { mutableStateOf("") }
                                Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("2-bosqichli parol (2FA)", style = MaterialTheme.typography.titleLarge)
                                if (authStep.hint.isNotBlank()) {
                                    Text(
                                        text = "Maslahat: ${authStep.hint}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedTextField(
                                    value = password,
                                    onValueChange = { password = it },
                                    label = { Text("Bulut paroli") },
                                    visualTransformation = PasswordVisualTransformation(),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_password_input")
                                )
                                Button(
                                    onClick = { onSubmitPassword(password) },
                                    enabled = password.isNotEmpty(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("auth_password_submit_button")
                                ) {
                                    Text("Kirish")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
