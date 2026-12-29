package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddModerator
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.security.GeneratedNemWallet
import com.example.core.security.NemAddressValidator
import com.example.core.security.NemCryptoEngine
import com.example.core.security.NemNetwork
import com.example.core.security.NemQrParser
import com.example.core.security.ParsedNemQr
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.MonoDataText
import com.example.ui.theme.NemCyan
import com.example.ui.theme.NemCyanDark
import com.example.ui.theme.NemGold
import com.example.ui.theme.NemGoldDark
import com.example.ui.theme.NemTeal
import com.example.ui.theme.NemTealDark
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.StatusError
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.util.EnumMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

private enum class AddWalletStep {
    CHOOSE_METHOD,
    CREATE_NEW_PQ,
    RESTORE_MNEMONIC,
    SCAN_PC_QR,
    DECRYPT_PC_QR,
    CREATE_NEW,
}

@Composable
fun AddWalletSheetContent(
    onCancel: () -> Unit,
    onSubmit: (
        label: String,
        address: String,
        privKey: String?,
        pqProtected: Boolean,
        hasMnemonicBackup: Boolean,
        pqFingerprint: String,
        derivationIndex: Int,
        setError: (String) -> Unit,
    ) -> Unit,
    onNotify: (String) -> Unit,
) {
    var step by remember { mutableStateOf(AddWalletStep.CHOOSE_METHOD) }
    var pendingEncryptedQr by remember { mutableStateOf<ParsedNemQr.EncryptedPcWallet?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (step) {
            AddWalletStep.CHOOSE_METHOD -> {
                Text(
                    text = "Tambah Wallet NEM",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Pilih cara membuat atau menghubungkan dompet XEM Anda. Semua kunci dilindungi Android Keystore AES-256-GCM.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                MethodChoiceCard(
                    icon = Icons.Rounded.AddModerator,
                    title = "Buat Wallet Baru (Frasa Kata Kuantum)",
                    subtitle = "12 / 24 kata BIP-39 + kata sandi tambahan, diverifikasi kuis & dilindungi Kyber-1024 + Dilithium-3",
                    badgeText = "Paling Aman • Tahan Kuantum",
                    accentColor = NemCyan,
                    bgColor = NemCyanDark,
                    modifier = Modifier.testTag("choose_create_pq_wallet_btn"),
                    onClick = { step = AddWalletStep.CREATE_NEW_PQ },
                )

                MethodChoiceCard(
                    icon = Icons.Rounded.Refresh,
                    title = "Pulihkan dari Frasa Kata (12/24 Kata)",
                    subtitle = "Masukkan frasa pemulihan BIP-39 dan kata sandi opsional Anda",
                    badgeText = "Pemulihan SHA3-512",
                    accentColor = NemGold,
                    bgColor = NemGoldDark,
                    modifier = Modifier.testTag("choose_restore_mnemonic_btn"),
                    onClick = { step = AddWalletStep.RESTORE_MNEMONIC },
                )

                MethodChoiceCard(
                    icon = Icons.Rounded.QrCodeScanner,
                    title = "Scan Barcode Wallet XEM PC",
                    subtitle = "Pindai QR Export dari NanoWallet PC (terenkripsi atau alamat publik)",
                    badgeText = "Kompatibel PC",
                    accentColor = NemTeal,
                    bgColor = NemTealDark,
                    modifier = Modifier.testTag("choose_scan_qr_wallet_btn"),
                    onClick = { step = AddWalletStep.SCAN_PC_QR },
                )

                TextButton(
                    onClick = onCancel,
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Tutup")
                }
            }

            AddWalletStep.CREATE_NEW_PQ -> {
                CreateQuantumMnemonicStep(
                    onBack = { step = AddWalletStep.CHOOSE_METHOD },
                    onNotify = onNotify,
                    onSave = { label, addr, privKey, fp, idx, setError ->
                        onSubmit(label, addr, privKey, true, true, fp, idx, setError)
                    },
                )
            }

            AddWalletStep.RESTORE_MNEMONIC -> {
                RestoreFromMnemonicStep(
                    onBack = { step = AddWalletStep.CHOOSE_METHOD },
                    onSave = { label, addr, privKey, fp, idx, setError ->
                        onSubmit(label, addr, privKey, true, true, fp, idx, setError)
                    },
                )
            }

            AddWalletStep.SCAN_PC_QR -> {
                ScanPcQrStep(
                    onBack = { step = AddWalletStep.CHOOSE_METHOD },
                    onParsed = { parsed, setError ->
                        when (parsed) {
                            is ParsedNemQr.AddressOnly -> {
                                val label = parsed.label ?: "Wallet XEM PC (${parsed.network.label})"
                                onSubmit(label, parsed.address, null, false, false, "", 0, setError)
                            }
                            is ParsedNemQr.PlainPrivateKey -> {
                                val derived = NemCryptoEngine.deriveFromPrivateKeyHex(parsed.privateKeyHex, parsed.network)
                                derived.fold(
                                    onSuccess = { gen ->
                                        onSubmit(
                                            parsed.label ?: "Wallet XEM PC (${parsed.network.label})",
                                            gen.address,
                                            gen.privateKeyHex,
                                            false,
                                            false,
                                            "",
                                            0,
                                            setError,
                                        )
                                    },
                                    onFailure = { err -> setError(err.message ?: "Private key tidak valid") },
                                )
                            }
                            is ParsedNemQr.EncryptedPcWallet -> {
                                pendingEncryptedQr = parsed
                                step = AddWalletStep.DECRYPT_PC_QR
                            }
                            is ParsedNemQr.Invalid -> setError(parsed.reason)
                        }
                    },
                )
            }

            AddWalletStep.DECRYPT_PC_QR -> {
                val enc = pendingEncryptedQr
                if (enc == null) {
                    step = AddWalletStep.SCAN_PC_QR
                } else {
                    DecryptPcQrStep(
                        encrypted = enc,
                        onBack = { step = AddWalletStep.SCAN_PC_QR },
                        onDecrypted = { label, addr, privKey, setError ->
                            onSubmit(label, addr, privKey, false, false, "", 0, setError)
                        },
                    )
                }
            }

            AddWalletStep.CREATE_NEW -> {
                CreateNewWalletStep(
                    onBack = { step = AddWalletStep.CHOOSE_METHOD },
                    onNotify = onNotify,
                    onSave = { label, addr, privKey, setError ->
                        onSubmit(label, addr, privKey, false, false, "", 0, setError)
                    },
                )
            }
        }
    }
}

@Composable
private fun MethodChoiceCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeText: String,
    accentColor: Color,
    bgColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = SlateElevated,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = bgColor,
                modifier = Modifier.size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = title, tint = accentColor, modifier = Modifier.size(24.dp))
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = accentColor,
                )
            }
        }
    }
}

@Composable
private fun ScanPcQrStep(
    onBack: () -> Unit,
    onParsed: (ParsedNemQr, setError: (String) -> Unit) -> Unit,
) {
    val context = LocalContext.current
    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCameraPerm = granted
    }
    var torchOn by remember { mutableStateOf(false) }
    var usePasteFallback by remember { mutableStateOf(false) }
    var pastedText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var scanSessionKey by remember { mutableStateOf(0) }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
        }
        Text(
            text = "Scan Barcode Wallet PC",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = !usePasteFallback,
            onClick = {
                usePasteFallback = false
                errorMsg = null
            },
            label = { Text("Kamera QR") },
            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NemTealDark, selectedLabelColor = NemTeal),
        )
        FilterChip(
            selected = usePasteFallback,
            onClick = {
                usePasteFallback = true
                errorMsg = null
            },
            label = { Text("Tempel Teks QR / Alamat") },
            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("qr_paste_fallback_tab"),
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NemTealDark, selectedLabelColor = NemTeal),
        )
    }

    if (!usePasteFallback) {
        if (!hasCameraPerm) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SlateElevated,
                border = BorderStroke(1.dp, SlateBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, tint = NemTeal, modifier = Modifier.size(36.dp))
                    Text(
                        text = "Izin Kamera Diperlukan",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Arahkan kamera ke barcode / QR Export di layar aplikasi Wallet XEM (NanoWallet) PC Anda.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Button(
                        onClick = { permLauncher.launch(Manifest.permission.CAMERA) },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("request_camera_perm_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = NemTeal, contentColor = ObsidianBackground),
                    ) {
                        Text("Izinkan Kamera & Mulai Scan")
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black),
            ) {
                CameraQrPreview(
                    torchEnabled = torchOn,
                    resetKey = scanSessionKey,
                    onCodeScanned = { code ->
                        val parsed = NemQrParser.parse(code)
                        onParsed(parsed) { err ->
                            errorMsg = err
                        }
                    },
                )
                ScannerViewfinderOverlay()
                IconButton(
                    onClick = { torchOn = !torchOn },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .background(ObsidianBackground.copy(alpha = 0.65f), CircleShape),
                ) {
                    Icon(
                        imageVector = if (torchOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                        contentDescription = "Nyalakan atau matikan lampu flash",
                        tint = if (torchOn) NemGold else Color.White,
                    )
                }
            }
            Text(
                text = "Mendukung QR Export NanoWallet PC (type 3 terenkripsi), QR Alamat Publik (type 2), alamat N…/T…, dan private key hex.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    } else {
        OutlinedTextField(
            value = pastedText,
            onValueChange = {
                pastedText = it
                errorMsg = null
            },
            label = { Text("Teks JSON QR / Alamat NEM / Private Key") },
            placeholder = { Text("{\"v\":2,\"type\":3,...} atau N…") },
            minLines = 3,
            maxLines = 5,
            modifier = Modifier.fillMaxWidth().testTag("qr_paste_input"),
        )
        Button(
            onClick = {
                val parsed = NemQrParser.parse(pastedText)
                onParsed(parsed) { err -> errorMsg = err }
            },
            enabled = pastedText.isNotBlank(),
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("qr_paste_submit_btn"),
            colors = ButtonDefaults.buttonColors(containerColor = NemTeal, contentColor = ObsidianBackground),
        ) {
            Text("Proses & Impor Wallet")
        }
    }

    if (errorMsg != null) {
        Text(text = errorMsg.orEmpty(), style = MaterialTheme.typography.bodySmall, color = StatusError)
        if (!usePasteFallback) {
            OutlinedButton(
                onClick = {
                    errorMsg = null
                    scanSessionKey++
                },
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("qr_retry_scan_btn"),
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Pindai Ulang Barcode")
            }
        }
    }
}

@Composable
private fun CameraQrPreview(
    torchEnabled: Boolean,
    resetKey: Int,
    onCodeScanned: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val handled = remember(resetKey) { AtomicBoolean(false) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(torchEnabled, cameraRef) {
        cameraRef?.cameraControl?.enableTorch(torchEnabled)
        onDispose {}
    }

    DisposableEffect(Unit) {
        onDispose { analysisExecutor.shutdown() }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            val previewView = PreviewView(ctx).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }
            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
            cameraProviderFuture.addListener({
                val provider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val hints = EnumMap<DecodeHintType, Any>(DecodeHintType::class.java).apply {
                    put(DecodeHintType.POSSIBLE_FORMATS, listOf(BarcodeFormat.QR_CODE))
                    put(DecodeHintType.TRY_HARDER, true)
                    put(DecodeHintType.CHARACTER_SET, "UTF-8")
                }
                val reader = MultiFormatReader().apply { setHints(hints) }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                    try {
                        if (handled.get()) return@setAnalyzer
                        val plane = imageProxy.planes.firstOrNull() ?: return@setAnalyzer
                        val rawWidth = imageProxy.width
                        val rawHeight = imageProxy.height
                        val rowStride = plane.rowStride
                        val pixelStride = plane.pixelStride
                        val buffer = plane.buffer
                        buffer.rewind()

                        // Extract tightly packed Y-plane respecting rowStride & pixelStride
                        val yData = ByteArray(rawWidth * rawHeight)
                        if (rowStride == rawWidth && pixelStride == 1) {
                            buffer.get(yData, 0, minOf(yData.size, buffer.remaining()))
                        } else {
                            val rowBuffer = ByteArray(rowStride)
                            for (row in 0 until rawHeight) {
                                val bytesToRead = minOf(rowStride, buffer.remaining())
                                if (bytesToRead <= 0) break
                                buffer.get(rowBuffer, 0, bytesToRead)
                                val rowOffset = row * rawWidth
                                for (col in 0 until rawWidth) {
                                    val srcIdx = col * pixelStride
                                    if (srcIdx < bytesToRead) {
                                        yData[rowOffset + col] = rowBuffer[srcIdx]
                                    }
                                }
                            }
                        }

                        val rotation = imageProxy.imageInfo.rotationDegrees
                        val (decodeData, decodeW, decodeH) = when (rotation) {
                            90 -> rotateYuv90(yData, rawWidth, rawHeight)
                            180 -> rotateYuv180(yData, rawWidth, rawHeight)
                            270 -> rotateYuv270(yData, rawWidth, rawHeight)
                            else -> Triple(yData, rawWidth, rawHeight)
                        }

                        val source = PlanarYUVLuminanceSource(
                            decodeData,
                            decodeW,
                            decodeH,
                            0,
                            0,
                            decodeW,
                            decodeH,
                            false,
                        )
                        val result = runCatching {
                            reader.decodeWithState(BinaryBitmap(HybridBinarizer(source)))
                        }.getOrNull() ?: runCatching {
                            // Invert luminance fallback for dark-mode PC displays (white QR on dark screen)
                            reader.decodeWithState(BinaryBitmap(HybridBinarizer(source.invert())))
                        }.getOrNull()

                        if (result != null && result.text.isNotBlank()) {
                            if (handled.compareAndSet(false, true)) {
                                ContextCompat.getMainExecutor(context).execute {
                                    onCodeScanned(result.text)
                                }
                            }
                        }
                    } finally {
                        reader.reset()
                        imageProxy.close()
                    }
                }
                runCatching {
                    provider.unbindAll()
                    cameraRef = provider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis,
                    )
                }
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        },
    )
}

private fun rotateYuv90(data: ByteArray, width: Int, height: Int): Triple<ByteArray, Int, Int> {
    val out = ByteArray(width * height)
    var i = 0
    for (x in 0 until width) {
        for (y in height - 1 downTo 0) {
            out[i++] = data[y * width + x]
        }
    }
    return Triple(out, height, width)
}

private fun rotateYuv180(data: ByteArray, width: Int, height: Int): Triple<ByteArray, Int, Int> {
    val out = ByteArray(width * height)
    val maxIdx = width * height - 1
    for (i in 0..maxIdx) {
        out[i] = data[maxIdx - i]
    }
    return Triple(out, width, height)
}

private fun rotateYuv270(data: ByteArray, width: Int, height: Int): Triple<ByteArray, Int, Int> {
    val out = ByteArray(width * height)
    var i = 0
    for (x in width - 1 downTo 0) {
        for (y in 0 until height) {
            out[i++] = data[y * width + x]
        }
    }
    return Triple(out, height, width)
}

@Composable
private fun ScannerViewfinderOverlay() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val boxSize = size.minDimension * 0.62f
        val left = (size.width - boxSize) / 2f
        val top = (size.height - boxSize) / 2f
        val cornerLen = boxSize * 0.16f
        val stroke = 4.dp.toPx()
        val accent = NemTeal

        // Dim outer frame
        drawRect(Color.Black.copy(alpha = 0.35f), Offset.Zero, Size(size.width, top))
        drawRect(Color.Black.copy(alpha = 0.35f), Offset(0f, top + boxSize), Size(size.width, size.height - (top + boxSize)))
        drawRect(Color.Black.copy(alpha = 0.35f), Offset(0f, top), Size(left, boxSize))
        drawRect(Color.Black.copy(alpha = 0.35f), Offset(left + boxSize, top), Size(size.width - (left + boxSize), boxSize))

        // Top-left
        drawLine(accent, Offset(left, top), Offset(left + cornerLen, top), stroke, StrokeCap.Round)
        drawLine(accent, Offset(left, top), Offset(left, top + cornerLen), stroke, StrokeCap.Round)
        // Top-right
        drawLine(accent, Offset(left + boxSize, top), Offset(left + boxSize - cornerLen, top), stroke, StrokeCap.Round)
        drawLine(accent, Offset(left + boxSize, top), Offset(left + boxSize, top + cornerLen), stroke, StrokeCap.Round)
        // Bottom-left
        drawLine(accent, Offset(left, top + boxSize), Offset(left + cornerLen, top + boxSize), stroke, StrokeCap.Round)
        drawLine(accent, Offset(left, top + boxSize), Offset(left, top + boxSize - cornerLen), stroke, StrokeCap.Round)
        // Bottom-right
        drawLine(accent, Offset(left + boxSize, top + boxSize), Offset(left + boxSize - cornerLen, top + boxSize), stroke, StrokeCap.Round)
        drawLine(accent, Offset(left + boxSize, top + boxSize), Offset(left + boxSize, top + boxSize - cornerLen), stroke, StrokeCap.Round)
    }
}

@Composable
private fun DecryptPcQrStep(
    encrypted: ParsedNemQr.EncryptedPcWallet,
    onBack: () -> Unit,
    onDecrypted: (label: String, address: String, privKeyHex: String, setError: (String) -> Unit) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var network by remember(encrypted.suggestedNetwork) { mutableStateOf(encrypted.suggestedNetwork) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
        }
        Text(
            text = "Buka Enkripsi Wallet PC",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }

    Surface(shape = RoundedCornerShape(12.dp), color = NemCyanDark, modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = NemCyan, modifier = Modifier.size(18.dp))
            Text(
                text = "QR terdeteksi: ${encrypted.walletName}. Masukkan password Wallet XEM PC Anda untuk dekripsi lokal di perangkat.",
                style = MaterialTheme.typography.bodySmall,
                color = NemCyan,
            )
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NemNetwork.entries.forEach { net ->
            FilterChip(
                selected = network == net,
                onClick = { network = net },
                label = { Text(net.label) },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            )
        }
    }

    OutlinedTextField(
        value = password,
        onValueChange = {
            password = it
            errorMsg = null
        },
        label = { Text("Password Wallet XEM PC") },
        visualTransformation = PasswordVisualTransformation(),
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("pc_qr_password_input"),
    )

    if (errorMsg != null) {
        Text(text = errorMsg.orEmpty(), style = MaterialTheme.typography.bodySmall, color = StatusError)
    }

    Button(
        onClick = {
            val privRes = NemQrParser.decryptNanoWalletQr(encrypted.encryptedPrivKeyHex, encrypted.saltHex, password)
            privRes.fold(
                onSuccess = { privHex ->
                    val derived = NemCryptoEngine.deriveFromPrivateKeyHex(privHex, network)
                    derived.fold(
                        onSuccess = { gen ->
                            val expected = encrypted.expectedAddress
                            if (expected != null && !gen.address.equals(expected, ignoreCase = true)) {
                                errorMsg = "Alamat hasil dekripsi (${NemAddressValidator.shortenAddress(gen.address)}) tidak cocok dengan alamat di QR (${NemAddressValidator.shortenAddress(expected)}). Periksa password Anda."
                            } else {
                                onDecrypted(encrypted.walletName, gen.address, gen.privateKeyHex) { err -> errorMsg = err }
                            }
                        },
                        onFailure = { err -> errorMsg = err.message ?: "Gagal membentuk alamat NEM" },
                    )
                },
                onFailure = { err -> errorMsg = err.message ?: "Password tidak cocok" },
            )
        },
        enabled = password.isNotEmpty(),
        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("decrypt_pc_qr_btn"),
        colors = ButtonDefaults.buttonColors(containerColor = NemTeal, contentColor = ObsidianBackground),
    ) {
        Text("Dekripsi & Simpan ke Keystore")
    }
}

@Composable
private fun CreateNewWalletStep(
    onBack: () -> Unit,
    onNotify: (String) -> Unit,
    onSave: (label: String, address: String, privKeyHex: String, setError: (String) -> Unit) -> Unit,
) {
    val context = LocalContext.current
    var label by remember { mutableStateOf("") }
    var network by remember { mutableStateOf(NemNetwork.MAINNET) }
    var generated by remember(network) { mutableStateOf<GeneratedNemWallet>(NemCryptoEngine.generateNewWallet(network)) }
    var showPrivKey by remember { mutableStateOf(false) }
    var backedUp by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
        }
        Text(
            text = "Buat Wallet NEM Baru",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }

    OutlinedTextField(
        value = label,
        onValueChange = { label = it },
        label = { Text("Nama Wallet") },
        placeholder = { Text("Misal: Vault Utama") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("new_wallet_label_input"),
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NemNetwork.entries.forEach { net ->
                FilterChip(
                    selected = network == net,
                    onClick = {
                        network = net
                        backedUp = false
                    },
                    label = { Text(net.label) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NemTealDark, selectedLabelColor = NemTeal),
                )
            }
        }
        IconButton(
            onClick = {
                generated = NemCryptoEngine.generateNewWallet(network)
                backedUp = false
            },
            modifier = Modifier.testTag("regenerate_keypair_btn"),
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = "Buat kunci baru", tint = NemCyan)
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SlateElevated,
        border = BorderStroke(1.dp, NemTeal.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Alamat NEM (${network.label})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = NemAddressValidator.formatAddress(generated.address),
                style = MonoDataText.copy(fontWeight = FontWeight.Bold),
                color = NemTeal,
            )
            OutlinedButton(
                onClick = {
                    copyToClipboard(context, "Alamat NEM Baru", generated.address)
                    onNotify("Alamat NEM baru disalin")
                },
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Salin Alamat")
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = NemGoldDark.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, NemGold.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = NemGold, modifier = Modifier.size(18.dp))
                Text("Cadangkan Private Key Anda!", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = NemGold)
            }
            OutlinedTextField(
                value = generated.privateKeyHex,
                onValueChange = {},
                readOnly = true,
                label = { Text("Private Key Hex (Rahasia)") },
                visualTransformation = if (showPrivKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showPrivKey = !showPrivKey }) {
                        Icon(
                            imageVector = if (showPrivKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (showPrivKey) "Sembunyikan private key" else "Tampilkan private key",
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(
                onClick = {
                    copyToClipboard(context, "Private Key NEM", generated.privateKeyHex, sensitive = true)
                    onNotify("Private key disalin — simpan di tempat offline yang aman!")
                },
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                border = BorderStroke(1.dp, NemGold.copy(alpha = 0.6f)),
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = NemGold, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Salin Private Key", color = NemGold)
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { backedUp = !backedUp },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = backedUp, onCheckedChange = { backedUp = it }, modifier = Modifier.testTag("confirm_backup_checkbox"))
        Text(
            text = "Saya sudah mencadangkan private key saya dan paham kunci yang hilang tidak dapat dipulihkan.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }

    if (errorMsg != null) {
        Text(text = errorMsg.orEmpty(), style = MaterialTheme.typography.bodySmall, color = StatusError)
    }

    Button(
        onClick = {
            onSave(
                label.ifBlank { "Wallet ${network.label}" },
                generated.address,
                generated.privateKeyHex,
            ) { err -> errorMsg = err }
        },
        enabled = backedUp,
        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp).testTag("create_wallet_confirm_btn"),
        colors = ButtonDefaults.buttonColors(containerColor = NemTeal, contentColor = ObsidianBackground),
    ) {
        Text("Simpan & Aktifkan Wallet")
    }
}
