package com.example

import com.example.core.security.NemAddressValidator
import com.example.core.security.NemCryptoEngine
import com.example.core.security.NemNetwork
import com.example.core.security.NemQrParser
import com.example.core.security.ParsedNemQr
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NemCryptoEngineTest {

    @Test
    fun generateMainnetAndTestnetWallets_produceValidAddresses() {
        val main = NemCryptoEngine.generateNewWallet(NemNetwork.MAINNET)
        assertEquals(64, main.privateKeyHex.length)
        assertEquals(64, main.publicKeyHex.length)
        assertEquals(40, main.address.length)
        assertTrue(main.address.startsWith("N"))
        assertTrue(NemAddressValidator.isValidAddress(main.address, NemNetwork.MAINNET))

        val rederived = NemCryptoEngine.deriveFromPrivateKeyHex(main.privateKeyHex, NemNetwork.MAINNET).getOrThrow()
        assertEquals(main.address, rederived.address)
        assertEquals(main.publicKeyHex, rederived.publicKeyHex)

        val test = NemCryptoEngine.generateNewWallet(NemNetwork.TESTNET)
        assertTrue(test.address.startsWith("T"))
        assertTrue(NemAddressValidator.isValidAddress(test.address, NemNetwork.TESTNET))
    }

    @Test
    fun qrParser_parsesPlainAddressAndNanoWalletJson() {
        val plain = "NB3HYYXEBPMK3UI76BKQ7MCXK7B6YPGC3OZ3LZMD"
        val resPlain = NemQrParser.parse(plain)
        assertTrue(resPlain is ParsedNemQr.AddressOnly)
        assertEquals(plain, (resPlain as ParsedNemQr.AddressOnly).address)

        val type2 = """{"v":2,"type":2,"data":{"addr":"NB3HYY-XEBPMK-3UI76B-KQ7MCX-K7B6YP-GC3OZ3-LZMD","name":"PC Vault"}}"""
        val resType2 = NemQrParser.parse(type2)
        assertTrue(resType2 is ParsedNemQr.AddressOnly)
        assertEquals("PC Vault", (resType2 as ParsedNemQr.AddressOnly).label)

        val type3 = """{"v":2,"type":3,"data":{"name":"NanoWallet","priv_key":"00112233445566778899aabbccddeeff00112233445566778899aabbccddeeff","salt":"aabbccdd"}}"""
        val resType3 = NemQrParser.parse(type3)
        assertTrue(resType3 is ParsedNemQr.EncryptedPcWallet)
        assertEquals("NanoWallet", (resType3 as ParsedNemQr.EncryptedPcWallet).walletName)
    }

    @Test
    fun buildAndSignTransfer_producesValidEd25519KeccakSignature() {
        val sender = NemCryptoEngine.generateNewWallet(NemNetwork.MAINNET)
        val recipient = NemCryptoEngine.generateNewWallet(NemNetwork.MAINNET)
        val fee = NemAddressValidator.calculateNis1FeeMicro(10_000_000L, "Hello NEM")
        val signedWithMsg = NemCryptoEngine.buildAndSignTransfer(
            privateKeyHex = sender.privateKeyHex,
            network = NemNetwork.MAINNET,
            recipientAddress = recipient.address,
            amountMicro = 10_000_000L,
            plainMessage = "Hello NEM",
            feeMicro = fee,
            nemTimestamp = 123_456_789L,
        ).getOrThrow()

        val pubBytes = NemCryptoEngine.hexToBytes(signedWithMsg.publicKeyHex)
        val dataBytes = NemCryptoEngine.hexToBytes(signedWithMsg.dataHex)
        val sigBytes = NemCryptoEngine.hexToBytes(signedWithMsg.signatureHex)
        assertEquals(64, sigBytes.size)
        assertTrue(NemCryptoEngine.verifyNemSignature(pubBytes, dataBytes, sigBytes))

        // Mutating one byte must invalidate the signature
        val tampered = dataBytes.copyOf()
        tampered[0] = (tampered[0].toInt() xor 0x01).toByte()
        assertTrue(!NemCryptoEngine.verifyNemSignature(pubBytes, tampered, sigBytes))

        // Verify empty-message transfer transaction
        val testSender = NemCryptoEngine.generateNewWallet(NemNetwork.TESTNET)
        val testRecipient = NemCryptoEngine.generateNewWallet(NemNetwork.TESTNET)
        val signedEmpty = NemCryptoEngine.buildAndSignTransfer(
            privateKeyHex = testSender.privateKeyHex,
            network = NemNetwork.TESTNET,
            recipientAddress = testRecipient.address,
            amountMicro = 1_000_000L,
            plainMessage = "",
            feeMicro = NemAddressValidator.calculateNis1FeeMicro(1_000_000L, ""),
            nemTimestamp = 123_456_789L,
        ).getOrThrow()
        assertTrue(
            NemCryptoEngine.verifyNemSignature(
                NemCryptoEngine.hexToBytes(signedEmpty.publicKeyHex),
                NemCryptoEngine.hexToBytes(signedEmpty.dataHex),
                NemCryptoEngine.hexToBytes(signedEmpty.signatureHex),
            )
        )
    }

    @Test
    fun buildAndSignTransfer_matchesExactNis1BinaryLayoutAndOfflineVerification() {
        val sender = NemCryptoEngine.generateNewWallet(NemNetwork.MAINNET)
        val recipient = NemCryptoEngine.generateNewWallet(NemNetwork.MAINNET)
        val msg = "Offline Test"
        val msgBytes = msg.toByteArray(Charsets.UTF_8)
        val amount = 2_500_000L
        val fee = NemAddressValidator.calculateNis1FeeMicro(amount, msg)
        val ts = 370_000_000L
        val deadlineSec = 10_800L

        // Verify 66-char leading-00 NanoWallet private key normalization works identically
        val paddedKey = "00${sender.privateKeyHex}"
        val rederived = NemCryptoEngine.deriveFromPrivateKeyHex(paddedKey, NemNetwork.MAINNET).getOrThrow()
        assertEquals(sender.address, rederived.address)

        val signed = NemCryptoEngine.buildAndSignTransfer(
            privateKeyHex = paddedKey,
            network = NemNetwork.MAINNET,
            recipientAddress = recipient.address,
            amountMicro = amount,
            plainMessage = msg,
            feeMicro = fee,
            nemTimestamp = ts,
            deadlineSeconds = deadlineSec,
        ).getOrThrow()

        val raw = NemCryptoEngine.hexToBytes(signed.dataHex)
        val buf = java.nio.ByteBuffer.wrap(raw).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        assertEquals(0x0101, buf.int)              // type = TRANSFER
        assertEquals(0x68000001, buf.int)          // version = MAINNET v1
        assertEquals(ts.toInt(), buf.int)          // timeStamp
        assertEquals(32, buf.int)                  // signer length
        val signerBuf = ByteArray(32).also { buf.get(it) }
        assertEquals(sender.publicKeyHex, NemCryptoEngine.bytesToHex(signerBuf))
        assertEquals(fee, buf.long)                // fee
        assertEquals((ts + deadlineSec).toInt(), buf.int) // deadline
        assertEquals(40, buf.int)                  // recipient length
        val recipBuf = ByteArray(40).also { buf.get(it) }
        assertEquals(recipient.address, String(recipBuf, Charsets.US_ASCII))
        assertEquals(amount, buf.long)             // amount
        assertEquals(8 + msgBytes.size, buf.int)   // message field length
        assertEquals(1, buf.int)                   // plain message type
        assertEquals(msgBytes.size, buf.int)       // payload length
        val payloadBuf = ByteArray(msgBytes.size).also { buf.get(it) }
        assertEquals(msg, String(payloadBuf, Charsets.UTF_8))
        assertEquals(0, buf.remaining())

        // Offline parser verifies signature & fields cleanly
        val parsed = NemCryptoEngine.verifySignedTransfer(signed.dataHex, signed.signatureHex).getOrThrow()
        assertTrue(parsed.signatureValid)
        assertEquals(NemNetwork.MAINNET, parsed.network)
        assertEquals(recipient.address, parsed.recipientAddress)
        assertEquals(amount, parsed.amountMicro)
        assertEquals(fee, parsed.feeMicro)
        assertEquals(ts, parsed.nemTimestamp)
        assertEquals(ts + deadlineSec, parsed.deadline)
        assertEquals(msg, parsed.plainMessage)

        // Mutating signature must fail local verification
        val badSig = signed.signatureHex.substring(0, 126) +
            if (signed.signatureHex.endsWith("00")) "01" else "00"
        val badParsed = NemCryptoEngine.verifySignedTransfer(signed.dataHex, badSig).getOrThrow()
        assertTrue(!badParsed.signatureValid)

        // Announce JSON format
        assertEquals(
            """{"data":"${signed.dataHex}","signature":"${signed.signatureHex}"}""",
            signed.toAnnounceJson(),
        )

        // Underpaid fee must be rejected locally before signing
        assertTrue(
            NemCryptoEngine.buildAndSignTransfer(
                privateKeyHex = sender.privateKeyHex,
                network = NemNetwork.MAINNET,
                recipientAddress = recipient.address,
                amountMicro = amount,
                plainMessage = msg,
                feeMicro = 1L,
                nemTimestamp = ts,
            ).isFailure
        )
    }

    @Test
    fun nisErrorMapper_translatesCommonNodeRejectionCodes() {
        val futureMsg = com.example.core.network.NisErrorMapper.formatRejection("FAILURE_TIMESTAMP_TOO_FAR_IN_FUTURE", 2)
        assertTrue(futureMsg.contains("Waktu transaksi", ignoreCase = true))

        val deadlineMsg = com.example.core.network.NisErrorMapper.formatRejection("FAILURE_PAST_DEADLINE", 2)
        assertTrue(deadlineMsg.contains("deadline", ignoreCase = true))

        val sigMsg = com.example.core.network.NisErrorMapper.formatRejection("FAILURE_SIGNATURE_NOT_VERIFIABLE", 2)
        assertTrue(sigMsg.contains("Tanda tangan", ignoreCase = true))

        val feeMsg = com.example.core.network.NisErrorMapper.formatRejection("FAILURE_INSUFFICIENT_FEE", 2)
        assertTrue(feeMsg.contains("Biaya", ignoreCase = true))

        val balMsg = com.example.core.network.NisErrorMapper.formatRejection("FAILURE_INSUFFICIENT_BALANCE", 2)
        assertTrue(balMsg.contains("Saldo", ignoreCase = true))

        val netMsg = com.example.core.network.NisErrorMapper.formatRejection("FAILURE_WRONG_NETWORK", 2)
        assertTrue(netMsg.contains("Jaringan", ignoreCase = true))
    }
}
