package com.example.core.security

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/**
 * Generates real, scannable ZXing QR codes formatted for NEM NIS1 wallet
 * receive payloads (NanoWallet / Symbol-style JSON QR payload).
 */
object QrCodeGenerator {
    fun buildNemInvoicePayload(address: String, amountMicro: Long = 0L, message: String = ""): String {
        val cleanAddr = NemAddressValidator.normalizeAddress(address)
        val safeMsg = message.replace("\\", "\\\\").replace("\"", "\\\"").take(128)
        return "{\"v\":2,\"type\":2,\"data\":{\"addr\":\"$cleanAddr\",\"amount\":$amountMicro,\"msg\":\"$safeMsg\"}}"
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
        if (content.isBlank()) return null
        return runCatching {
            val hints = mapOf(
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                EncodeHintType.MARGIN to 2,
                EncodeHintType.CHARACTER_SET to "UTF-8",
            )
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val pixels = IntArray(sizePx * sizePx)
            val dark = Color.parseColor("#0B0F17")
            val light = Color.parseColor("#FFFFFF")
            for (y in 0 until sizePx) {
                val offset = y * sizePx
                for (x in 0 until sizePx) {
                    pixels[offset + x] = if (matrix.get(x, y)) dark else light
                }
            }
            Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
            }
        }.getOrNull()
    }
}
