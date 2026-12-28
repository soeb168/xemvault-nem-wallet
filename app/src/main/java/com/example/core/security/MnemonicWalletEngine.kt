package com.example.core.security

import cash.z.ecc.android.bip39.Mnemonics
import java.nio.ByteBuffer
import java.security.SecureRandom
import java.text.Normalizer
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class MnemonicWalletResult(
    val words: List<String>,
    val phrase: String,
    val wallet: GeneratedNemWallet,
    val derivationIndex: Int,
    val pqFingerprintHex: String,
    val hasPassphrase: Boolean,
)

/**
 * Generates and recovers quantum-hardened NEM NIS1 wallets using official
 * BIP-39 12-word (128-bit) or 24-word (256-bit) English seed phrases with
 * optional passphrase ("kata ke-25") and SHA3-512 domain-separated derivation.
 */
object MnemonicWalletEngine {
    private const val DOMAIN_PREFIX = "XEMVAULT-PQ-NIS1-v1|"
    private val secureRandom = SecureRandom()

    fun generateMnemonicWords(use24Words: Boolean = true): List<String> {
        val entropyBytes = ByteArray(if (use24Words) 32 else 16)
        secureRandom.nextBytes(entropyBytes)
        return try {
            val code = Mnemonics.MnemonicCode(entropyBytes)
            code.words.map { String(it) }
        } finally {
            entropyBytes.fill(0)
        }
    }

    fun validateMnemonic(rawPhrase: String): Result<List<String>> = runCatching {
        val cleaned = rawPhrase
            .trim()
            .lowercase()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
        require(cleaned.size == 12 || cleaned.size == 24 || cleaned.size == 15 || cleaned.size == 18 || cleaned.size == 21) {
            "Frasa kata harus terdiri dari 12 atau 24 kata BIP-39 (saat ini: ${cleaned.size} kata)."
        }
        val code = Mnemonics.MnemonicCode(cleaned.joinToString(" "))
        code.validate()
        cleaned
    }

    fun deriveWalletFromMnemonic(
        rawPhrase: String,
        passphrase: String = "",
        network: NemNetwork = NemNetwork.MAINNET,
        derivationIndex: Int = 0,
    ): Result<MnemonicWalletResult> = runCatching {
        require(derivationIndex >= 0) { "Indeks derivasi tidak boleh negatif" }
        val words = validateMnemonic(rawPhrase).getOrThrow()
        val normalizedPhrase = Normalizer.normalize(words.joinToString(" "), Normalizer.Form.NFKD)
        val normalizedPass = Normalizer.normalize(passphrase, Normalizer.Form.NFKD)

        // Official BIP-39 standard: PBKDF2-HMAC-SHA512 (2048 rounds, salt = "mnemonic" + passphrase) -> 64-byte seed
        val saltBytes = "mnemonic$normalizedPass".toByteArray(Charsets.UTF_8)
        val spec = PBEKeySpec(normalizedPhrase.toCharArray(), saltBytes, 2048, 512)
        val bip39Seed = try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA512").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            saltBytes.fill(0)
        }
        val indexBytes = ByteBuffer.allocate(4).putInt(derivationIndex).array()
        val domainBytes = DOMAIN_PREFIX.toByteArray(Charsets.UTF_8)
        val networkBytes = byteArrayOf(network.networkId.toByte())

        // Quantum-resistant 512-bit SHA3 derivation -> first 32 bytes as NEM NIS1 private key
        val derived512 = QuantumVaultEngine.sha3_512(domainBytes, bip39Seed, networkBytes, indexBytes)
        val privKeyBytes = derived512.copyOfRange(0, 32)
        val pqFingerprint = NemCryptoEngine.bytesToHex(
            QuantumVaultEngine.sha3_256(derived512.copyOfRange(32, 64))
        ).take(16).uppercase()

        val privHex = NemCryptoEngine.bytesToHex(privKeyBytes)
        try {
            val wallet = NemCryptoEngine.deriveFromPrivateKeyHex(privHex, network).getOrThrow()
            MnemonicWalletResult(
                words = words,
                phrase = normalizedPhrase,
                wallet = wallet,
                derivationIndex = derivationIndex,
                pqFingerprintHex = pqFingerprint,
                hasPassphrase = passphrase.isNotEmpty(),
            )
        } finally {
            bip39Seed.fill(0)
            derived512.fill(0)
            privKeyBytes.fill(0)
        }
    }

    /**
     * Picks 3 unique random 1-based word positions for backup verification quiz.
     */
    fun pickQuizPositions(wordCount: Int, count: Int = 3): List<Int> {
        val safeCount = count.coerceAtMost(wordCount)
        return (1..wordCount).shuffled(secureRandom).take(safeCount).sorted()
    }
}
