package com.noono.app.system.security

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Биометрический вход (BiometricPrompt + системный Keystore под капотом Android).
 *
 * PIN никуда не девается: биометрия — альтернативный способ разблокировки
 * на этом же устройстве. Без крипто-объекта: зашифрованная БД открывается
 * Keystore-обёрнутым ключом, который не зависит от способа входа.
 */
object BiometricGate {

    /** Доступна ли биометрия на устройстве (сенсор + зашитые биометрии). */
    fun canAuthenticate(context: Context): Boolean {
        val manager = BiometricManager.from(context)
        return manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }

    /**
     * Показать системный диалог биометрии.
     *
     * @param onSuccess вызывается только при успешной аутентификации;
     *           отмена и ошибки — молча (юзер остаётся на PIN).
     */
    fun show(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onSuccess()
            }
        }
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            .setNegativeButtonText("Ввести PIN")
            .build()

        BiometricPrompt(activity, executor, callback).authenticate(promptInfo)
    }
}
