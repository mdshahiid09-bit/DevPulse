package com.devpulse.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devpulse.app.navigation.DevPulseNavHost
import com.devpulse.core.theme.DevPulseTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    private val mainViewModel: MainViewModel by viewModels()
    private var pendingOAuthCode by mutableStateOf<String?>(null)
    private var isUnlocked by mutableStateOf(false)
    private var lastBackgroundedAtMs: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)

        setContent {
            val settings by mainViewModel.settings.collectAsStateWithLifecycle()
            val activeAccount by mainViewModel.activeAccount.collectAsStateWithLifecycle()
            val isAccountLoaded by mainViewModel.isAccountLoaded.collectAsStateWithLifecycle()
            val isSettingsLoaded by mainViewModel.isSettingsLoaded.collectAsStateWithLifecycle()

            val lockRequired = isSettingsLoaded && isAccountLoaded &&
                (settings.biometricLockEnabled || settings.hasPinLock) &&
                activeAccount != null

            LaunchedEffect(isSettingsLoaded, isAccountLoaded, settings.biometricLockEnabled, settings.hasPinLock, activeAccount) {
                if (!isSettingsLoaded || !isAccountLoaded) return@LaunchedEffect
                if (!lockRequired) {
                    isUnlocked = true
                } else if (!isUnlocked && settings.biometricLockEnabled) {
                    promptBiometric(hasPinFallback = settings.hasPinLock)
                }
            }

            DevPulseTheme(
                themeMode = settings.themeMode,
                dynamicColor = settings.dynamicColor
            ) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    if (!isSettingsLoaded || !isAccountLoaded) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator()
                        }
                    } else if (lockRequired && !isUnlocked) {
                        val scope = rememberCoroutineScope()
                        var pinInput by remember { mutableStateOf("") }
                        var pinError by remember { mutableStateOf<String?>(null) }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = if (settings.biometricLockEnabled) Icons.Rounded.Fingerprint else Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(48.dp)
                            )
                            Text("DevPulse Locked", style = MaterialTheme.typography.headlineSmall)
                            Text(
                                "Authenticate to access your GitHub repositories & encrypted tokens",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (settings.hasPinLock) {
                                OutlinedTextField(
                                    value = pinInput,
                                    onValueChange = {
                                        if (it.length <= 12) {
                                            pinInput = it
                                            pinError = null
                                        }
                                    },
                                    label = { Text("Enter App PIN") },
                                    singleLine = true,
                                    isError = pinError != null,
                                    supportingText = pinError?.let { err -> { Text(err) } },
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.NumberPassword,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(onDone = {
                                        scope.launch {
                                            if (mainViewModel.verifyPin(pinInput)) {
                                                pinInput = ""
                                                isUnlocked = true
                                            } else {
                                                pinError = "Incorrect PIN"
                                            }
                                        }
                                    }),
                                    modifier = Modifier.widthIn(max = 320.dp).fillMaxWidth()
                                )
                                Button(
                                    onClick = {
                                        scope.launch {
                                            if (mainViewModel.verifyPin(pinInput)) {
                                                pinInput = ""
                                                isUnlocked = true
                                            } else {
                                                pinError = "Incorrect PIN"
                                            }
                                        }
                                    },
                                    modifier = Modifier.widthIn(max = 320.dp).fillMaxWidth()
                                ) {
                                    Text("Unlock with PIN")
                                }
                            }

                            if (settings.biometricLockEnabled) {
                                OutlinedButton(
                                    onClick = { promptBiometric(hasPinFallback = settings.hasPinLock) },
                                    modifier = Modifier.widthIn(max = 320.dp).fillMaxWidth()
                                ) {
                                    Text("Unlock with Biometrics")
                                }
                            }
                        }
                    } else {
                        DevPulseNavHost(
                            isAccountLoaded = isAccountLoaded,
                            activeAccount = activeAccount,
                            pendingOAuthCode = pendingOAuthCode,
                            onClearPendingCode = { pendingOAuthCode = null }
                        )
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        lastBackgroundedAtMs = System.currentTimeMillis()
    }

    override fun onStart() {
        super.onStart()
        val settings = mainViewModel.settings.value
        val activeAccount = mainViewModel.activeAccount.value
        val timeoutSec = settings.autoLockTimeoutSeconds
        if (lastBackgroundedAtMs > 0L &&
            timeoutSec >= 0 &&
            (settings.biometricLockEnabled || settings.hasPinLock) &&
            activeAccount != null
        ) {
            val elapsedMs = System.currentTimeMillis() - lastBackgroundedAtMs
            if (elapsedMs >= timeoutSec * 1000L) {
                isUnlocked = false
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "devpulse" && data.host == "oauth-callback") {
            pendingOAuthCode = data.getQueryParameter("code")
        }
    }

    private fun promptBiometric(hasPinFallback: Boolean) {
        val manager = BiometricManager.from(this)
        val canAuth = manager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )
        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
            // Only unlock if user has no PIN fallback and device has no biometric/device credential
            if (!hasPinFallback) {
                isUnlocked = true
            }
            return
        }
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    isUnlocked = true
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock DevPulse")
            .setSubtitle("Authenticate to access your GitHub repositories & tokens")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()
        prompt.authenticate(info)
    }
}
