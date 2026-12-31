package com.example.core.security

import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

data class PcWalletAccountEntry(
    val indexKey: String,
    val label: String,
    val address: String?,
    val network: NemNetwork,
    val algo: String,
    val encryptedHex: String,
    val ivHex: String,
    val isBrain: Boolean,
    val walletName: String,
) {
    val requiresPassword: Boolean
        get() = algo.equals("pass:enc", ignoreCase = true) ||
            algo.equals("pass:6k", ignoreCase = true) ||
            algo.equals("pass:bip32", ignoreCase = true) ||
            encryptedHex.isNotBlank()

    val isHardwareUnsupported: Boolean
        get() = algo.equals("trezor", ignoreCase = true) || algo.equals("ledger", ignoreCase = true)
}

sealed interface ParsedPcWalletPayload {
    data class WltFile(
        val walletName: String,
        val accounts: List<PcWalletAccountEntry>,
    ) : ParsedPcWalletPayload

    data class QrPayload(
        val parsed: ParsedNemQr,
    ) : ParsedPcWalletPayload

    data class Invalid(val reason: String) : ParsedPcWalletPayload
}

/**
 * BETA importer for transferring NEM NIS1 wallets from PC (NanoWallet `.wlt` file,
 * Base64 wallet backup, QR Export JSON, or private key hex) to mobile Android Keystore.
 *
 * All parsing and decryption happen strictly offline on-device.
 * Sensitive key material buffers are zeroed immediately after use.
 */
object NanoWalletPcImporter {
    private const val MAX_WLT_CHARS = 512_000

    private val mapAdapter = Moshi.Builder().build().adapter<Map<String, Any?>>(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )

    fun parseInput(rawContent: String): ParsedPcWalletPayload {
        val cleaned = rawContent.trim().removePrefix("\uFEFF")
        if (cleaned.isEmpty()) {
            return ParsedPcWalletPayload.Invalid("Isi file atau teks wallet PC kosong.")
        }
        if (cleaned.length > MAX_WLT_CHARS) {
            return ParsedPcWalletPayload.Invalid("Ukuran file wallet PC terlalu besar (maks 500 KB).")
        }

        // 1) Plain JSON: either NanoWallet .wlt JSON ("accounts" object) or QR Export JSON
        if (cleaned.startsWith("{")) {
            val wlt = tryParseWltJson(cleaned)
            if (wlt != null) return wlt
            return ParsedPcWalletPayload.QrPayload(NemQrParser.parse(cleaned))
        }

        // 2) NanoWallet .wlt files are Base64-encoded JSON strings
        val compact = cleaned.replace("\\s+".toRegex(), "")
        val decodedJson = runCatching {
            val bytes = Base64.getDecoder().decode(compact)
            val text = String(bytes, Charsets.UTF_8).trim().removePrefix("\uFEFF")
            if (text.startsWith("{")) text else null
        }.getOrNull()
        if (decodedJson != null) {
            val wlt = tryParseWltJson(decodedJson)
            if (wlt != null) return wlt
            val qr = NemQrParser.parse(decodedJson)
            if (qr !is ParsedNemQr.Invalid) {
                return ParsedPcWalletPayload.QrPayload(qr)
            }
        }

        // 3) Check 66-char leading-00 NanoWallet private key hex or 64-char hex or NEM address
        val normalizedPriv = normalizeNanoWalletPrivateKey(cleaned)
        if (normalizedPriv != null && NemAddressValidator.isValidPrivateKeyHex(normalizedPriv)) {
            return ParsedPcWalletPayload.QrPayload(
                ParsedNemQr.PlainPrivateKey(
                    privateKeyHex = normalizedPriv,
                    label = "Wallet PC (BETA)",
                    network = NemNetwork.MAINNET,
                )
            )
        }

        val qrFallback = NemQrParser.parse(cleaned)
        return if (qrFallback !is ParsedNemQr.Invalid) {
            ParsedPcWalletPayload.QrPayload(qrFallback)
        } else {
            ParsedPcWalletPayload.Invalid(
                "Format file/teks wallet PC tidak dikenali. Gunakan file .wlt NanoWallet, Base64 backup, QR Export JSON, atau private key hex."
            )
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun tryParseWltJson(json: String): ParsedPcWalletPayload? {
        val root = runCatching { mapAdapter.fromJson(json) }.getOrNull() ?: return null
        val accountsRaw = root["accounts"] as? Map<String, Any?> ?: return null
        val walletName = ((root["name"] as? String) ?: "NanoWallet PC")
            .replace(Regex("[\\p{Cntrl}]"), "")
            .trim()
            .ifBlank { "NanoWallet PC" }
            .take(40)

        val entries = mutableListOf<PcWalletAccountEntry>()
        for ((idxKey, value) in accountsRaw) {
            val obj = value as? Map<String, Any?> ?: continue
            val rawAddr = (obj["address"] as? String)?.trim()
            val normAddr = rawAddr?.let { NemAddressValidator.normalizeAddress(it) }
                ?.takeIf { NemAddressValidator.isValidAddress(it) }
            val netId = (obj["network"] as? Number)?.toInt()
                ?: (obj["networkId"] as? Number)?.toInt()
                ?: 104
            val network = normAddr?.let { NemAddressValidator.detectNetwork(it) }
                ?: if (netId == -104 || netId == 152) NemNetwork.TESTNET else NemNetwork.MAINNET
            val label = ((obj["label"] as? String) ?: (obj["name"] as? String) ?: "$walletName #$idxKey")
                .replace(Regex("[\\p{Cntrl}]"), "")
                .trim()
                .ifBlank { "$walletName #$idxKey" }
                .take(40)
            val algo = ((obj["algo"] as? String) ?: "pass:enc").trim().lowercase()
            val encrypted = ((obj["encrypted"] as? String) ?: (obj["priv_key"] as? String)).orEmpty().trim()
            val iv = ((obj["iv"] as? String) ?: (obj["salt"] as? String)).orEmpty().trim()
            val isBrain = (obj["brain"] as? Boolean) ?: false

            entries.add(
                PcWalletAccountEntry(
                    indexKey = idxKey,
                    label = label,
                    address = normAddr,
                    network = network,
                    algo = algo,
                    encryptedHex = encrypted,
                    ivHex = iv,
                    isBrain = isBrain,
                    walletName = walletName,
                )
            )
        }

        if (entries.isEmpty()) {
            return ParsedPcWalletPayload.Invalid("File .wlt tidak berisi akun NEM yang valid.")
        }
        return ParsedPcWalletPayload.WltFile(
            walletName = walletName,
            accounts = entries.sortedBy { it.indexKey.toIntOrNull() ?: Int.MAX_VALUE },
        )
    }

    /**
     * Decrypts or derives a private key hex from a NanoWallet PC `.wlt` account entry
     * using the user's PC wallet password. Validates against `entry.address` when available.
     */
    fun unlockWltAccount(
        entry: PcWalletAccountEntry,
        password: String,
    ): Result<GeneratedNemWallet> = runCatching {
        require(!entry.isHardwareUnsupported) {
            "Akun hardware (${entry.algo.uppercase()}) tidak menyimpan private key di file .wlt dan tidak bisa dipindah ke HP."
        }
        require(password.isNotEmpty()) {
            "Password Wallet PC wajib diisi."
        }

        val passBytes = password.toByteArray(Charsets.UTF_8)
        try {
            // Standard NanoWallet `pass:6k` brainwallet (no encrypted payload)
            if (entry.algo == "pass:6k" && entry.encryptedHex.isBlank()) {
                val keyBytes = derivePassSha(passBytes, 6000)
                return@runCatching try {
                    val privHex = NemCryptoEngine.bytesToHex(keyBytes)
                    val derived = NemCryptoEngine.deriveFromPrivateKeyHex(privHex, entry.network).getOrThrow()
                    verifyAddressMatch(entry.address, derived)
                    derived
                } finally {
                    keyBytes.fill(0)
                }
            }

            // Encrypted private key payload (`pass:enc` or `pass:bip32`)
            if (entry.encryptedHex.isNotBlank()) {
                val ctBytes = decodeHexOrBase64(entry.encryptedHex)
                val ivBytes = if (entry.ivHex.isNotBlank()) decodeHexOrBase64(entry.ivHex) else ByteArray(0)
                require(ctBytes.isNotEmpty()) { "Data terenkripsi pada file .wlt kosong atau rusak." }

                val candidates = mutableListOf<Pair<ByteArray, ByteArray>>()
                if (ivBytes.size == 16 && ctBytes.size % 16 == 0) {
                    candidates.add(ivBytes to ctBytes)
                }
                if (ctBytes.size > 16 && (ctBytes.size - 16) % 16 == 0) {
                    candidates.add(ctBytes.copyOfRange(0, 16) to ctBytes.copyOfRange(16, ctBytes.size))
                }

                // Standard nem-sdk passToAesKey: Keccak-256 x 6000 (and 20-round fallback for legacy tools)
                val key6k = derivePassSha(passBytes, 6000)
                val key20 = derivePassSha(passBytes, 20)
                val aesKeys = listOf(key6k, key20)

                try {
                    for ((iv, cipherBytes) in candidates) {
                        for (aesKey in aesKeys) {
                            val decryptedPriv = runCatching {
                                val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
                                cipher.init(
                                    Cipher.DECRYPT_MODE,
                                    SecretKeySpec(aesKey, "AES"),
                                    IvParameterSpec(iv),
                                )
                                val plainBytes = cipher.doFinal(cipherBytes)
                                try {
                                    // NanoWallet stores either UTF-8 hex string (64/66 chars) or raw 32 bytes
                                    if (plainBytes.size == 32) {
                                        NemCryptoEngine.bytesToHex(plainBytes)
                                    } else {
                                        val asText = String(plainBytes, Charsets.UTF_8).trim()
                                        normalizeNanoWalletPrivateKey(asText)
                                    }
                                } finally {
                                    plainBytes.fill(0)
                                }
                            }.getOrNull()

                            if (decryptedPriv != null && NemAddressValidator.isValidPrivateKeyHex(decryptedPriv)) {
                                val derived = NemCryptoEngine.deriveFromPrivateKeyHex(decryptedPriv, entry.network)
                                    .getOrNull()
                                if (derived != null) {
                                    val expected = entry.address
                                    if (expected == null || derived.address.equals(expected, ignoreCase = true)) {
                                        return@runCatching derived
                                    }
                                }
                            }
                        }
                    }

                    // Fallback to NemQrParser multi-KDF decryptor (SHA3-256 / SHA-256 / PBKDF2)
                    val qrTry = NemQrParser.decryptNanoWalletQr(entry.encryptedHex, entry.ivHex, password)
                    if (qrTry.isSuccess) {
                        val privHex = normalizeNanoWalletPrivateKey(qrTry.getOrThrow())
                        if (privHex != null) {
                            val derived = NemCryptoEngine.deriveFromPrivateKeyHex(privHex, entry.network).getOrThrow()
                            verifyAddressMatch(entry.address, derived)
                            return@runCatching derived
                        }
                    }
                } finally {
                    key6k.fill(0)
                    key20.fill(0)
                    ivBytes.fill(0)
                }

                throw IllegalArgumentException(
                    "Password tidak cocok atau format enkripsi .wlt berbeda. Pastikan password sama dengan NanoWallet PC Anda."
                )
            }

            throw IllegalArgumentException("Akun ini tidak memiliki data kunci terenkripsi yang bisa diimpor.")
        } finally {
            passBytes.fill(0)
        }
    }

    private fun verifyAddressMatch(expectedAddress: String?, derived: GeneratedNemWallet) {
        if (!expectedAddress.isNullOrBlank() && !derived.address.equals(expectedAddress, ignoreCase = true)) {
            throw IllegalArgumentException(
                "Password salah atau kunci tidak cocok dengan alamat ${NemAddressValidator.shortenAddress(expectedAddress)}."
            )
        }
    }

    fun derivePassSha(passBytes: ByteArray, rounds: Int): ByteArray {
        var current = passBytes.copyOf()
        repeat(rounds) {
            val next = NemCryptoEngine.keccak256(current)
            current.fill(0)
            current = next
        }
        return current
    }

    fun normalizeNanoWalletPrivateKey(raw: String): String? {
        val clean = raw.trim().removePrefix("0x").removePrefix("0X")
        val normalized = if (clean.length == 66 && clean.startsWith("00")) {
            clean.substring(2)
        } else {
            clean
        }
        return normalized.takeIf { NemAddressValidator.isValidPrivateKeyHex(it) }
    }

    private fun decodeHexOrBase64(raw: String): ByteArray {
        val clean = raw.trim().replace("\\s+".toRegex(), "")
        if (clean.isEmpty()) return ByteArray(0)
        val noPrefix = clean.removePrefix("0x").removePrefix("0X")
        if (noPrefix.length % 2 == 0 && noPrefix.all { it.digitToIntOrNull(16) != null }) {
            return NemCryptoEngine.hexToBytes(noPrefix)
        }
        return Base64.getDecoder().decode(clean)
    }

    /**
     * Helper to encode a NanoWallet `.wlt` `pass:enc` payload (primarily used in tests).
     */
    fun buildTestWltBase64(
        walletName: String,
        label: String,
        privateKeyHex: String,
        password: String,
        network: NemNetwork = NemNetwork.MAINNET,
        algo: String = "pass:enc",
        ivBytes: ByteArray = ByteArray(16) { (it + 7).toByte() },
    ): String {
        val derived = NemCryptoEngine.deriveFromPrivateKeyHex(privateKeyHex, network).getOrThrow()
        val key = derivePassSha(password.toByteArray(Charsets.UTF_8), 6000)
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding").apply {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(ivBytes))
        }
        val encHex = NemCryptoEngine.bytesToHex(cipher.doFinal(privateKeyHex.toByteArray(Charsets.UTF_8)))
        val ivHex = NemCryptoEngine.bytesToHex(ivBytes)
        val json = """{"name":"$walletName","accounts":{"0":{"brain":true,"algo":"$algo","encrypted":"$encHex","iv":"$ivHex","address":"${derived.address}","label":"$label","network":${network.networkId}}}}"""
        return Base64.getEncoder().encodeToString(json.toByteArray(Charsets.UTF_8))
    }
}
