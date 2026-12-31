package com.example.core.security

import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import org.bouncycastle.crypto.digests.SHA3Digest
import java.security.MessageDigest
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

sealed interface ParsedNemQr {
    data class AddressOnly(
        val address: String,
        val label: String?,
        val network: NemNetwork,
        val amountMicro: Long = 0L,
        val message: String = "",
    ) : ParsedNemQr

    data class PlainPrivateKey(
        val privateKeyHex: String,
        val label: String?,
        val network: NemNetwork = NemNetwork.MAINNET,
    ) : ParsedNemQr

    data class EncryptedPcWallet(
        val walletName: String,
        val encryptedPrivKeyHex: String,
        val saltHex: String,
        val suggestedNetwork: NemNetwork = NemNetwork.MAINNET,
        val expectedAddress: String? = null,
    ) : ParsedNemQr

    data class Invalid(val reason: String) : ParsedNemQr
}

/**
 * Enhanced parser & decryptor for NEM PC NanoWallet QR exports:
 * - Type 1 / Type 2 JSON: {"v":2,"type":2,"data":{"addr":"N...","name":"...","amount":0,"msg":""}}
 * - Type 3 JSON: {"v":2,"type":3,"data":{"name":"...","priv_key":"...","salt":"..."}}
 *   (also tolerates alternate field names like address, privateKey, encPrivKey, networkId)
 * - Raw 40-char NEM address (with or without hyphens/spaces, N... / T...)
 * - Raw 64-char hex private key
 */
object NemQrParser {
    private val mapAdapter = Moshi.Builder().build().adapter<Map<String, Any?>>(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )

    fun parse(rawContent: String): ParsedNemQr {
        val trimmed = rawContent.trim().removePrefix("\uFEFF")
        if (trimmed.isEmpty()) return ParsedNemQr.Invalid("Kode QR kosong.")

        // JSON format from NEM PC NanoWallet (v1 / v2 / Symbol-safe detection)
        if (trimmed.startsWith("{")) {
            return runCatching {
                val root = mapAdapter.fromJson(trimmed)
                    ?: return@runCatching ParsedNemQr.Invalid("Format JSON QR tidak dapat dibaca.")
                val type = (root["type"] as? Number)?.toInt()
                    ?: (root["type"] as? String)?.toIntOrNull()
                    ?: -1
                @Suppress("UNCHECKED_CAST")
                val data = (root["data"] as? Map<String, Any?>) ?: root

                val networkFromId = when ((root["network_id"] as? Number)?.toInt()
                    ?: (data["network_id"] as? Number)?.toInt()
                    ?: (data["networkId"] as? Number)?.toInt()) {
                    -104, 152 -> NemNetwork.TESTNET
                    104 -> NemNetwork.MAINNET
                    else -> null
                }

                when {
                    // Address / Invoice QR (NanoWallet type 1 or 2, or JSON containing addr/address without priv_key)
                    type == 1 || type == 2 || (type == -1 && (data.containsKey("addr") || data.containsKey("address")) && !data.containsKey("priv_key")) -> {
                        val rawAddr = (data["addr"] as? String) ?: (data["address"] as? String) ?: ""
                        val addr = NemAddressValidator.normalizeAddress(rawAddr)
                        val name = ((data["name"] as? String) ?: (data["label"] as? String))
                            ?.replace(Regex("[\\p{Cntrl}]"), "")
                            ?.trim()
                            ?.takeIf { it.isNotBlank() }
                            ?.take(64)
                        val net = NemAddressValidator.detectNetwork(addr)
                            ?: return@runCatching ParsedNemQr.Invalid("Alamat NEM di dalam QR tidak valid.")
                        val amountMicro = when (val rawAmt = data["amount"]) {
                            is Number -> rawAmt.toLong().takeIf { it in 1L..9_000_000_000_000_000L } ?: 0L
                            is String -> rawAmt.trim().toLongOrNull()?.takeIf { it in 1L..9_000_000_000_000_000L } ?: 0L
                            else -> 0L
                        }
                        val msg = ((data["msg"] as? String) ?: (data["message"] as? String))
                            ?.replace(Regex("[\\p{Cntrl}]"), "")
                            ?.trim()
                            ?.take(256)
                            .orEmpty()
                        ParsedNemQr.AddressOnly(addr, name, net, amountMicro = amountMicro, message = msg)
                    }
                    // Encrypted Private Key export from NanoWallet PC (type 3)
                    type == 3 || (data.containsKey("priv_key") || data.containsKey("enc_priv") || data.containsKey("encryptedPrivateKey")) -> {
                        val name = ((data["name"] as? String) ?: (data["label"] as? String))
                            ?.takeIf { it.isNotBlank() } ?: "Wallet XEM PC"
                        val privKey = ((data["priv_key"] as? String)
                            ?: (data["enc_priv"] as? String)
                            ?: (data["encryptedPrivateKey"] as? String))
                            ?.trim().orEmpty()
                        val salt = ((data["salt"] as? String) ?: (data["iv"] as? String))?.trim().orEmpty()
                        val expectedAddr = ((data["addr"] as? String) ?: (data["address"] as? String))
                            ?.let { NemAddressValidator.normalizeAddress(it) }
                            ?.takeIf { NemAddressValidator.isValidAddress(it) }
                        val suggestedNet = expectedAddr?.let { NemAddressValidator.detectNetwork(it) }
                            ?: networkFromId
                            ?: NemNetwork.MAINNET

                        if (privKey.isEmpty()) {
                            return@runCatching ParsedNemQr.Invalid("Data priv_key pada QR Wallet PC tidak ditemukan.")
                        }
                        // If NanoWallet exported an unencrypted 64-char hex private key directly (no salt)
                        if (salt.isEmpty() && NemAddressValidator.isValidPrivateKeyHex(privKey)) {
                            ParsedNemQr.PlainPrivateKey(
                                privateKeyHex = privKey.removePrefix("0x").removePrefix("0X"),
                                label = name,
                                network = suggestedNet,
                            )
                        } else {
                            ParsedNemQr.EncryptedPcWallet(
                                walletName = name,
                                encryptedPrivKeyHex = privKey,
                                saltHex = salt,
                                suggestedNetwork = suggestedNet,
                                expectedAddress = expectedAddr,
                            )
                        }
                    }
                    else -> ParsedNemQr.Invalid(
                        "Tipe QR NEM ($type) tidak didukung. Gunakan QR Export Wallet PC (type 3), QR Alamat (type 2), atau alamat N…/T…."
                    )
                }
            }.getOrElse {
                ParsedNemQr.Invalid("Format JSON QR tidak dapat dibaca.")
            }
        }

        // Plain NEM address (supports hyphenated NanoWallet format)
        val normAddr = NemAddressValidator.normalizeAddress(trimmed)
        val detectedNet = NemAddressValidator.detectNetwork(normAddr)
        if (detectedNet != null) {
            return ParsedNemQr.AddressOnly(normAddr, null, detectedNet)
        }

        // Plain 64-char hex private key
        if (NemAddressValidator.isValidPrivateKeyHex(trimmed)) {
            return ParsedNemQr.PlainPrivateKey(
                privateKeyHex = trimmed.removePrefix("0x").removePrefix("0X"),
                label = null,
            )
        }

        return ParsedNemQr.Invalid("Kode QR bukan format Wallet NEM / XEM PC yang dikenal.")
    }

    /**
     * Decrypts a NEM NanoWallet PC type-3 QR export using password + salt.
     * Supports hex & Base64 ciphertext payloads and multiple NanoWallet KDF variants:
     * - Keccak-256 x 20 (standard nem-sdk derivePassSha)
     * - SHA3-256 x 20 (FIPS 202 variant)
     * - SHA-256 x 20 (legacy NEM wallet)
     * - Salted Keccak-256 x 20 / single Keccak-256
     * - PBKDF2-HMAC-SHA256 (1000 & 2048 rounds)
     */
    fun decryptNanoWalletQr(
        encryptedPrivKeyRaw: String,
        saltHex: String,
        password: String,
    ): Result<String> = runCatching {
        require(password.isNotEmpty()) { "Password Wallet PC wajib diisi." }
        val combined = decodePayloadBytes(encryptedPrivKeyRaw)
        require(combined.size > 16) { "Data terenkripsi terlalu pendek atau tidak valid." }

        val saltBytes = runCatching { decodePayloadBytes(saltHex) }.getOrDefault(ByteArray(0))
        val passBytes = password.toByteArray(Charsets.UTF_8)
        try {
            // Handle both standard [16-byte IV || ciphertext] and separate saltHex-as-IV exports
            val ivCandidates = buildList<Pair<ByteArray, ByteArray>> {
                add(combined.copyOfRange(0, 16) to combined.copyOfRange(16, combined.size))
                if (saltBytes.size == 16 && combined.size >= 32) {
                    add(saltBytes to combined)
                }
            }

            val candidateKeys = buildList<ByteArray> {
                // 1. Standard nem-sdk derivePassSha: Keccak-256 iterated 20 times
                var k = passBytes.copyOf()
                repeat(20) {
                    val next = NemCryptoEngine.keccak256(k)
                    k.fill(0)
                    k = next
                }
                add(k)

                // 2. Keccak-256(pass || salt) iterated 20 times
                if (saltBytes.isNotEmpty()) {
                    var ks = passBytes + saltBytes
                    repeat(20) {
                        val next = NemCryptoEngine.keccak256(ks)
                        ks.fill(0)
                        ks = next
                    }
                    add(ks)
                }

                // 3. NIST SHA3-256 iterated 20 times
                var s3 = passBytes.copyOf()
                repeat(20) {
                    val next = sha3_256(s3)
                    s3.fill(0)
                    s3 = next
                }
                add(s3)

                // 4. SHA-256 iterated 20 times (older wallet tools)
                var s2 = passBytes.copyOf()
                val sha256 = MessageDigest.getInstance("SHA-256")
                repeat(20) {
                    val next = sha256.digest(s2)
                    s2.fill(0)
                    s2 = next
                }
                add(s2)

                // 5. Single Keccak-256(password)
                add(NemCryptoEngine.keccak256(passBytes))

                // 6. PBKDF2-HMAC-SHA256 fallback (if salt present)
                if (saltBytes.isNotEmpty()) {
                    add(pbkdf2Key(password, saltBytes, 1000))
                    add(pbkdf2Key(password, saltBytes, 2048))
                }
            }

            try {
                for ((iv, cipherBytes) in ivCandidates) {
                    if (cipherBytes.isEmpty() || cipherBytes.size % 16 != 0) continue
                    for (keyBytes in candidateKeys) {
                        val attempt = runCatching {
                            val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
                            cipher.init(
                                Cipher.DECRYPT_MODE,
                                SecretKeySpec(keyBytes, "AES"),
                                IvParameterSpec(iv),
                            )
                            val plainBytes = cipher.doFinal(cipherBytes)
                            try {
                                val text = String(plainBytes, Charsets.UTF_8).trim().removePrefix("0x").removePrefix("0X")
                                if (NemAddressValidator.isValidPrivateKeyHex(text)) text else null
                            } finally {
                                plainBytes.fill(0)
                            }
                        }.getOrNull()
                        if (attempt != null) {
                            return@runCatching attempt
                        }
                    }
                }
            } finally {
                candidateKeys.forEach { it.fill(0) }
            }

            throw IllegalArgumentException(
                "Password tidak cocok atau format enkripsi QR PC berbeda. Pastikan password sama dengan Wallet XEM (NanoWallet) PC Anda."
            )
        } finally {
            passBytes.fill(0)
            saltBytes.fill(0)
        }
    }

    private fun decodePayloadBytes(raw: String): ByteArray {
        val clean = raw.trim().replace(" ", "").replace("\n", "").replace("\r", "")
        if (clean.isEmpty()) return ByteArray(0)
        val noPrefix = clean.removePrefix("0x").removePrefix("0X")
        if (noPrefix.length % 2 == 0 && noPrefix.all { it.digitToIntOrNull(16) != null }) {
            return NemCryptoEngine.hexToBytes(noPrefix)
        }
        return Base64.getDecoder().decode(clean)
    }

    private fun sha3_256(input: ByteArray): ByteArray {
        val d = SHA3Digest(256)
        val out = ByteArray(32)
        d.update(input, 0, input.size)
        d.doFinal(out, 0)
        return out
    }

    private fun pbkdf2Key(password: String, salt: ByteArray, rounds: Int): ByteArray {
        val chars = password.toCharArray()
        val spec = PBEKeySpec(chars, salt, rounds, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            chars.fill('\u0000')
            spec.clearPassword()
        }
    }
}
