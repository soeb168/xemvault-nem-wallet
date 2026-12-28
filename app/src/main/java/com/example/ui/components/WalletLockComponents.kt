package com.example.ui.components

import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import kotlin.math.hypot

fun Context.findFragmentActivity(): FragmentActivity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is FragmentActivity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

fun isBiometricAvailable(context: Context): Boolean {
    val manager = BiometricManager.from(context)
    val result = manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK)
    return result == BiometricManager.BIOMETRIC_SUCCESS
}

fun launchBiometricPrompt(
    activity: FragmentActivity,
    title: String = "Buka Kunci XemVault",
    subtitle: String = "Gunakan sidik jari untuk mengakses wallet Anda",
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
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )
        .build()
    prompt.authenticate(info)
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
                        val encoded = WalletLockManager.encodePattern(dots)
                        val ok = WalletLockManager.verifySecret(
                            encoded,
                            prefs.lockPatternHash,
                            prefs.lockPatternSalt,
                        )
                        if (ok) {
                            errorMsg = null
                            onUnlocked()
                        } else {
                            errorMsg = "Pola salah. Coba lagi."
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
                    modifier = Modifier.fillMaxWidth().testTag("lock_password_input"),
                )
                Button(
                    onClick = {
                        val ok = WalletLockManager.verifySecret(
                            passwordInput,
                            prefs.lockPasswordHash,
                            prefs.lockPasswordSalt,
                        )
                        if (ok) {
                            passwordInput = ""
                            errorMsg = null
                            onUnlocked()
                        } else {
                            errorMsg = "Password tidak cocok."
                        }
                    },
                    enabled = passwordInput.isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("unlock_password_btn"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Text("Buka Kunci Wallet")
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
    val bioAvailable = remember(context) { isBiometricAvailable(context) }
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
