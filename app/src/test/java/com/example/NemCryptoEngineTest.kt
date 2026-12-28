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
}
