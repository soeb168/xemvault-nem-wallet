package com.example.core.security

import java.security.MessageDigest
import java.util.Locale

data class ApostilleProof(
    val label: String,
    val sha256Hex: String,
    val payloadHex: String,
    val byteLength: Int,
)

/**
 * Generates authentic NEM NIS1 public Apostille notarization payloads.
 * Header format: "fe4e5459" (NTY magic) + "01" (SHA-256) + 32-byte digest hex.
 */
object ApostilleHelper {
    private const val APOSTILLE_PUBLIC_SHA256_PREFIX = "fe4e545901"

    fun createFromText(label: String, content: String): ApostilleProof {
        val bytes = content.toByteArray(Charsets.UTF_8)
        return createFromBytes(label.ifBlank { "Teks Dokumen" }, bytes)
    }

    fun createFromBytes(label: String, bytes: ByteArray): ApostilleProof {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val hex = digest.joinToString("") { String.format(Locale.US, "%02x", it) }
        return ApostilleProof(
            label = label,
            sha256Hex = hex,
            payloadHex = APOSTILLE_PUBLIC_SHA256_PREFIX + hex,
            byteLength = bytes.size,
        )
    }
}
