package com.orion.contacts

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.rememberNavController
import com.orion.contacts.data.settings.AppSettings
import com.orion.contacts.ui.navigation.OrionNavHost
import com.orion.contacts.ui.theme.OrionTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {

    private var unlocked = mutableStateOf(false)
    private var lockRequired = mutableStateOf(false)
    private var lockMessage = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as OrionApp
        val settingsRepo = app.container.settingsRepository

        // Read initial settings synchronously enough for first frame decisions.
        lifecycleScope.launch {
            val s = settingsRepo.settings.first()
            applySecuritySettings(s)
            lockRequired.value = s.appLockEnabled
            unlocked.value = !s.appLockEnabled
            if (s.appLockEnabled) {
                promptUnlock()
            }
        }

        setContent {
            val settings by settingsRepo.settings.collectAsState(initial = AppSettings())
            LaunchedEffect(settings.appLockEnabled, settings.blockScreenshots) {
                applySecuritySettings(settings)
                if (!settings.appLockEnabled) {
                    unlocked.value = true
                    lockRequired.value = false
                } else if (!unlocked.value) {
                    lockRequired.value = true
                }
            }

            OrionTheme(
                themeMode = settings.themeMode,
                dynamicColor = settings.dynamicColor,
                amoledDark = settings.amoledDark,
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    when {
                        lockRequired.value && !unlocked.value -> {
                            LockScreen(
                                message = lockMessage.value,
                                onUnlock = { promptUnlock() },
                            )
                        }
                        else -> {
                            val navController = rememberNavController()
                            OrionNavHost(navController = navController)
                        }
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Re-lock when leaving the app if enabled.
        val app = application as OrionApp
        val enabled = app.container.settingsRepository
        // We check asynchronously; on next resume the compose state will enforce.
        lifecycleScope.launch {
            val s = enabled.settings.first()
            if (s.appLockEnabled) {
                unlocked.value = false
                lockRequired.value = true
            }
        }
    }

    private fun applySecuritySettings(settings: AppSettings) {
        if (settings.blockScreenshots) {
            window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private fun promptUnlock() {
        val manager = BiometricManager.from(this)
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val canAuth = manager.canAuthenticate(authenticators)
        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
            // No device credential enrolled / no authenticator: fail open but inform.
            unlocked.value = true
            lockRequired.value = false
            lockMessage.value = null
            return
        }

        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(this, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                unlocked.value = true
                lockRequired.value = false
                lockMessage.value = null
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                lockMessage.value = errString.toString()
                unlocked.value = false
                lockRequired.value = true
            }

            override fun onAuthenticationFailed() {
                lockMessage.value = "Não reconhecido. Tente novamente."
            }
        })

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Desbloquear Contatos")
            .setSubtitle("Confirme sua identidade para acessar os contatos")
            .setAllowedAuthenticators(authenticators)
            .build()

        prompt.authenticate(info)
    }
}

@Composable
private fun LockScreen(message: String?, onUnlock: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Contatos", style = MaterialTheme.typography.headlineSmall)
            Spacer(modifier = Modifier.height(12.dp))
            Text("App bloqueado", style = MaterialTheme.typography.bodyLarge)
            if (!message.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(modifier = Modifier.height(20.dp))
            Button(onClick = onUnlock) { Text("Desbloquear") }
        }
    }
}
