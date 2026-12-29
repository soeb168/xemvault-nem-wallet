package com.example.core.security

import org.bouncycastle.crypto.digests.SHA3Digest
import org.bouncycastle.pqc.crypto.mldsa.MLDSAKeyGenerationParameters
import org.bouncycastle.pqc.crypto.mldsa.MLDSAKeyPairGenerator
import org.bouncycastle.pqc.crypto.mldsa.MLDSAParameters
import org.bouncycastle.pqc.crypto.mldsa.MLDSAPrivateKeyParameters
import org.bouncycastle.pqc.crypto.mldsa.MLDSAPublicKeyParameters
import org.bouncycastle.pqc.crypto.mldsa.MLDSASigner
import org.bouncycastle.pqc.crypto.mlkem.MLKEMExtractor
import org.bouncycastle.pqc.crypto.mlkem.MLKEMGenerator
import org.bouncycastle.pqc.crypto.mlkem.MLKEMKeyGenerationParameters
import org.bouncycastle.pqc.crypto.mlkem.MLKEMKeyPairGenerator
import org.bouncycastle.pqc.crypto.mlkem.MLKEMParameters
import org.bouncycastle.pqc.crypto.mlkem.MLKEMPrivateKeyParameters
import org.bouncycastle.pqc.crypto.mlkem.MLKEMPublicKeyParameters
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class HybridPqKeyBundle(
    val mlKemPublicKeyB64: String,
    val mlKemPrivateKeyB64: String,
    val mlDsaPublicKeyB64: String,
    val mlDsaPrivateKeyB64: String,
    val fingerprintHex: String,
)

data class PqEnvelope(
    val algorithm: String,
    val encapsulationB64: String,
    val ivB64: String,
    val ciphertextB64: String,
    val sealB64: String,
) {
    fun serialize(): String =
        listOf(algorithm, encapsulationB64, ivB64, ciphertextB64, sealB64).joinToString("|")

    companion object {
        fun parse(serialized: String): PqEnvelope? {
            val parts = serialized.split("|")
            if (parts.size != 5) return null
            return PqEnvelope(
                algorithm = parts[0],
                encapsulationB64 = parts[1],
                ivB64 = parts[2],
                ciphertextB64 = parts[3],
                sealB64 = parts[4],
            )
        }
    }
}

data class QuantumSelfTestResult(
    val kyberRoundTripPassed: Boolean,
    val kyberTamperRejected: Boolean,
    val dilithiumSignVerifyPassed: Boolean,
    val dilithiumForgeryRejected: Boolean,
    val detail: String,
) {
    val allPassed: Boolean
        get() = kyberRoundTripPassed && kyberTamperRejected && dilithiumSignVerifyPassed && dilithiumForgeryRejected
}

/**
 * Real NIST Post-Quantum Cryptography (PQC) vault layer powered by BouncyCastle 1.81:
 * - FIPS 203 ML-KEM-1024 (Kyber-1024, NIST Level 5 KEM) for quantum-resistant key encapsulation
 * - FIPS 204 ML-DSA-65 (Dilithium-3, NIST Level 3 signature) for vault integrity sealing
 * - SHA3-512 / SHA3-256 (quantum-safe against Grover's algorithm)
 * - AES-256-GCM authenticated encryption
 *
 * Security Note:
 * At-rest wallet backups and local private keys are fully hardened against future
 * quantum computers. On-chain NEM NIS1 consensus currently uses Ed25519-Keccak;
 * NEM addresses protect the public key behind RIPEMD160(Keccak256(pubKey)) until
 * an outgoing transaction is first broadcast.
 */
object QuantumVaultEngine {
    const val ALGO_TAG = "MLKEM1024+MLDSA65+AES256GCM+SHA3"
    private const val GCM_TAG_BITS = 128
    private const val IV_LEN = 12
    private val secureRandom = SecureRandom()

    fun sha3_256(vararg inputs: ByteArray): ByteArray {
        val digest = SHA3Digest(256)
        inputs.forEach { digest.update(it, 0, it.size) }
        val out = ByteArray(32)
        digest.doFinal(out, 0)
        return out
    }

    fun sha3_512(vararg inputs: ByteArray): ByteArray {
        val digest = SHA3Digest(512)
        inputs.forEach { digest.update(it, 0, it.size) }
        val out = ByteArray(64)
        digest.doFinal(out, 0)
        return out
    }

    fun generateKyberKeyPair(): Pair<MLKEMPublicKeyParameters, MLKEMPrivateKeyParameters> {
        val kpg = MLKEMKeyPairGenerator()
        kpg.init(MLKEMKeyGenerationParameters(secureRandom, MLKEMParameters.ml_kem_1024))
        val pair = kpg.generateKeyPair()
        return (pair.public as MLKEMPublicKeyParameters) to (pair.private as MLKEMPrivateKeyParameters)
    }

    fun generateDilithiumKeyPair(): Pair<MLDSAPublicKeyParameters, MLDSAPrivateKeyParameters> {
        val kpg = MLDSAKeyPairGenerator()
        kpg.init(MLDSAKeyGenerationParameters(secureRandom, MLDSAParameters.ml_dsa_65))
        val pair = kpg.generateKeyPair()
        return (pair.public as MLDSAPublicKeyParameters) to (pair.private as MLDSAPrivateKeyParameters)
    }

    fun generateHybridKeyBundle(): HybridPqKeyBundle {
        val (kybPub, kybPriv) = generateKyberKeyPair()
        val (dilPub, dilPriv) = generateDilithiumKeyPair()
        val fp = sha3_256(kybPub.encoded, dilPub.encoded)
        return HybridPqKeyBundle(
            mlKemPublicKeyB64 = b64Encode(kybPub.encoded),
            mlKemPrivateKeyB64 = b64Encode(kybPriv.encoded),
            mlDsaPublicKeyB64 = b64Encode(dilPub.encoded),
            mlDsaPrivateKeyB64 = b64Encode(dilPriv.encoded),
            fingerprintHex = NemCryptoEngine.bytesToHex(fp).take(16).uppercase(),
        )
    }

    fun sealWithFreshHybridBundle(plaintext: String): Pair<String, PqEnvelope> {
        val (kybPub, _) = generateKyberKeyPair()
        val (dilPub, dilPriv) = generateDilithiumKeyPair()
        val fp = sha3_256(kybPub.encoded, dilPub.encoded)
        val fingerprintHex = NemCryptoEngine.bytesToHex(fp).take(16).uppercase()
        val envelope = sealHybrid(plaintext, kybPub, dilPriv)
        return fingerprintHex to envelope
    }

    fun sealHybrid(
        plaintext: String,
        mlKemPublicKey: MLKEMPublicKeyParameters,
        mlDsaPrivateKey: MLDSAPrivateKeyParameters,
    ): PqEnvelope {
        val plainBytes = plaintext.toByteArray(Charsets.UTF_8)
        val kemGen = MLKEMGenerator(secureRandom)
        val secretWithEnc = kemGen.generateEncapsulated(mlKemPublicKey)
        val sharedSecret = secretWithEnc.secret
        val encapsulation = secretWithEnc.encapsulation
        val aesKey = sha3_256(ALGO_TAG.toByteArray(Charsets.UTF_8), sharedSecret)
        val iv = ByteArray(IV_LEN).also { secureRandom.nextBytes(it) }
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(aesKey, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(ALGO_TAG.toByteArray(Charsets.UTF_8))
            val ciphertext = cipher.doFinal(plainBytes)

            val signedPayload = sha3_512(encapsulation, iv, ciphertext)
            val signer = MLDSASigner()
            signer.init(true, mlDsaPrivateKey)
            signer.update(signedPayload, 0, signedPayload.size)
            val signature = signer.generateSignature()

            PqEnvelope(
                algorithm = ALGO_TAG,
                encapsulationB64 = b64Encode(encapsulation),
                ivB64 = b64Encode(iv),
                ciphertextB64 = b64Encode(ciphertext),
                sealB64 = b64Encode(signature),
            )
        } finally {
            plainBytes.fill(0)
            sharedSecret.fill(0)
            aesKey.fill(0)
        }
    }

    fun openHybrid(
        envelope: PqEnvelope,
        mlKemPrivateKey: MLKEMPrivateKeyParameters,
        mlDsaPublicKey: MLDSAPublicKeyParameters,
    ): Result<String> = runCatching {
        require(envelope.algorithm == ALGO_TAG) { "Algoritma envelope PQ tidak dikenali" }
        val encapsulation = b64Decode(envelope.encapsulationB64)
        val iv = b64Decode(envelope.ivB64)
        val ciphertext = b64Decode(envelope.ciphertextB64)
        val seal = b64Decode(envelope.sealB64)

        val signedPayload = sha3_512(encapsulation, iv, ciphertext)
        val verifier = MLDSASigner()
        verifier.init(false, mlDsaPublicKey)
        verifier.update(signedPayload, 0, signedPayload.size)
        require(verifier.verifySignature(seal)) {
            "Verifikasi tanda tangan pasca-kuantum ML-DSA-65 gagal — data mungkin dimodifikasi!"
        }

        val extractor = MLKEMExtractor(mlKemPrivateKey)
        val sharedSecret = extractor.extractSecret(encapsulation)
        val aesKey = sha3_256(ALGO_TAG.toByteArray(Charsets.UTF_8), sharedSecret)
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(aesKey, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(ALGO_TAG.toByteArray(Charsets.UTF_8))
            val plainBytes = cipher.doFinal(ciphertext)
            try {
                String(plainBytes, Charsets.UTF_8)
            } finally {
                plainBytes.fill(0)
            }
        } finally {
            sharedSecret.fill(0)
            aesKey.fill(0)
        }
    }

    fun runSelfTest(): QuantumSelfTestResult = runCatching {
        val (kybPub, kybPriv) = generateKyberKeyPair()
        val (dilPub, dilPriv) = generateDilithiumKeyPair()
        val sample = "xemvault-pq-selftest-${secureRandom.nextLong()}"
        val env = sealHybrid(sample, kybPub, dilPriv)

        val recovered = openHybrid(env, kybPriv, dilPub).getOrNull()
        val roundTripOk = recovered == sample

        // Tamper ciphertext byte and confirm GCM + ML-DSA-65 rejects it
        val ctBytes = b64Decode(env.ciphertextB64)
        ctBytes[0] = (ctBytes[0].toInt() xor 0xFF).toByte()
        val tamperedEnv = env.copy(ciphertextB64 = b64Encode(ctBytes))
        val tamperRejected = openHybrid(tamperedEnv, kybPriv, dilPub).isFailure

        // Sign & verify direct ML-DSA-65 check
        val msg = sha3_512(sample.toByteArray(Charsets.UTF_8))
        val signer = MLDSASigner().apply {
            init(true, dilPriv)
            update(msg, 0, msg.size)
        }
        val sig = signer.generateSignature()
        val verifier = MLDSASigner().apply {
            init(false, dilPub)
            update(msg, 0, msg.size)
        }
        val sigOk = verifier.verifySignature(sig)

        // Forge 1 bit in message and verify ML-DSA-65 rejects
        val alteredMsg = msg.copyOf().also { it[0] = (it[0].toInt() xor 0x01).toByte() }
        val forgeryVerifier = MLDSASigner().apply {
            init(false, dilPub)
            update(alteredMsg, 0, alteredMsg.size)
        }
        val forgeryRejected = !forgeryVerifier.verifySignature(sig)

        QuantumSelfTestResult(
            kyberRoundTripPassed = roundTripOk,
            kyberTamperRejected = tamperRejected,
            dilithiumSignVerifyPassed = sigOk,
            dilithiumForgeryRejected = forgeryRejected,
            detail = "FIPS 203 ML-KEM-1024 + FIPS 204 ML-DSA-65 + AES-256-GCM + SHA3-512 terverifikasi",
        )
    }.getOrElse { err ->
        QuantumSelfTestResult(
            kyberRoundTripPassed = false,
            kyberTamperRejected = false,
            dilithiumSignVerifyPassed = false,
            dilithiumForgeryRejected = false,
            detail = err.message ?: "Gagal menjalankan uji pasca-kuantum",
        )
    }

    private fun b64Encode(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)
    private fun b64Decode(value: String): ByteArray = Base64.getDecoder().decode(value)
}
