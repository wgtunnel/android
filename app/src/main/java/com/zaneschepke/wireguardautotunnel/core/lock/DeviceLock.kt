package com.zaneschepke.wireguardautotunnel.core.lock

import android.content.Context
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.util.extensions.isRunningOnTv

object DeviceLock {

    // Before Android 11, the screen lock can only be combined with weak biometrics
    private val authenticators: Int
        get() =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
                BIOMETRIC_STRONG or DEVICE_CREDENTIAL
            else BIOMETRIC_WEAK or DEVICE_CREDENTIAL

    /** False without a secure screen lock (like TV) where the prompt isn't built for a remote */
    fun isAvailable(context: Context): Boolean =
        !context.isRunningOnTv() &&
            BiometricManager.from(context).canAuthenticate(authenticators) ==
                BiometricManager.BIOMETRIC_SUCCESS

    /** Calls [onResult] with true once the user authenticates, or false if they cancel or fail */
    fun authenticate(activity: FragmentActivity, onResult: (Boolean) -> Unit) {
        val prompt =
            BiometricPrompt(
                activity,
                ContextCompat.getMainExecutor(activity),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(
                        result: BiometricPrompt.AuthenticationResult,
                    ) = onResult(true)

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) =
                        onResult(false)
                },
            )
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(activity.getString(R.string.unlock_wg_tunnel))
                .setAllowedAuthenticators(authenticators)
                .setConfirmationRequired(false)
                .build(),
        )
    }
}
