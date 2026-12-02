package com.ayush.docshift.ui.screen

import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

internal class VaultLock(private val activity: ComponentActivity) {
    private val preferences = activity.getSharedPreferences("vault_lock", Context.MODE_PRIVATE)
    private var request by mutableStateOf<CancellationSignal?>(null)
    val authenticating get() = request != null
    var unlocked by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var lockOnBackground by mutableStateOf(preferences.getBoolean("lock_on_background", true))
        private set

    fun changeBackgroundLock(enabled: Boolean) {
        if (!unlocked) return
        lockOnBackground = enabled
        preferences.edit().putBoolean("lock_on_background", enabled).apply()
    }

    fun lock() {
        unlocked = false
        val pending = request
        request = null
        pending?.cancel()
        message = null
    }

    @Suppress("DEPRECATION")
    fun authenticate() {
        if (unlocked || authenticating) return
        val keyguard = activity.getSystemService(KeyguardManager::class.java)
        if (keyguard?.isDeviceSecure != true) {
            message = "Set a PIN, pattern, or password in Android settings, then try again."
            return
        }

        val builder = BiometricPrompt.Builder(activity).setTitle("Unlock Vault")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setAllowedAuthenticators(Authenticators.BIOMETRIC_STRONG or Authenticators.DEVICE_CREDENTIAL)
        } else {
            builder.setDeviceCredentialAllowed(true)
        }
        val signal = CancellationSignal()
        request = signal
        message = null
        builder.build().authenticate(signal, activity.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                if (request !== signal) return
                request = null
                unlocked = activity.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                if (request !== signal) return
                request = null
                message = errString.toString()
            }
        })
    }
}

@Composable
internal fun rememberVaultLock(activity: ComponentActivity): VaultLock {
    // An unlocked session belongs only to this visit. Never persist or restore it.
    val lock = remember(activity) { VaultLock(activity) }
    DisposableEffect(activity, lock) {
        val flag = WindowManager.LayoutParams.FLAG_SECURE
        val wasSecure = (activity.window.attributes.flags and flag) != 0
        activity.window.addFlags(flag)
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && lock.unlocked && lock.lockOnBackground) {
                lock.lock()
            }
        }
        activity.lifecycle.addObserver(observer)
        onDispose {
            activity.lifecycle.removeObserver(observer)
            lock.lock()
            if (!wasSecure) activity.window.clearFlags(flag)
        }
    }
    return lock
}
