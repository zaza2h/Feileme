package com.hitgum.feileme.feature.lock

import android.app.KeyguardManager
import android.content.SharedPreferences
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG
import android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.hitgum.feileme.R

internal class AppLock(
    private val activity: ComponentActivity,
    private val prefs: SharedPreferences,
    private val session: LockSession
) : DefaultLifecycleObserver {
    var options by mutableStateOf(LockOptions.load(prefs))
        private set
    val locked get() = options.enabled && !session.unlocked
    var message by mutableStateOf<String?>(null)
        private set
    private val request = AuthenticationRequest()
    private var autoPrompt = true

    override fun onStart(owner: LifecycleOwner) {
        // Another task may have changed the policy while this one was stopped.
        val saved = LockOptions.load(prefs)
        if (saved != options) {
            options = saved
            session.invalidate()
            autoPrompt = true
        }
        session.foreground(SystemClock.elapsedRealtime(), options.delay)
    }

    override fun onResume(owner: LifecycleOwner) {
        if (locked && autoPrompt && !request.active) unlock()
    }

    override fun onStop(owner: LifecycleOwner) {
        if (!activity.isChangingConfigurations) {
            session.background(SystemClock.elapsedRealtime())
            autoPrompt = !request.active
        }
    }

    override fun onDestroy(owner: LifecycleOwner) {
        request.cancel()
    }

    fun unlock() {
        if (!locked) return
        autoPrompt = false
        authenticate(options.method, R.string.unlock_feileme) { session.authenticated() }
    }

    fun change(next: LockOptions) {
        if (locked || next == options) return
        // Authenticate under the existing policy before allowing any relaxation.
        val method = if (options.enabled) options.method else next.method
        val title = when {
            !next.enabled -> R.string.disable_app_lock
            !options.enabled -> R.string.enable_app_lock
            else -> R.string.change_app_lock
        }
        authenticate(method, title) {
            next.save(prefs)
            options = next
            session.authenticated()
        }
    }

    private fun error(reason: CharSequence) {
        if (locked) message = reason.toString()
        else Toast.makeText(activity, reason, Toast.LENGTH_LONG).show()
    }

    private fun authenticate(method: UnlockMethod, title: Int, onSuccess: () -> Unit) {
        if (request.active) return
        message = null
        if (!activity.getSystemService(KeyguardManager::class.java).isDeviceSecure) {
            error(activity.getString(R.string.lock_setup_required))
            return
        }
        val allowed = when (method) {
            UnlockMethod.SYSTEM -> BIOMETRIC_STRONG or DEVICE_CREDENTIAL
            UnlockMethod.CREDENTIAL -> DEVICE_CREDENTIAL
        }
        val manager = activity.getSystemService(BiometricManager::class.java)
        if (manager.canAuthenticate(allowed) != BiometricManager.BIOMETRIC_SUCCESS) {
            error(activity.getString(R.string.lock_unavailable))
            return
        }
        val signal = request.begin()
        val prompt = BiometricPrompt.Builder(activity)
            .setTitle(activity.getString(title))
            .setAllowedAuthenticators(allowed)
            .build()
        prompt.authenticate(signal, activity.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                if (!request.complete(signal)) return
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                if (!request.complete(signal)) return
                if (errorCode != BiometricPrompt.BIOMETRIC_ERROR_CANCELED &&
                    errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED
                ) error(errString)
            }
        })
    }
}

// A prompt belongs to one Activity. Ignore late callbacks after recreation.
internal class AuthenticationRequest {
    private var current: CancellationSignal? = null
    val active get() = current != null

    fun begin(): CancellationSignal {
        check(!active)
        return CancellationSignal().also { current = it }
    }

    fun complete(signal: CancellationSignal): Boolean {
        if (current !== signal) return false
        current = null
        return true
    }

    fun cancel() {
        val previous = current
        current = null
        previous?.cancel()
    }
}
