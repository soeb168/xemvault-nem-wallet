package com.example.ui.components

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Pattern
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.core.data.VaultPreferences
import com.example.core.security.WalletLockManager
import com.example.ui.theme.StatusError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.hypot

fun Context.findFragmentActivity(): FragmentActivity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is FragmentActivity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

data class DeviceAuthCapabilities(
    val hasBiometric: Boolean,
    val hasDeviceCredential: Boolean,
) {
    val hasAnyDeviceLock: Boolean get() = hasBiometric || hasDeviceCredential
}

fun getDeviceAuthCapabilities(context: Context): DeviceAuthCapabilities {
    val manager = BiometricManager.from(context)
    val bioResult = manager.canAuthenticate(
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK
    )
    val hasBio = bioResult == BiometricManager.BIOMETRIC_SUCCESS
    val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    val hasKeyguardSecure = km?.isDeviceSecure == true
    val hasCred = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        manager.canAuthenticate(BiometricManager.Authenticators.DEVICE_CREDENTIAL) ==
            BiometricManager.BIOMETRIC_SUCCESS || hasKeyguardSecure
    } else {
        hasKeyguardSecure
    }
    return DeviceAuthCapabilities(hasBiometric = hasBio, hasDeviceCredential = hasCred)
}

fun isBiometricAvailable(context: Context): Boolean {
    return getDeviceAuthCapabilities(context).hasBiometric
}

fun launchBiometricPrompt(
    activity: FragmentActivity,
    title: String = "Buka Kunci XemVault",
    subtitle: String = "Gunakan sidik jari atau kunci layar HP Anda",
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
) {
    val caps = getDeviceAuthCapabilities(activity)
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

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                onError("Verifikasi tidak dikenali. Silakan coba lagi.")
            }
        },
    )
    val builder = BiometricPrompt.PromptInfo.Builder()
        .setTitle(title)
        .setSubtitle(subtitle)
    val info = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && caps.hasDeviceCredential -> {
            builder.setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            ).build()
        }
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && caps.hasBiometric -> {
            builder.setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK
            )
                .setNegativeButtonText("Batal")
                .build()
        }
        caps.hasDeviceCredential -> {
            @Suppress("DEPRECATION")
            builder.setDeviceCredentialAllowed(true).build()
        }
        else -> {
            builder.setNegativeButtonText("Batal").build()
        }
    }
    try {
        prompt.authenticate(info)
    } catch (e: Exception) {
        onError(e.message ?: "Autentikasi perangkat tidak tersedia.")
    }
}

fun launchFingerprintOnlyPrompt(
    activity: FragmentActivity,
    title: String = "Verifikasi Sidik Jari",
    subtitle: String = "Tempelkan sidik jari Anda untuk menyetujui transaksi",
    negativeButtonText: String = "Pilih Password",
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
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

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                onError("Sidik jari tidak dikenali. Silakan coba lagi.")
            }
        },
    )
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle(title)
        .setSubtitle(subtitle)
        .setAllowedAuthenticators(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK
        )
        .setNegativeButtonText(negativeButtonText)
        .build()
    try {
        prompt.authenticate(info)
    } catch (e: Exception) {
        onError(e.message ?: "Sensor sidik jari tidak tersedia.")
    }
}

fun launchDeviceCredentialOnlyPrompt(
    activity: FragmentActivity,
    title: String = "Konfirmasi Kunci Layar HP",
    subtitle: String = "Masukkan PIN, Pola, atau Password HP Anda",
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
    onLegacyIntent: ((android.content.Intent) -> Unit)? = null,
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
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

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    onError("Kunci layar salah. Silakan coba lagi.")
                }
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(BiometricManager.Authenticators.DEVICE_CREDENTIAL)
            .build()
        try {
            prompt.authenticate(info)
        } catch (e: Exception) {
            onError(e.message ?: "Kunci layar HP tidak tersedia.")
        }
    } else {
        val km = activity.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        @Suppress("DEPRECATION")
        val intent = km?.createConfirmDeviceCredentialIntent(title, subtitle)
        if (intent != null && onLegacyIntent != null) {
            onLegacyIntent(intent)
        } else {
            onError("Kunci layar HP belum diaktifkan di perangkat ini.")
        }
    }
}

@Composable
fun PatternLockPad(
    modifier: Modifier = Modifier,
    dotColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    errorState: Boolean = false,
    onPatternCompleted: (List<Int>) -> Unit,
) {
    val selectedDots = remember { mutableStateListOf<Int>() }
    var currentFinger by remember { mutableStateOf<Offset?>(null) }
    val lineColor = if (errorState) StatusError else activeColor

    Box(
        modifier = modifier
            .fillMaxWidth(0.78f)
            .aspectRatio(1f)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { startOffset ->
                        selectedDots.clear()
                        currentFinger = startOffset
                        findHitDot(startOffset, size.width.toFloat(), size.height.toFloat())?.let {
                            selectedDots.add(it)
                        }
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val pos = change.position
                        currentFinger = pos
                        val hit = findHitDot(pos, size.width.toFloat(), size.height.toFloat())
                        if (hit != null && !selectedDots.contains(hit)) {
                            selectedDots.add(hit)
                        }
                    },
                    onDragEnd = {
                        currentFinger = null
                        if (selectedDots.isNotEmpty()) {
                            val result = selectedDots.toList()
                            onPatternCompleted(result)
                            selectedDots.clear()
                        }
                    },
                    onDragCancel = {
                        currentFinger = null
                        selectedDots.clear()
                    },
                )
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centers = List(9) { idx -> dotCenter(idx, size.width, size.height) }

            // Draw connecting lines
            for (i in 0 until selectedDots.size - 1) {
                val a = centers[selectedDots[i]]
                val b = centers[selectedDots[i + 1]]
                drawLine(lineColor, a, b, strokeWidth = 10f, cap = StrokeCap.Round)
            }
            val finger = currentFinger
            if (finger != null && selectedDots.isNotEmpty()) {
                drawLine(
                    lineColor.copy(alpha = 0.6f),
                    centers[selectedDots.last()],
                    finger,
                    strokeWidth = 8f,
                    cap = StrokeCap.Round,
                )
            }

            // Draw dots
            centers.forEachIndexed { idx, center ->
                val isSelected = selectedDots.contains(idx)
                if (isSelected) {
                    drawCircle(
                        color = lineColor.copy(alpha = 0.22f),
                        radius = size.minDimension * 0.085f,
                        center = center,
                    )
                }
                drawCircle(
                    color = if (isSelected) lineColor else dotColor.copy(alpha = 0.45f),
                    radius = if (isSelected) size.minDimension * 0.036f else size.minDimension * 0.028f,
                    center = center,
                )
            }
        }
    }
}

private fun dotCenter(index: Int, width: Float, height: Float): Offset {
    val col = index % 3
    val row = index / 3
    val x = width * (0.2f + col * 0.3f)
    val y = height * (0.2f + row * 0.3f)
    return Offset(x, y)
}

private fun findHitDot(pos: Offset, width: Float, height: Float): Int? {
    val hitRadius = minOf(width, height) * 0.115f
    for (i in 0 until 9) {
        val c = dotCenter(i, width, height)
        if (hypot(pos.x - c.x, pos.y - c.y) <= hitRadius) return i
    }
    return null
}

@Composable
fun WalletLockGateScreen(
    prefs: VaultPreferences,
    onUnlocked: () -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findFragmentActivity() }
    val bioAvailable = remember(context) { isBiometricAvailable(context) }
    val hasPassword = prefs.lockPasswordHash.isNotBlank() && prefs.lockPasswordSalt.isNotBlank()
    val hasPattern = prefs.lockPatternHash.isNotBlank() && prefs.lockPatternSalt.isNotBlank()
    val showBioButton = (prefs.lockBiometricEnabled || prefs.walletLockType == "BIOMETRIC") && activity != null

    var activeMode by remember(prefs.walletLockType) {
        mutableStateOf(
            when (prefs.walletLockType) {
                "PATTERN" -> "PATTERN"
                "PASSWORD" -> "PASSWORD"
                else -> if (hasPattern) "PATTERN" else if (hasPassword) "PASSWORD" else "BIOMETRIC"
            }
        )
    }
    var passwordInput by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isVerifying by remember { mutableStateOf(false) }
    var failedAttempts by remember { mutableIntStateOf(0) }
    var lockoutUntilMs by remember { mutableLongStateOf(0L) }
    var remainingLockSeconds by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(lockoutUntilMs) {
        if (lockoutUntilMs <= 0L) {
            remainingLockSeconds = 0
            return@LaunchedEffect
        }
        while (true) {
            val leftMs = lockoutUntilMs - System.currentTimeMillis()
            if (leftMs <= 0L) {
                remainingLockSeconds = 0
                lockoutUntilMs = 0L
                break
            }
            remainingLockSeconds = ((leftMs + 999L) / 1000L).toInt()
            delay(500L)
        }
    }

    fun registerFailure(baseMessage: String) {
        val next = failedAttempts + 1
        failedAttempts = next
        if (next >= 5 && next % 5 == 0) {
            val cooldownSec = (30L * (1L shl ((next / 5) - 1).coerceAtMost(3))).coerceAtMost(300L)
            lockoutUntilMs = System.currentTimeMillis() + cooldownSec * 1000L
            errorMsg = "$baseMessage Terlalu banyak percobaan salah. Tunggu $cooldownSec detik."
        } else {
            errorMsg = baseMessage
        }
    }

    // Automatically trigger biometric prompt when opening lock screen if enabled
    LaunchedEffect(showBioButton, bioAvailable) {
        if (showBioButton && bioAvailable && activity != null) {
            launchBiometricPrompt(
                activity = activity,
                onSuccess = onUnlocked,
                onError = { err -> errorMsg = err },
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(68.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Wallet terkunci",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }
            Text(
                text = "XemVault Terkunci",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "Verifikasi identitas Anda untuk membuka dompet NEM & kunci terenkripsi.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            // Switcher if multiple fallback methods exist
            if (hasPassword && hasPattern) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = activeMode == "PATTERN",
                        onClick = {
                            activeMode = "PATTERN"
                            errorMsg = null
                        },
                        label = { Text("Pola") },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    )
                    FilterChip(
                        selected = activeMode == "PASSWORD",
                        onClick = {
                            activeMode = "PASSWORD"
                            errorMsg = null
                        },
                        label = { Text("Password") },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    )
                }
            }

            if (activeMode == "PATTERN" && hasPattern) {
                Text(
                    text = "Gambar pola Anda untuk membuka wallet",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PatternLockPad(
                    errorState = errorMsg != null,
                    onPatternCompleted = { dots ->
                        if (isVerifying || remainingLockSeconds > 0) return@PatternLockPad
                        isVerifying = true
                        val encoded = WalletLockManager.encodePattern(dots)
                        scope.launch {
                            val ok = withContext(Dispatchers.Default) {
                                WalletLockManager.verifySecret(
                                    encoded,
                                    prefs.lockPatternHash,
                                    prefs.lockPatternSalt,
                                )
                            }
                            isVerifying = false
                            if (ok) {
                                failedAttempts = 0
                                errorMsg = null
                                onUnlocked()
                            } else {
                                registerFailure("Pola salah. Coba lagi.")
                            }
                        }
                    },
                )
            } else if (activeMode == "PASSWORD" && hasPassword) {
                OutlinedTextField(
                    value = passwordInput,
                    onValueChange = {
                        passwordInput = it
                        errorMsg = null
                    },
                    label = { Text("Password Wallet") },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Tampilkan atau sembunyikan password",
                            )
                        }
                    },
                    singleLine = true,
                    enabled = !isVerifying && remainingLockSeconds == 0,
                    modifier = Modifier.fillMaxWidth().testTag("lock_password_input"),
                )
                Button(
                    onClick = {
                        if (isVerifying || remainingLockSeconds > 0) return@Button
                        val candidate = passwordInput
                        isVerifying = true
                        scope.launch {
                            val ok = withContext(Dispatchers.Default) {
                                WalletLockManager.verifySecret(
                                    candidate,
                                    prefs.lockPasswordHash,
                                    prefs.lockPasswordSalt,
                                )
                            }
                            isVerifying = false
                            if (ok) {
                                passwordInput = ""
                                failedAttempts = 0
                                errorMsg = null
                                onUnlocked()
                            } else {
                                registerFailure("Password tidak cocok.")
                            }
                        }
                    },
                    enabled = passwordInput.isNotEmpty() && !isVerifying && remainingLockSeconds == 0,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("unlock_password_btn"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Text(
                        when {
                            remainingLockSeconds > 0 -> "Terkunci (${remainingLockSeconds}d)"
                            isVerifying -> "Memverifikasi…"
                            else -> "Buka Kunci Wallet"
                        }
                    )
                }
            }

            if (errorMsg != null) {
                Text(
                    text = errorMsg.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusError,
                    textAlign = TextAlign.Center,
                )
            }

            if (showBioButton && activity != null) {
                OutlinedButton(
                    onClick = {
                        errorMsg = null
                        launchBiometricPrompt(
                            activity = activity,
                            onSuccess = onUnlocked,
                            onError = { err -> errorMsg = err },
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("unlock_biometric_btn"),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                ) {
                    Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Buka dengan Sidik Jari")
                }
            }
        }
    }
}

@Composable
fun LockSetupSheetContent(
    prefs: VaultPreferences,
    onSavePassword: (password: String, biometricEnabled: Boolean, onDone: (Boolean, String) -> Unit) -> Unit,
    onSavePattern: (dots: List<Int>, biometricEnabled: Boolean, onDone: (Boolean, String) -> Unit) -> Unit,
    onSaveBiometricOnly: (onDone: (Boolean, String) -> Unit) -> Unit,
    onDisableLock: () -> Unit,
    onToggleAutoLock: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findFragmentActivity() }
    val bioAvailable = remember(context) { isBiometricAvailable(context) }
    val scope = rememberCoroutineScope()
    var reAuthPassed by remember(prefs.walletLockEnabled) { mutableStateOf(!prefs.walletLockEnabled) }
    var currentPassInput by remember { mutableStateOf("") }
    var isVerifyingCurrent by remember { mutableStateOf(false) }

    var selectedTab by remember { mutableStateOf(if (prefs.walletLockType == "PATTERN") "PATTERN" else if (prefs.walletLockType == "BIOMETRIC") "BIOMETRIC" else "PASSWORD") }
    var enableBioFallback by remember(prefs.lockBiometricEnabled) { mutableStateOf(prefs.lockBiometricEnabled && bioAvailable) }

    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var firstPattern by remember { mutableStateOf<List<Int>?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Pengaturan Kunci Wallet",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "Kredensial disimpan dengan hash PBKDF2-HMAC-SHA256 + salt acak (tidak pernah teks biasa).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (!reAuthPassed) {
            val hasPassword = prefs.lockPasswordHash.isNotBlank() && prefs.lockPasswordSalt.isNotBlank()
            val hasPattern = prefs.lockPatternHash.isNotBlank() && prefs.lockPatternSalt.isNotBlank()
            val allowBio = (prefs.lockBiometricEnabled || prefs.walletLockType == "BIOMETRIC") && activity != null && bioAvailable

            Text(
                text = "Verifikasi kunci aktif terlebih dahulu sebelum mengubah atau mematikan keamanan wallet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )

            if (prefs.walletLockType == "PATTERN" && hasPattern) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    PatternLockPad(
                        errorState = errorMsg != null,
                        onPatternCompleted = { dots ->
                            if (isVerifyingCurrent) return@PatternLockPad
                            isVerifyingCurrent = true
                            val encoded = WalletLockManager.encodePattern(dots)
                            scope.launch {
                                val ok = withContext(Dispatchers.Default) {
                                    WalletLockManager.verifySecret(encoded, prefs.lockPatternHash, prefs.lockPatternSalt)
                                }
                                isVerifyingCurrent = false
                                if (ok) {
                                    errorMsg = null
                                    reAuthPassed = true
                                } else {
                                    errorMsg = "Pola saat ini tidak cocok."
                                }
                            }
                        },
                    )
                }
            } else if (hasPassword) {
                OutlinedTextField(
                    value = currentPassInput,
                    onValueChange = {
                        currentPassInput = it
                        errorMsg = null
                    },
                    label = { Text("Password Saat Ini") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    enabled = !isVerifyingCurrent,
                    modifier = Modifier.fillMaxWidth().testTag("reauth_password_input"),
                )
                Button(
                    onClick = {
                        val candidate = currentPassInput
                        isVerifyingCurrent = true
                        scope.launch {
                            val ok = withContext(Dispatchers.Default) {
                                WalletLockManager.verifySecret(candidate, prefs.lockPasswordHash, prefs.lockPasswordSalt)
                            }
                            isVerifyingCurrent = false
                            if (ok) {
                                currentPassInput = ""
                                errorMsg = null
                                reAuthPassed = true
                            } else {
                                errorMsg = "Password saat ini salah."
                            }
                        }
                    },
                    enabled = currentPassInput.isNotEmpty() && !isVerifyingCurrent,
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("reauth_confirm_btn"),
                ) {
                    Text(if (isVerifyingCurrent) "Memverifikasi…" else "Verifikasi Password")
                }
            }

            if (allowBio && activity != null) {
                OutlinedButton(
                    onClick = {
                        errorMsg = null
                        launchBiometricPrompt(
                            activity = activity,
                            title = "Verifikasi Perubahan Kunci",
                            subtitle = "Konfirmasi identitas untuk mengubah pengaturan kunci wallet",
                            onSuccess = { reAuthPassed = true },
                            onError = { err -> errorMsg = err },
                        )
                    },
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                ) {
                    Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Verifikasi dengan Sidik Jari")
                }
            }

            if (errorMsg != null) {
                Text(text = errorMsg.orEmpty(), style = MaterialTheme.typography.bodySmall, color = StatusError)
            }
            TextButton(
                onClick = onClose,
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Batal")
            }
            return@Column
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = selectedTab == "PASSWORD",
                onClick = {
                    selectedTab = "PASSWORD"
                    errorMsg = null
                },
                label = { Text("Password") },
                leadingIcon = { Icon(Icons.Rounded.Password, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            )
            FilterChip(
                selected = selectedTab == "PATTERN",
                onClick = {
                    selectedTab = "PATTERN"
                    firstPattern = null
                    errorMsg = null
                },
                label = { Text("Pola") },
                leadingIcon = { Icon(Icons.Rounded.Pattern, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            )
            FilterChip(
                selected = selectedTab == "BIOMETRIC",
                onClick = {
                    selectedTab = "BIOMETRIC"
                    errorMsg = null
                },
                label = { Text("Sidik Jari") },
                leadingIcon = { Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            )
        }

        if (bioAvailable && selectedTab != "BIOMETRIC") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Izinkan buka dengan Sidik Jari",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Switch(
                    checked = enableBioFallback,
                    onCheckedChange = { enableBioFallback = it },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Kunci otomatis saat aplikasi di latar",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Switch(
                checked = prefs.autoLockOnBackground,
                onCheckedChange = onToggleAutoLock,
            )
        }

        when (selectedTab) {
            "PASSWORD" -> {
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        errorMsg = null
                    },
                    label = { Text("Password Baru (min. 6 karakter)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("setup_lock_password_input"),
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        errorMsg = null
                    },
                    label = { Text("Ulangi Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("setup_lock_password_confirm_input"),
                )
                Button(
                    onClick = {
                        if (password != confirmPassword) {
                            errorMsg = "Konfirmasi password tidak sama."
                        } else {
                            onSavePassword(password, enableBioFallback) { ok, msg ->
                                if (ok) onClose() else errorMsg = msg
                            }
                        }
                    },
                    enabled = password.isNotBlank() && confirmPassword.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("save_password_lock_btn"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Text("Aktifkan Kunci Password")
                }
            }

            "PATTERN" -> {
                Text(
                    text = if (firstPattern == null) {
                        "Langkah 1: Gambar pola minimal 4 titik"
                    } else {
                        "Langkah 2: Gambar ulang pola yang sama untuk konfirmasi"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    PatternLockPad(
                        errorState = errorMsg != null,
                        onPatternCompleted = { dots ->
                            val first = firstPattern
                            if (first == null) {
                                if (dots.distinct().size < WalletLockManager.MIN_PATTERN_DOTS) {
                                    errorMsg = "Hubungkan minimal ${WalletLockManager.MIN_PATTERN_DOTS} titik."
                                } else {
                                    firstPattern = dots
                                    errorMsg = null
                                }
                            } else {
                                if (dots == first) {
                                    onSavePattern(dots, enableBioFallback) { ok, msg ->
                                        if (ok) onClose() else errorMsg = msg
                                    }
                                } else {
                                    errorMsg = "Pola konfirmasi tidak cocok. Ulangi dari awal."
                                    firstPattern = null
                                }
                            }
                        },
                    )
                }
            }

            "BIOMETRIC" -> {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Fingerprint,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp),
                        )
                        Text(
                            text = if (bioAvailable) {
                                "Sensor sidik jari perangkat siap digunakan bersama kunci layar perangkat."
                            } else {
                                "Sensor biometrik belum terdaftar di perangkat. Gunakan Password atau Pola, atau daftarkan sidik jari di pengaturan HP."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Button(
                    onClick = {
                        onSaveBiometricOnly { ok, msg ->
                            if (ok) onClose() else errorMsg = msg
                        }
                    },
                    enabled = bioAvailable,
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("save_bio_lock_btn"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Text("Aktifkan Kunci Sidik Jari")
                }
            }
        }

        if (errorMsg != null) {
            Text(text = errorMsg.orEmpty(), style = MaterialTheme.typography.bodySmall, color = StatusError)
        }

        if (prefs.walletLockEnabled) {
            Spacer(Modifier.height(4.dp))
            TextButton(
                onClick = {
                    onDisableLock()
                    onClose()
                },
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("disable_wallet_lock_btn"),
            ) {
                Text("Matikan Kunci Wallet", color = StatusError)
            }
        }
    }
}

/**
 * Mandatory security verification panel shown before signing & broadcasting XEM.
 * Gives users a clear choice between Password (or Pattern if configured) and Fingerprint (Biometric).
 */
@Composable
fun SendAuthVerificationPanel(
    prefs: VaultPreferences,
    isBusy: Boolean,
    actionTitle: String = "Verifikasi Wajib Sebelum Kirim",
    actionSubtitle: String = "Pilih metode verifikasi sesuai keamanan yang aktif di HP Anda.",
    confirmLabel: String = "Verifikasi & Kirim",
    onVerified: () -> Unit,
    onCancel: () -> Unit,
    onSaveQuickPassword: (password: String, onDone: (Boolean, String) -> Unit) -> Unit = { _, cb ->
        cb(false, "Pengaturan password belum tersedia.")
    },
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findFragmentActivity() }
    val authCaps = remember(context) { getDeviceAuthCapabilities(context) }
    val hasBio = authCaps.hasBiometric && activity != null
    val hasDeviceCred = authCaps.hasDeviceCredential && activity != null
    val hasPassword = prefs.lockPasswordHash.isNotBlank() && prefs.lockPasswordSalt.isNotBlank()
    val hasPattern = prefs.lockPatternHash.isNotBlank() && prefs.lockPatternSalt.isNotBlank()
    val scope = rememberCoroutineScope()

    var passwordInput by remember { mutableStateOf("") }
    var confirmPasswordInput by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var isVerifying by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val legacyCredLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            errorMsg = null
            onVerified()
        } else {
            errorMsg = "Verifikasi kunci layar HP dibatalkan atau salah."
        }
    }

    // Build available choices strictly matching what is enrolled on this phone + configured in app
    val availableMethods = remember(hasBio, hasDeviceCred, hasPassword, hasPattern) {
        buildList {
            if (hasBio) add("BIOMETRIC")
            if (hasDeviceCred) add("DEVICE_CRED")
            if (hasPassword || (!hasBio && !hasDeviceCred)) add("PASSWORD")
            if (hasPattern) add("PATTERN")
        }
    }

    var selectedMethod by remember(availableMethods) {
        mutableStateOf(availableMethods.firstOrNull() ?: "PASSWORD")
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = actionTitle,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = actionSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Device security status indicator matching what's active on the phone
                val deviceStatusText = when {
                    hasBio && hasDeviceCred -> "Terdeteksi di HP: Sidik Jari & Kunci Layar (PIN/Pola/Password)"
                    hasBio -> "Terdeteksi di HP: Sidik Jari"
                    hasDeviceCred -> "Terdeteksi di HP: Kunci Layar (PIN/Pola/Password)"
                    else -> "Kunci layar / sidik jari HP belum aktif. Gunakan Password Wallet."
                }
                Text(
                    text = deviceStatusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (authCaps.hasAnyDeviceLock) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )

                // Choice chips matching phone capabilities
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if ("BIOMETRIC" in availableMethods) {
                        FilterChip(
                            selected = selectedMethod == "BIOMETRIC",
                            onClick = {
                                selectedMethod = "BIOMETRIC"
                                errorMsg = null
                            },
                            label = { Text("Sidik Jari", maxLines = 1) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("send_auth_bio_tab"),
                        )
                    }
                    if ("DEVICE_CRED" in availableMethods) {
                        FilterChip(
                            selected = selectedMethod == "DEVICE_CRED",
                            onClick = {
                                selectedMethod = "DEVICE_CRED"
                                errorMsg = null
                            },
                            label = { Text("PIN/PW HP", maxLines = 1) },
                            leadingIcon = {
                                Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("send_auth_device_cred_tab"),
                        )
                    }
                    if ("PASSWORD" in availableMethods) {
                        FilterChip(
                            selected = selectedMethod == "PASSWORD",
                            onClick = {
                                selectedMethod = "PASSWORD"
                                errorMsg = null
                            },
                            label = { Text("Password", maxLines = 1) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Password, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("send_auth_password_tab"),
                        )
                    }
                    if ("PATTERN" in availableMethods) {
                        FilterChip(
                            selected = selectedMethod == "PATTERN",
                            onClick = {
                                selectedMethod = "PATTERN"
                                errorMsg = null
                            },
                            label = { Text("Pola", maxLines = 1) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Pattern, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("send_auth_pattern_tab"),
                        )
                    }
                }

                when (selectedMethod) {
                    "BIOMETRIC" -> {
                        Text(
                            text = "Gunakan sensor sidik jari HP Anda untuk menyetujui pengiriman ini.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (errorMsg != null) {
                            Text(
                                text = errorMsg.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusError,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            TextButton(
                                onClick = onCancel,
                                enabled = !isBusy,
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text("Batal")
                            }
                            Button(
                                onClick = {
                                    val act = activity ?: return@Button
                                    errorMsg = null
                                    launchFingerprintOnlyPrompt(
                                        activity = act,
                                        title = "Konfirmasi dengan Sidik Jari",
                                        subtitle = "Tempelkan sidik jari Anda untuk melanjutkan",
                                        negativeButtonText = if (hasDeviceCred) "Gunakan PIN/PW HP" else "Batal",
                                        onSuccess = {
                                            errorMsg = null
                                            onVerified()
                                        },
                                        onError = { err ->
                                            errorMsg = err
                                            if (hasDeviceCred && err.contains("PIN/PW", ignoreCase = true)) {
                                                selectedMethod = "DEVICE_CRED"
                                            }
                                        },
                                    )
                                },
                                enabled = !isBusy && activity != null,
                                modifier = Modifier
                                    .weight(1.7f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("confirm_send_tx_bio_btn"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            ) {
                                Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(confirmLabel, maxLines = 1)
                            }
                        }
                    }

                    "DEVICE_CRED" -> {
                        Text(
                            text = "Gunakan PIN, Pola, atau Password kunci layar yang terpasang di HP Anda.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (errorMsg != null) {
                            Text(
                                text = errorMsg.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusError,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            TextButton(
                                onClick = onCancel,
                                enabled = !isBusy,
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text("Batal")
                            }
                            Button(
                                onClick = {
                                    val act = activity ?: return@Button
                                    errorMsg = null
                                    launchDeviceCredentialOnlyPrompt(
                                        activity = act,
                                        title = "Konfirmasi Kunci Layar HP",
                                        subtitle = "Masukkan PIN, Pola, atau Password HP Anda",
                                        onSuccess = {
                                            errorMsg = null
                                            onVerified()
                                        },
                                        onError = { err -> errorMsg = err },
                                        onLegacyIntent = { intent -> legacyCredLauncher.launch(intent) },
                                    )
                                },
                                enabled = !isBusy && activity != null,
                                modifier = Modifier
                                    .weight(1.7f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("confirm_send_tx_device_cred_btn"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            ) {
                                Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(confirmLabel, maxLines = 1)
                            }
                        }
                    }

                    "PATTERN" -> {
                        if (errorMsg != null) {
                            Text(
                                text = errorMsg.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusError,
                            )
                        }
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            PatternLockPad(
                                errorState = errorMsg != null,
                                onPatternCompleted = { dots ->
                                    if (isVerifying || isBusy) return@PatternLockPad
                                    isVerifying = true
                                    val encoded = WalletLockManager.encodePattern(dots)
                                    scope.launch {
                                        val ok = withContext(Dispatchers.Default) {
                                            WalletLockManager.verifySecret(
                                                encoded,
                                                prefs.lockPatternHash,
                                                prefs.lockPatternSalt,
                                            )
                                        }
                                        isVerifying = false
                                        if (ok) {
                                            errorMsg = null
                                            onVerified()
                                        } else {
                                            errorMsg = "Pola salah. Coba lagi."
                                        }
                                    }
                                },
                            )
                        }
                        TextButton(
                            onClick = onCancel,
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Batal")
                        }
                    }

                    else -> {
                        if (!hasPassword) {
                            Text(
                                text = "Password wallet belum dibuat. Buat password keamanan (min. 6 karakter) sekali saja untuk melindungi setiap pengiriman XEM.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedTextField(
                            value = passwordInput,
                            onValueChange = {
                                passwordInput = it
                                errorMsg = null
                            },
                            label = {
                                Text(if (hasPassword) "Masukkan Password Wallet" else "Buat Password Baru (min. 6 karakter)")
                            },
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "Tampilkan atau sembunyikan password",
                                    )
                                }
                            },
                            singleLine = true,
                            enabled = !isVerifying && !isBusy,
                            modifier = Modifier.fillMaxWidth().testTag("send_auth_password_input"),
                        )
                        if (!hasPassword) {
                            OutlinedTextField(
                                value = confirmPasswordInput,
                                onValueChange = {
                                    confirmPasswordInput = it
                                    errorMsg = null
                                },
                                label = { Text("Ulangi Password Baru") },
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                enabled = !isVerifying && !isBusy,
                                modifier = Modifier.fillMaxWidth().testTag("send_auth_password_confirm_input"),
                            )
                        }
                        if (errorMsg != null) {
                            Text(
                                text = errorMsg.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusError,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            TextButton(
                                onClick = onCancel,
                                enabled = !isBusy && !isVerifying,
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text("Batal")
                            }
                            Button(
                                onClick = {
                                    if (isVerifying || isBusy) return@Button
                                    if (hasPassword) {
                                        val candidate = passwordInput
                                        isVerifying = true
                                        scope.launch {
                                            val ok = withContext(Dispatchers.Default) {
                                                WalletLockManager.verifySecret(
                                                    candidate,
                                                    prefs.lockPasswordHash,
                                                    prefs.lockPasswordSalt,
                                                )
                                            }
                                            isVerifying = false
                                            if (ok) {
                                                passwordInput = ""
                                                errorMsg = null
                                                onVerified()
                                            } else {
                                                errorMsg = "Password tidak cocok. Silakan coba lagi."
                                            }
                                        }
                                    } else {
                                        if (passwordInput != confirmPasswordInput) {
                                            errorMsg = "Konfirmasi password tidak sama."
                                        } else {
                                            isVerifying = true
                                            onSaveQuickPassword(passwordInput) { ok, msg ->
                                                isVerifying = false
                                                if (ok) {
                                                    passwordInput = ""
                                                    confirmPasswordInput = ""
                                                    errorMsg = null
                                                    onVerified()
                                                } else {
                                                    errorMsg = msg
                                                }
                                            }
                                        }
                                    }
                                },
                                enabled = passwordInput.isNotBlank() &&
                                    (hasPassword || confirmPasswordInput.isNotBlank()) &&
                                    !isVerifying &&
                                    !isBusy,
                                modifier = Modifier
                                    .weight(1.6f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("confirm_send_tx_btn"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            ) {
                                Icon(Icons.Rounded.Password, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    when {
                                        isVerifying -> "Memverifikasi…"
                                        hasPassword -> confirmLabel
                                        else -> "Simpan & Lanjutkan"
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
