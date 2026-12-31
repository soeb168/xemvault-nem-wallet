package com.example.ui.components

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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.security.NemQrParser
import com.example.core.security.ParsedNemQr
import com.example.ui.theme.NemGold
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

enum class RecipientScanMode { SEND, ADD_CONTACT }

/**
 * Shared CameraX + ZXing QR scanner preview that cleanly unbinds the camera and shuts down
 * its analyzer executor when disposed.
 */
@Composable
fun CameraQrPreview(
    torchEnabled: Boolean,
    resetKey: Int,
    onCodeScanned: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val handled = remember(resetKey) { AtomicBoolean(false) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var providerRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(torchEnabled, cameraRef) {
        cameraRef?.cameraControl?.enableTorch(torchEnabled)
        onDispose {}
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { providerRef?.unbindAll() }
            analysisExecutor.shutdown()
        }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            val previewView = PreviewView(ctx).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }
            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
            cameraProviderFuture.addListener({
                val provider = runCatching { cameraProviderFuture.get() }.getOrNull() ?: return@addListener
                providerRef = provider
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

@Composable
fun ScannerViewfinderOverlay() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val boxSize = size.minDimension * 0.62f
        val left = (size.width - boxSize) / 2f
        val top = (size.height - boxSize) / 2f
        val cornerLen = boxSize * 0.16f
        val stroke = 4.dp.toPx()
        val accent = NemTeal

        drawRect(Color.Black.copy(alpha = 0.35f), Offset.Zero, Size(size.width, top))
        drawRect(Color.Black.copy(alpha = 0.35f), Offset(0f, top + boxSize), Size(size.width, size.height - (top + boxSize)))
        drawRect(Color.Black.copy(alpha = 0.35f), Offset(0f, top), Size(left, boxSize))
        drawRect(Color.Black.copy(alpha = 0.35f), Offset(left + boxSize, top), Size(size.width - (left + boxSize), boxSize))

        drawLine(accent, Offset(left, top), Offset(left + cornerLen, top), stroke, StrokeCap.Round)
        drawLine(accent, Offset(left, top), Offset(left, top + cornerLen), stroke, StrokeCap.Round)
        drawLine(accent, Offset(left + boxSize, top), Offset(left + boxSize - cornerLen, top), stroke, StrokeCap.Round)
        drawLine(accent, Offset(left + boxSize, top), Offset(left + boxSize, top + cornerLen), stroke, StrokeCap.Round)
        drawLine(accent, Offset(left, top + boxSize), Offset(left + cornerLen, top + boxSize), stroke, StrokeCap.Round)
        drawLine(accent, Offset(left, top + boxSize), Offset(left, top + boxSize - cornerLen), stroke, StrokeCap.Round)
        drawLine(accent, Offset(left + boxSize, top + boxSize), Offset(left + boxSize - cornerLen, top + boxSize), stroke, StrokeCap.Round)
        drawLine(accent, Offset(left + boxSize, top + boxSize), Offset(left + boxSize, top + boxSize - cornerLen), stroke, StrokeCap.Round)
    }
}

/**
 * Hardened QR/barcode scanner sheet for sending XEM or adding a public contact.
 * Explicitly rejects private keys and encrypted PC wallet exports so secrets are never
 * placed into recipient or contact fields.
 */
@Composable
fun RecipientQrScannerSheetContent(
    initialMode: RecipientScanMode = RecipientScanMode.SEND,
    onAddressForSend: (address: String, amountMicro: Long, message: String, label: String?) -> Unit,
    onAddressForContact: (address: String, label: String?) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var scanMode by remember(initialMode) { mutableStateOf(initialMode) }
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
    var scanSessionKey by remember { mutableIntStateOf(0) }

    fun handleRawPayload(raw: String) {
        when (val parsed = NemQrParser.parse(raw)) {
            is ParsedNemQr.AddressOnly -> {
                errorMsg = null
                if (scanMode == RecipientScanMode.SEND) {
                    onAddressForSend(parsed.address, parsed.amountMicro, parsed.message, parsed.label)
                } else {
                    onAddressForContact(parsed.address, parsed.label)
                }
            }
            is ParsedNemQr.PlainPrivateKey,
            is ParsedNemQr.EncryptedPcWallet -> {
                errorMsg = "Keamanan: QR ini berisi kunci privat rahasia, bukan alamat penerima publik. Gunakan menu Tambah Wallet jika ingin mengimpor dompet."
            }
            is ParsedNemQr.Invalid -> {
                errorMsg = parsed.reason
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Scan Barcode NEM (QR)",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            IconButton(onClick = onClose, modifier = Modifier.testTag("close_recipient_qr_btn")) {
                Icon(Icons.Rounded.Close, contentDescription = "Tutup pemindai barcode")
            }
        }

        // Action mode selector: Send XEM or Add Contact
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = scanMode == RecipientScanMode.SEND,
                onClick = {
                    scanMode = RecipientScanMode.SEND
                    errorMsg = null
                },
                label = { Text("Kirim ke Alamat") },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("qr_mode_send_chip"),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = NemTealDark,
                    selectedLabelColor = NemTeal,
                ),
            )
            FilterChip(
                selected = scanMode == RecipientScanMode.ADD_CONTACT,
                onClick = {
                    scanMode = RecipientScanMode.ADD_CONTACT
                    errorMsg = null
                },
                label = { Text("Tambah Kontak") },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("qr_mode_contact_chip"),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = NemTealDark,
                    selectedLabelColor = NemTeal,
                ),
            )
        }

        // Input mode selector: Camera vs Paste fallback
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !usePasteFallback,
                onClick = {
                    usePasteFallback = false
                    errorMsg = null
                },
                label = { Text("Kamera QR") },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            )
            FilterChip(
                selected = usePasteFallback,
                onClick = {
                    usePasteFallback = true
                    errorMsg = null
                },
                label = { Text("Tempel Teks QR / Alamat") },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("recipient_qr_paste_tab"),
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
                        Icon(
                            Icons.Rounded.QrCodeScanner,
                            contentDescription = null,
                            tint = NemTeal,
                            modifier = Modifier.size(36.dp),
                        )
                        Text(
                            text = "Izin Kamera Diperlukan",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (scanMode == RecipientScanMode.SEND) {
                                "Izinkan kamera untuk memindai barcode alamat penerima / invoice XEM."
                            } else {
                                "Izinkan kamera untuk memindai barcode alamat kontak baru."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Button(
                            onClick = { permLauncher.launch(Manifest.permission.CAMERA) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("recipient_qr_request_cam_btn"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NemTeal,
                                contentColor = ObsidianBackground,
                            ),
                        ) {
                            Text("Izinkan Kamera & Scan Barcode")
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
                        onCodeScanned = ::handleRawPayload,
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
                    text = if (scanMode == RecipientScanMode.SEND) {
                        "Arahkan kamera ke QR alamat NEM (N…/T…) atau QR invoice NanoWallet. Nominal & memo akan terisi otomatis."
                    } else {
                        "Arahkan kamera ke QR alamat NEM publik untuk langsung menyimpannya sebagai kontak."
                    },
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
                label = { Text("Teks QR Invoice / Alamat NEM") },
                placeholder = { Text("N… atau {\"v\":2,\"type\":2,\"data\":{...}}") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth().testTag("recipient_qr_paste_input"),
            )
            Button(
                onClick = { handleRawPayload(pastedText) },
                enabled = pastedText.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("recipient_qr_paste_submit_btn"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NemTeal,
                    contentColor = ObsidianBackground,
                ),
            ) {
                Text(if (scanMode == RecipientScanMode.SEND) "Gunakan untuk Kirim XEM" else "Lanjut Simpan Kontak")
            }
        }

        if (errorMsg != null) {
            Text(
                text = errorMsg.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = StatusError,
            )
            if (!usePasteFallback) {
                OutlinedButton(
                    onClick = {
                        errorMsg = null
                        scanSessionKey++
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("recipient_qr_retry_btn"),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Pindai Ulang Barcode")
                }
            }
        }
    }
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
