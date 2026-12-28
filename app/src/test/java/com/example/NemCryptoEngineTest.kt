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
}
