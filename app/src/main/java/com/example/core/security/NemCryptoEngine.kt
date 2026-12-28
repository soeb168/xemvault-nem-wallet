package com.example.core.security

import org.bouncycastle.crypto.digests.KeccakDigest
import org.bouncycastle.crypto.digests.RIPEMD160Digest
import java.math.BigInteger
import java.security.SecureRandom
import java.util.Locale

data class GeneratedNemWallet(
    val network: NemNetwork,
    val privateKeyHex: String,
    val publicKeyHex: String,
    val address: String,
)

/**
 * Cryptographic NEM NIS1 keypair & address derivation engine backed by BouncyCastle
 * (Keccak-256/512, RIPEMD-160) and pure RFC 8032 Ed25519 scalar multiplication.
 * Uses NEM NIS1 exact parameters:
 * - Ed25519 with Keccak-512 on reversed 32-byte private key (clamped scalar)
 * - Address: Base32(versionByte || RIPEMD160(Keccak256(pubKey)) || Keccak256(...)[0..3])
 */
object NemCryptoEngine {
    private const val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
    private const val MAINNET_VERSION: Byte = 0x68
    private const val TESTNET_VERSION: Byte = 0x98.toByte()

    // RFC 8032 Ed25519 field & curve constants
    private val P = BigInteger.ONE.shiftLeft(255).subtract(BigInteger.valueOf(19))
    private val D = BigInteger("-121665")
        .multiply(BigInteger("121666").modInverse(P))
        .mod(P)
    private val BY = BigInteger.valueOf(4).multiply(BigInteger.valueOf(5).modInverse(P)).mod(P)
    private val BX = BigInteger("15112221349535400772501151409588531511454012693041857206046113283949847762202")
    private val TWO = BigInteger.valueOf(2)

    private val secureRandom = SecureRandom()

    fun generateNewWallet(network: NemNetwork): GeneratedNemWallet {
        val privBytes = ByteArray(32)
        secureRandom.nextBytes(privBytes)
        return try {
            deriveFromPrivateKeyBytes(privBytes, network)
        } finally {
            privBytes.fill(0)
        }
    }

    fun deriveFromPrivateKeyHex(rawHex: String, network: NemNetwork): Result<GeneratedNemWallet> =
        runCatching {
            val clean = rawHex.trim().removePrefix("0x").removePrefix("0X")
            require(clean.length == 64 && clean.all { it.digitToIntOrNull(16) != null }) {
                "Private key hex harus tepat 64 karakter heksadesimal"
            }
            val privBytes = hexToBytes(clean)
            try {
                deriveFromPrivateKeyBytes(privBytes, network)
            } finally {
                privBytes.fill(0)
            }
        }

    fun deriveAddressFromPublicKeyHex(pubKeyHex: String, network: NemNetwork): Result<String> =
        runCatching {
            val pubBytes = hexToBytes(pubKeyHex.trim())
            require(pubBytes.size == 32) { "Public key harus 32 byte" }
            publicKeyToAddress(pubBytes, network)
        }

    private fun deriveFromPrivateKeyBytes(privBytes: ByteArray, network: NemNetwork): GeneratedNemWallet {
        require(privBytes.size == 32) { "Private key harus 32 byte" }
        // NEM NIS1 reverses the 32-byte private key before hashing with Keccak-512
        val reversed = privBytes.reversedArray()
        val digest = KeccakDigest(512)
        val hash512 = ByteArray(64)
        digest.update(reversed, 0, reversed.size)
        digest.doFinal(hash512, 0)

        // Clamp lower 32 bytes into an Ed25519 scalar
        val scalarBytes = hash512.copyOfRange(0, 32)
        scalarBytes[0] = (scalarBytes[0].toInt() and 0xF8).toByte()
        scalarBytes[31] = ((scalarBytes[31].toInt() and 0x3F) or 0x40).toByte()

        val scalar = BigInteger(1, scalarBytes.reversedArray()) // little-endian to BigInteger
        val pubKey = ed25519EncodePublicKey(ed25519ScalarMultBase(scalar))

        val address = publicKeyToAddress(pubKey, network)
        val result = GeneratedNemWallet(
            network = network,
            privateKeyHex = bytesToHex(privBytes),
            publicKeyHex = bytesToHex(pubKey),
            address = address,
        )

        reversed.fill(0)
        hash512.fill(0)
        scalarBytes.fill(0)
        return result
    }

    // Extended twisted Edwards coordinates: (X, Y, Z, T) where x = X/Z, y = Y/Z, xy = T/Z
    private class ExtPoint(val x: BigInteger, val y: BigInteger, val z: BigInteger, val t: BigInteger)

    private fun pointAdd(p1: ExtPoint, p2: ExtPoint): ExtPoint {
        val a = p1.y.subtract(p1.x).multiply(p2.y.subtract(p2.x)).mod(P)
        val b = p1.y.add(p1.x).multiply(p2.y.add(p2.x)).mod(P)
        val c = TWO.multiply(p1.t).multiply(p2.t).multiply(D).mod(P)
        val d = TWO.multiply(p1.z).multiply(p2.z).mod(P)
        val e = b.subtract(a).mod(P)
        val f = d.subtract(c).mod(P)
        val g = d.add(c).mod(P)
        val h = b.add(a).mod(P)
        return ExtPoint(
            x = e.multiply(f).mod(P),
            y = g.multiply(h).mod(P),
            z = f.multiply(g).mod(P),
            t = e.multiply(h).mod(P),
        )
    }

    private fun ed25519ScalarMultBase(scalar: BigInteger): ExtPoint {
        var result = ExtPoint(BigInteger.ZERO, BigInteger.ONE, BigInteger.ONE, BigInteger.ZERO)
        var addend = ExtPoint(BX, BY, BigInteger.ONE, BX.multiply(BY).mod(P))
        var k = scalar
        while (k.signum() > 0) {
            if (k.testBit(0)) {
                result = pointAdd(result, addend)
            }
            addend = pointAdd(addend, addend)
            k = k.shiftRight(1)
        }
        return result
    }

    private fun ed25519EncodePublicKey(point: ExtPoint): ByteArray {
        val zInv = point.z.modInverse(P)
        val x = point.x.multiply(zInv).mod(P)
        val y = point.y.multiply(zInv).mod(P)
        val out = ByteArray(32)
        val yBytes = y.toByteArray() // big-endian signed
        for (i in 0 until 32) {
            val srcIdx = yBytes.size - 1 - i
            out[i] = if (srcIdx >= 0) yBytes[srcIdx] else 0
        }
        if (x.testBit(0)) {
            out[31] = (out[31].toInt() or 0x80).toByte()
        }
        return out
    }

    private fun publicKeyToAddress(pubKey: ByteArray, network: NemNetwork): String {
        val pubHash = keccak256(pubKey)
        val ripemd = RIPEMD160Digest()
        val ripemdOut = ByteArray(20)
        ripemd.update(pubHash, 0, pubHash.size)
        ripemd.doFinal(ripemdOut, 0)

        val versionByte = if (network == NemNetwork.MAINNET) MAINNET_VERSION else TESTNET_VERSION
        val versioned = ByteArray(21)
        versioned[0] = versionByte
        System.arraycopy(ripemdOut, 0, versioned, 1, 20)

        val checksum = keccak256(versioned).copyOfRange(0, 4)
        val rawAddress = ByteArray(25)
        System.arraycopy(versioned, 0, rawAddress, 0, 21)
        System.arraycopy(checksum, 0, rawAddress, 21, 4)

        return encodeBase32(rawAddress)
    }

    fun keccak256(input: ByteArray): ByteArray {
        val digest = KeccakDigest(256)
        val out = ByteArray(32)
        digest.update(input, 0, input.size)
        digest.doFinal(out, 0)
        return out
    }

    private fun encodeBase32(data: ByteArray): String {
        val sb = StringBuilder((data.size * 8 + 4) / 5)
        var buffer = 0
        var bitsLeft = 0
        for (b in data) {
            buffer = (buffer shl 8) or (b.toInt() and 0xFF)
            bitsLeft += 8
            while (bitsLeft >= 5) {
                val index = (buffer shr (bitsLeft - 5)) and 0x1F
                sb.append(BASE32_ALPHABET[index])
                bitsLeft -= 5
            }
        }
        if (bitsLeft > 0) {
            val index = (buffer shl (5 - bitsLeft)) and 0x1F
            sb.append(BASE32_ALPHABET[index])
        }
        return sb.toString()
    }

    fun hexToBytes(hex: String): ByteArray {
        val clean = hex.trim().removePrefix("0x").removePrefix("0X")
        require(clean.length % 2 == 0) { "Hex tidak genap" }
        return ByteArray(clean.length / 2) { i ->
            clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }

    fun bytesToHex(bytes: ByteArray): String {
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            sb.append(String.format(Locale.US, "%02x", b))
        }
        return sb.toString()
    }
}
