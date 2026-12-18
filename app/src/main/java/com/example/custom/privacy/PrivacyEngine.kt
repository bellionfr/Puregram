package com.example.custom.privacy

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.custom.storage.PuregramSettings
import com.example.custom.storage.ScreenshotProtectionMode

object PrivacyEngine {

    fun isGhostOnlineSuppressed(settings: PuregramSettings): Boolean =
        settings.ghostModeEnabled && settings.ghostSuppressOnline

    fun isGhostReadBlocked(settings: PuregramSettings): Boolean =
        settings.ghostModeEnabled && settings.ghostBlockReadReceipts

    fun isGhostTypingBlocked(settings: PuregramSettings): Boolean =
        settings.ghostModeEnabled && settings.ghostBlockTyping

    fun maskNumericId(id: Long, settings: PuregramSettings): String =
        if (settings.hideNumericId) "Yashirilgan (••••••)" else id.toString()

    fun shouldEnableFlagSecure(
        settings: PuregramSettings,
        isViewingHiddenVaultOrSecretChat: Boolean
    ): Boolean = when (settings.screenshotProtectionMode) {
        ScreenshotProtectionMode.OFF -> false
        ScreenshotProtectionMode.ALWAYS -> true
        ScreenshotProtectionMode.HIDDEN_ONLY -> isViewingHiddenVaultOrSecretChat
    }

    fun canUseBiometrics(activity: FragmentActivity): Boolean {
        val manager = BiometricManager.from(activity)
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        return manager.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun promptBiometricUnlock(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        negativeButtonText: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    onError(errString.toString())
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButtonText(negativeButtonText)
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK
            )
            .build()
        prompt.authenticate(info)
    }
}
