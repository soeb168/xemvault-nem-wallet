package com.example

import com.example.core.network.ExchangeTradingClient
import com.example.core.network.NisErrorMapper
import com.example.core.security.NanoWalletPcImporter
import com.example.core.security.NemAddressValidator
import com.example.core.security.NemCryptoEngine
import com.example.core.security.NemNetwork
import com.example.core.security.ParsedNemQr
import com.example.core.security.ParsedPcWalletPayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class SupernodePcImportTradingTest {

    @Test
    fun wltBase64PassEnc_roundTripAndUnlockSucceeds() {
        val sampleWallet = NemCryptoEngine.generateNewWallet(NemNetwork.MAINNET)
        val password = "PcWalletPassword#2026"
        val wltBase64 = NanoWalletPcImporter.buildTestWltBase64(
            walletName = "DompetLaptop",
            label = "AkunUtamaPC",
            privateKeyHex = sampleWallet.privateKeyHex,
            password = password,
            network = NemNetwork.MAINNET,
        )

        val parsed = NanoWalletPcImporter.parseInput(wltBase64)
        assertTrue(parsed is ParsedPcWalletPayload.WltFile)
        val wlt = parsed as ParsedPcWalletPayload.WltFile
        assertEquals("DompetLaptop", wlt.walletName)
        assertEquals(1, wlt.accounts.size)
        val entry = wlt.accounts.first()
        assertEquals("AkunUtamaPC", entry.label)
        assertEquals(sampleWallet.address, entry.address)

        val unlocked = NanoWalletPcImporter.unlockWltAccount(entry, password)
        assertTrue(unlocked.isSuccess)
        assertEquals(sampleWallet.address, unlocked.getOrThrow().address)
        assertEquals(sampleWallet.privateKeyHex, unlocked.getOrThrow().privateKeyHex)
    }

    @Test
    fun wltPassEnc_wrongPasswordFailsGracefully() {
        val sampleWallet = NemCryptoEngine.generateNewWallet(NemNetwork.MAINNET)
        val wltBase64 = NanoWalletPcImporter.buildTestWltBase64(
            walletName = "TestPc",
            label = "Main",
            privateKeyHex = sampleWallet.privateKeyHex,
            password = "CorrectPassword!",
        )
        val wlt = NanoWalletPcImporter.parseInput(wltBase64) as ParsedPcWalletPayload.WltFile
        val wrong = NanoWalletPcImporter.unlockWltAccount(wlt.accounts.first(), "WrongPassword!")
        assertTrue(wrong.isFailure)
    }

    @Test
    fun wltPlainJsonMultiAccount_andHardwareWalletRejected() {
        val w1 = NemCryptoEngine.generateNewWallet(NemNetwork.MAINNET)
        val w2 = NemCryptoEngine.generateNewWallet(NemNetwork.TESTNET)
        val json = """
            {
              "name": "MultiPC",
              "accounts": {
                "1": { "address": "${w2.address}", "label": "TrezorHW", "algo": "trezor", "network": -104 },
                "0": { "address": "${w1.address}", "label": "BrainAcc", "algo": "pass:6k", "encrypted": "", "iv": "", "network": 104 }
              }
            }
        """.trimIndent()

        val parsed = NanoWalletPcImporter.parseInput(json)
        assertTrue(parsed is ParsedPcWalletPayload.WltFile)
        val wlt = parsed as ParsedPcWalletPayload.WltFile
        assertEquals(2, wlt.accounts.size)
        // Sorted by numeric key ("0" then "1")
        assertEquals("BrainAcc", wlt.accounts[0].label)
        assertEquals("TrezorHW", wlt.accounts[1].label)
        assertTrue(wlt.accounts[1].isHardwareUnsupported)

        val hwResult = NanoWalletPcImporter.unlockWltAccount(wlt.accounts[1], "anything")
        assertTrue(hwResult.isFailure)
    }

    @Test
    fun wltPass6kBrainwallet_derivesDeterministicAddress() {
        val pass = "RahasiaBrainwallet123"
        val keyBytes = NanoWalletPcImporter.derivePassSha(pass.toByteArray(Charsets.UTF_8), 6000)
        val privHex = NemCryptoEngine.bytesToHex(keyBytes)
        val expected = NemCryptoEngine.deriveFromPrivateKeyHex(privHex, NemNetwork.MAINNET).getOrThrow()

        val json = """
            {
              "name": "BrainPC",
              "accounts": {
                "0": { "address": "${expected.address}", "label": "Primary", "algo": "pass:6k", "encrypted": "", "iv": "", "network": 104 }
              }
            }
        """.trimIndent()
        val encoded = Base64.getEncoder().encodeToString(json.toByteArray(Charsets.UTF_8))
        val wlt = NanoWalletPcImporter.parseInput(encoded) as ParsedPcWalletPayload.WltFile
        val unlocked = NanoWalletPcImporter.unlockWltAccount(wlt.accounts.first(), pass)
        assertTrue(unlocked.isSuccess)
        assertEquals(expected.address, unlocked.getOrThrow().address)
    }

    @Test
    fun normalizeNanoWalletPrivateKey_stripsLeading00For66Hex() {
        val sample = NemCryptoEngine.generateNewWallet(NemNetwork.MAINNET)
        val prefixed = "00${sample.privateKeyHex}"
        val normalized = NanoWalletPcImporter.normalizeNanoWalletPrivateKey(prefixed)
        assertEquals(sample.privateKeyHex, normalized)

        val parsed = NanoWalletPcImporter.parseInput(prefixed)
        assertTrue(parsed is ParsedPcWalletPayload.QrPayload)
        val qr = (parsed as ParsedPcWalletPayload.QrPayload).parsed
        assertTrue(qr is ParsedNemQr.PlainPrivateKey)
        assertEquals(sample.privateKeyHex, (qr as ParsedNemQr.PlainPrivateKey).privateKeyHex)
        assertNull(NanoWalletPcImporter.normalizeNanoWalletPrivateKey("zz-invalid"))
    }

    @Test
    fun parsePoloniexAndGateIoCandles_andTrades_workSafely() {
        // Poloniex: [low, high, open, close, amount, quantity, ..., ts(9)]
        val poloCandles = ExchangeTradingClient.parsePoloniexCandles(
            listOf(
                listOf("0.019", "0.024", "0.020", "0.023", "1500.5", "70000", "0", "0", 12, 1700003600000.0),
                listOf("0.018", "0.021", "0.020", "0.019", "900", "45000", "0", "0", 8, 1700000000000.0),
                listOf("malformed"),
            )
        )
        assertEquals(2, poloCandles.size)
        assertEquals(1700000000L, poloCandles[0].timestampSec)
        assertEquals(0.019, poloCandles[0].close, 1e-6)
        assertEquals(1700003600L, poloCandles[1].timestampSec)
        assertEquals(0.024, poloCandles[1].high, 1e-6)
        assertEquals(70000.0, poloCandles[1].volume, 1e-4)

        // Gate.io: [timestampSec, quoteVol, close, high, low, open, baseVol, closed]
        val gateCandles = ExchangeTradingClient.parseGateIoCandles(
            listOf(
                listOf("1700003600", "1200", "0.022", "0.023", "0.020", "0.021", "55000", "true"),
                listOf("1700000000", "800", "0.021", "0.022", "0.019", "0.020", "40000", "true"),
            )
        )
        assertEquals(2, gateCandles.size)
        assertEquals(1700000000L, gateCandles[0].timestampSec)
        assertEquals(40000.0, gateCandles[0].volume, 1e-4)
        assertEquals(0.022, gateCandles[1].close, 1e-6)

        val poloTrades = ExchangeTradingClient.parsePoloniexTrades(
            listOf(
                mapOf("id" to "1", "price" to "0.021", "quantity" to "500", "takerSide" to "BUY", "ts" to 1700000001000.0),
                mapOf("id" to "2", "price" to "0.020", "quantity" to "120", "takerSide" to "SELL", "ts" to 1700000005000.0),
            )
        )
        assertEquals(2, poloTrades.size)
        assertEquals("SELL", poloTrades[0].side)

        val gateTrades = ExchangeTradingClient.parseGateIoTrades(
            listOf(
                mapOf("id" to "10", "price" to "0.025", "amount" to "300", "side" to "buy", "create_time_ms" to "1700000009000"),
                mapOf("id" to "11", "price" to "", "amount" to "10", "side" to "sell", "create_time_ms" to "1700000010000"),
            )
        )
        assertEquals(1, gateTrades.size)
        assertEquals("BUY", gateTrades[0].side)
        assertEquals("0.025", gateTrades[0].price)
    }

    @Test
    fun supernodeValidation_acceptsValidNisEndpoints_andRejectsPrivateHosts() {
        assertTrue(NemAddressValidator.validateNodeUrl("https://hugealice.nem.ninja:7891").isSuccess)
        assertTrue(NemAddressValidator.validateNodeUrl("http://nistest.nem.ninja:7890").isSuccess)
        assertFalse(NemAddressValidator.validateNodeUrl("http://127.0.0.1:7890").isSuccess)
        assertFalse(NemAddressValidator.validateNodeUrl("http://192.168.1.5:7890").isSuccess)
        assertNotNull(NisErrorMapper.formatRejection(null))
        assertTrue(NisErrorMapper.formatRejection("FAILURE_TIMESTAMP_TOO_FAR_IN_FUTURE").contains("Waktu"))
    }
}
