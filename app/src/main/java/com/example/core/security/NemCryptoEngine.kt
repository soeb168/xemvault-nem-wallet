package com.example.core.security

import org.bouncycastle.crypto.digests.KeccakDigest
import org.bouncycastle.crypto.digests.RIPEMD160Digest
import java.math.BigInteger
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.SecureRandom
import java.util.Locale

data class GeneratedNemWallet(
    val network: NemNetwork,
    val privateKeyHex: String,
    val publicKeyHex: String,
    val address: String,
)

data class SignedNemTransaction(
    val dataHex: String,
    val signatureHex: String,
    val publicKeyHex: String,
    val feeMicro: Long,
    val nemTimestamp: Long,
    val deadline: Long,
) {
    fun toAnnounceJson(): String =
        """{"data":"$dataHex","signature":"$signatureHex"}"""
}

data class ParsedTransferSummary(
    val network: NemNetwork,
    val signerPublicKeyHex: String,
    val recipientAddress: String,
    val amountMicro: Long,
    val feeMicro: Long,
    val nemTimestamp: Long,
    val deadline: Long,
    val plainMessage: String,
    val signatureValid: Boolean,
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
    private const val TX_TYPE_TRANSFER = 0x0101 // 257

    // RFC 8032 Ed25519 field & curve constants
    private val P = BigInteger.ONE.shiftLeft(255).subtract(BigInteger.valueOf(19))
    private val L = BigInteger.ONE.shiftLeft(252)
        .add(BigInteger("27742317777372353535851937790883648493"))
    private val D = BigInteger("-121665")
        .multiply(BigInteger("121666").modInverse(P))
        .mod(P)
    private val BY = BigInteger.valueOf(4).multiply(BigInteger.valueOf(5).modInverse(P)).mod(P)
    private val BX = BigInteger("15112221349535400772501151409588531511454012693041857206046113283949847762202")
    private val SQRT_M1 = BigInteger.valueOf(2).modPow(P.subtract(BigInteger.ONE).divide(BigInteger.valueOf(4)), P)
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

    fun normalizePrivateKeyHex(rawHex: String): String {
        val clean = rawHex.trim().removePrefix("0x").removePrefix("0X")
        return if (clean.length == 66 && clean.startsWith("00")) clean.substring(2) else clean
    }

    fun deriveFromPrivateKeyHex(rawHex: String, network: NemNetwork): Result<GeneratedNemWallet> =
        runCatching {
            val clean = normalizePrivateKeyHex(rawHex)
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

    fun keccak512(input: ByteArray): ByteArray {
        val digest = KeccakDigest(512)
        val out = ByteArray(64)
        digest.update(input, 0, input.size)
        digest.doFinal(out, 0)
        return out
    }

    /**
     * Serializes a NEM NIS1 Transfer Transaction (type 0x0101, version 1) in little-endian
     * binary format and signs it with NEM's Ed25519-Keccak scheme.
     */
    fun buildAndSignTransfer(
        privateKeyHex: String,
        network: NemNetwork,
        recipientAddress: String,
        amountMicro: Long,
        plainMessage: String,
        feeMicro: Long,
        nemTimestamp: Long,
        deadlineSeconds: Long = 3600L,
    ): Result<SignedNemTransaction> = runCatching {
        val cleanRecipient = NemAddressValidator.normalizeAddress(recipientAddress)
        require(NemAddressValidator.isValidAddress(cleanRecipient, network)) {
            "Alamat penerima tidak valid untuk jaringan ${network.label}"
        }
        require(isValidAddressChecksum(cleanRecipient)) {
            "Checksum alamat penerima tidak cocok — periksa kembali setiap huruf alamat tujuan"
        }
        require(amountMicro > 0L) { "Jumlah XEM harus lebih dari 0" }
        val minFee = NemAddressValidator.calculateNis1FeeMicro(amountMicro, plainMessage)
        require(feeMicro >= minFee) { "Biaya jaringan kurang dari minimum NIS1 (${NemAddressValidator.formatMicroXem(minFee, 6, true)})" }
        require(nemTimestamp > 0L) { "Timestamp NEM tidak valid" }

        val messageBytes = plainMessage.toByteArray(Charsets.UTF_8)
        require(messageBytes.size <= 1024) { "Pesan transaksi maksimal 1024 byte" }

        val privBytes = hexToBytes(normalizePrivateKeyHex(privateKeyHex))
        try {
            require(privBytes.size == 32) { "Private key harus 32 byte" }
            val wallet = deriveFromPrivateKeyBytes(privBytes, network)
            val pubBytes = hexToBytes(wallet.publicKeyHex)
            val recipientBytes = cleanRecipient.toByteArray(Charsets.US_ASCII)
            require(recipientBytes.size == 40) { "Panjang alamat penerima harus 40 byte" }

            val version = if (network == NemNetwork.MAINNET) 0x68000001 else 0x98000001.toInt()
            val deadline = nemTimestamp + deadlineSeconds.coerceIn(60L, 86_400L)
            val msgFieldLen = if (messageBytes.isEmpty()) 0 else 4 + 4 + messageBytes.size

            // Total byte size: type(4)+version(4)+ts(4)+signerLen(4)+signer(32)+fee(8)+deadline(4)+recipLen(4)+recip(40)+amount(8)+msgFieldLen(4)+msgPayload
            val totalSize = 4 + 4 + 4 + 4 + 32 + 8 + 4 + 4 + 40 + 8 + 4 + msgFieldLen
            val buf = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN)
            buf.putInt(TX_TYPE_TRANSFER)
            buf.putInt(version)
            buf.putInt(nemTimestamp.toInt())
            buf.putInt(32)
            buf.put(pubBytes)
            buf.putLong(feeMicro)
            buf.putInt(deadline.toInt())
            buf.putInt(40)
            buf.put(recipientBytes)
            buf.putLong(amountMicro)
            buf.putInt(msgFieldLen)
            if (messageBytes.isNotEmpty()) {
                buf.putInt(1) // plain unencrypted message
                buf.putInt(messageBytes.size)
                buf.put(messageBytes)
            }

            val txData = buf.array()
            val sig = signWithKeyBytes(privBytes, pubBytes, txData)
            SignedNemTransaction(
                dataHex = bytesToHex(txData),
                signatureHex = bytesToHex(sig),
                publicKeyHex = wallet.publicKeyHex,
                feeMicro = feeMicro,
                nemTimestamp = nemTimestamp,
                deadline = deadline,
            )
        } finally {
            privBytes.fill(0)
        }
    }

    /**
     * Produces a 64-byte NEM NIS1 Ed25519-Keccak signature over [message].
     */
    private fun signWithKeyBytes(privBytes: ByteArray, pubBytes: ByteArray, message: ByteArray): ByteArray {
        val reversed = privBytes.reversedArray()
        val h = keccak512(reversed)
        reversed.fill(0)

        val aBytes = h.copyOfRange(0, 32)
        aBytes[0] = (aBytes[0].toInt() and 0xF8).toByte()
        aBytes[31] = ((aBytes[31].toInt() and 0x3F) or 0x40).toByte()
        val a = BigInteger(1, aBytes.reversedArray())
        aBytes.fill(0)

        val prefix = h.copyOfRange(32, 64)
        h.fill(0)

        val rInput = ByteArray(prefix.size + message.size)
        System.arraycopy(prefix, 0, rInput, 0, prefix.size)
        System.arraycopy(message, 0, rInput, prefix.size, message.size)
        prefix.fill(0)

        val rHash = keccak512(rInput)
        rInput.fill(0)
        val r = BigInteger(1, rHash.reversedArray()).mod(L)
        rHash.fill(0)

        val rEncoded = ed25519EncodePublicKey(ed25519ScalarMultBase(r))

        val kInput = ByteArray(32 + 32 + message.size)
        System.arraycopy(rEncoded, 0, kInput, 0, 32)
        System.arraycopy(pubBytes, 0, kInput, 32, 32)
        System.arraycopy(message, 0, kInput, 64, message.size)
        val kHash = keccak512(kInput)
        kInput.fill(0)
        val k = BigInteger(1, kHash.reversedArray()).mod(L)
        kHash.fill(0)

        val s = r.add(k.multiply(a)).mod(L)
        val sEncoded = bigIntToLittleEndian32(s)

        val sig = ByteArray(64)
        System.arraycopy(rEncoded, 0, sig, 0, 32)
        System.arraycopy(sEncoded, 0, sig, 32, 32)
        sEncoded.fill(0)
        return sig
    }

    /**
     * Verifies a 64-byte NEM NIS1 Ed25519-Keccak signature against [publicKeyBytes] and [message].
     */
    fun verifyNemSignature(publicKeyBytes: ByteArray, message: ByteArray, signature: ByteArray): Boolean {
        if (publicKeyBytes.size != 32 || signature.size != 64) return false
        val rBytes = signature.copyOfRange(0, 32)
        val sBytes = signature.copyOfRange(32, 64)
        val s = BigInteger(1, sBytes.reversedArray())
        if (s.signum() < 0 || s >= L) return false

        val aPoint = ed25519DecodePoint(publicKeyBytes) ?: return false
        val rPoint = ed25519DecodePoint(rBytes) ?: return false

        val kInput = ByteArray(32 + 32 + message.size)
        System.arraycopy(rBytes, 0, kInput, 0, 32)
        System.arraycopy(publicKeyBytes, 0, kInput, 32, 32)
        System.arraycopy(message, 0, kInput, 64, message.size)
        val k = BigInteger(1, keccak512(kInput).reversedArray()).mod(L)

        val lhs = ed25519EncodePublicKey(ed25519ScalarMultBase(s))
        val rhs = ed25519EncodePublicKey(pointAdd(rPoint, ed25519ScalarMult(aPoint, k)))
        return lhs.contentEquals(rhs)
    }

    /**
     * Parses a serialized NEM NIS1 Transfer Transaction (type 0x0101, version 1)
     * and verifies its detached Ed25519-Keccak signature locally before broadcast.
     */
    fun verifySignedTransfer(dataHex: String, signatureHex: String): Result<ParsedTransferSummary> =
        runCatching {
            val cleanData = dataHex.trim().removePrefix("0x").removePrefix("0X")
            val cleanSig = signatureHex.trim().removePrefix("0x").removePrefix("0X")
            require(NemAddressValidator.isValidHexPayload(cleanData)) { "Data transaksi hex tidak valid" }
            require(NemAddressValidator.isValidHexPayload(cleanSig)) { "Signature hex tidak valid" }
            val txBytes = hexToBytes(cleanData)
            val sigBytes = hexToBytes(cleanSig)
            require(sigBytes.size == 64) { "Panjang signature harus tepat 64 byte (128 hex)" }
            require(txBytes.size >= 116) { "Payload transaksi terlalu pendek untuk NIS1 Transfer" }

            val buf = ByteBuffer.wrap(txBytes).order(ByteOrder.LITTLE_ENDIAN)
            val txType = buf.int
            require(txType == TX_TYPE_TRANSFER) { "Hanya transaksi Transfer NIS1 (0x0101) yang didukung untuk pratinjau lokal" }
            val version = buf.int
            val network = when (version) {
                0x68000001, 0x68000002 -> NemNetwork.MAINNET
                0x98000001.toInt(), 0x98000002.toInt() -> NemNetwork.TESTNET
                else -> throw IllegalArgumentException("Versi jaringan transaksi tidak dikenali")
            }
            val timeStamp = buf.int.toLong() and 0xFFFFFFFFL
            val signerLen = buf.int
            require(signerLen == 32 && buf.remaining() >= 32) { "Public key pengirim tidak valid" }
            val signerBytes = ByteArray(32)
            buf.get(signerBytes)
            val feeMicro = buf.long
            require(feeMicro >= 0L) { "Biaya transaksi tidak boleh negatif" }
            val deadline = buf.int.toLong() and 0xFFFFFFFFL
            val recipientLen = buf.int
            require(recipientLen == 40 && buf.remaining() >= 40) { "Alamat penerima tidak valid" }
            val recipientBytes = ByteArray(40)
            buf.get(recipientBytes)
            val recipientAddress = String(recipientBytes, Charsets.US_ASCII)
            val amountMicro = buf.long
            require(amountMicro > 0L) { "Jumlah transaksi harus lebih dari 0" }
            val msgFieldLen = buf.int
            require(msgFieldLen >= 0 && buf.remaining() >= msgFieldLen) { "Panjang pesan tidak valid" }
            val plainMessage = if (msgFieldLen == 0) {
                ""
            } else {
                require(msgFieldLen >= 8) { "Format pesan transaksi tidak valid" }
                val msgType = buf.int
                val payloadLen = buf.int
                require(payloadLen >= 0 && payloadLen == msgFieldLen - 8 && buf.remaining() >= payloadLen) {
                    "Panjang payload pesan tidak cocok"
                }
                val payload = ByteArray(payloadLen)
                buf.get(payload)
                if (msgType == 1) String(payload, Charsets.UTF_8) else "(pesan terenkripsi/hex)"
            }
            require(!buf.hasRemaining()) { "Terdapat byte tambahan mencurigakan di akhir payload transaksi" }
            val sigValid = verifyNemSignature(signerBytes, txBytes, sigBytes)
            ParsedTransferSummary(
                network = network,
                signerPublicKeyHex = bytesToHex(signerBytes),
                recipientAddress = recipientAddress,
                amountMicro = amountMicro,
                feeMicro = feeMicro,
                nemTimestamp = timeStamp,
                deadline = deadline,
                plainMessage = plainMessage,
                signatureValid = sigValid,
            )
        }

    private fun ed25519ScalarMult(point: ExtPoint, scalar: BigInteger): ExtPoint {
        var result = ExtPoint(BigInteger.ZERO, BigInteger.ONE, BigInteger.ONE, BigInteger.ZERO)
        var addend = point
        var k = scalar
        while (k.signum() > 0) {
            if (k.testBit(0)) result = pointAdd(result, addend)
            addend = pointAdd(addend, addend)
            k = k.shiftRight(1)
        }
        return result
    }

    private fun ed25519DecodePoint(encoded: ByteArray): ExtPoint? {
        if (encoded.size != 32) return null
        val yCopy = encoded.copyOf()
        val xSign = (yCopy[31].toInt() ushr 7) and 1
        yCopy[31] = (yCopy[31].toInt() and 0x7F).toByte()
        val y = BigInteger(1, yCopy.reversedArray())
        if (y >= P) return null

        val y2 = y.multiply(y).mod(P)
        val u = y2.subtract(BigInteger.ONE).mod(P)
        val v = D.multiply(y2).add(BigInteger.ONE).mod(P)
        val v3 = v.pow(3).mod(P)
        val v7 = v3.multiply(v3).multiply(v).mod(P)
        val exp = P.subtract(BigInteger.valueOf(5)).divide(BigInteger.valueOf(8))
        var x = u.multiply(v3).multiply(u.multiply(v7).modPow(exp, P)).mod(P)
        val check = v.multiply(x).multiply(x).mod(P)
        if (check != u) {
            if (check == u.negate().mod(P)) {
                x = x.multiply(SQRT_M1).mod(P)
            } else {
                return null
            }
        }
        if (x.signum() == 0 && xSign == 1) return null
        if ((if (x.testBit(0)) 1 else 0) != xSign) {
            x = P.subtract(x)
        }
        return ExtPoint(x, y, BigInteger.ONE, x.multiply(y).mod(P))
    }

    private fun bigIntToLittleEndian32(value: BigInteger): ByteArray {
        val out = ByteArray(32)
        val be = value.toByteArray()
        for (i in 0 until 32) {
            val srcIdx = be.size - 1 - i
            out[i] = if (srcIdx >= 0) be[srcIdx] else 0
        }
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

    /**
     * Verifies the 4-byte Keccak-256 checksum inside a 40-char Base32 NEM NIS1 address.
     */
    fun isValidAddressChecksum(rawAddress: String): Boolean {
        val clean = NemAddressValidator.normalizeAddress(rawAddress)
        if (!NemAddressValidator.isValidAddress(clean)) return false
        val raw = decodeBase32(clean) ?: return false
        if (raw.size != 25) return false
        val expectedVersion = when (clean.first()) {
            'N' -> MAINNET_VERSION
            'T' -> TESTNET_VERSION
            else -> return false
        }
        if (raw[0] != expectedVersion) return false
        val versioned = raw.copyOfRange(0, 21)
        val checksum = keccak256(versioned).copyOfRange(0, 4)
        val actual = raw.copyOfRange(21, 25)
        return checksum.contentEquals(actual)
    }

    private fun decodeBase32(encoded: String): ByteArray? {
        var buffer = 0
        var bitsLeft = 0
        val out = ArrayList<Byte>((encoded.length * 5) / 8)
        for (c in encoded) {
            val idx = BASE32_ALPHABET.indexOf(c)
            if (idx < 0) return null
            buffer = (buffer shl 5) or idx
            bitsLeft += 5
            if (bitsLeft >= 8) {
                out.add(((buffer shr (bitsLeft - 8)) and 0xFF).toByte())
                bitsLeft -= 8
            }
        }
        return out.toByteArray()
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
