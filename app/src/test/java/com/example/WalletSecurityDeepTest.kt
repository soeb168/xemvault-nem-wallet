package com.example

import com.example.core.data.NodeEntity
import com.example.core.data.VaultPreferences
import com.example.core.i18n.LocalizedStrings
import com.example.core.i18n.WorldCatalog
import com.example.core.network.ExchangeTradingClient
import com.example.core.security.AuditSeverity
import com.example.core.security.MnemonicWalletEngine
import com.example.core.security.NemAddressValidator
import com.example.core.security.NemCryptoEngine
import com.example.core.security.NemNetwork
import com.example.core.security.NemQrParser
import com.example.core.security.ParsedNemQr
import com.example.core.security.PqEnvelope
import com.example.core.security.QuantumVaultEngine
import com.example.core.security.WalletSecurityAuditor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Deep security verification suite covering:
 * - Post-Quantum CRYSTALS-Kyber-1024 KEM + CRYSTALS-Dilithium-3 + SHA3-512 + AES-256-GCM
 * - BIP-39 12/24-word mnemonic entropy, checksum tamper rejection, passphrase separation
 * - Ed25519-Keccak deterministic key derivation & network isolation
 * - Poloniex v3 HMAC-SHA256 & Gate.io v4 HMAC-SHA512 request signing integrity
 * - Host allowlist / SSRF / metadata endpoint / scheme injection blocking
 * - QR parser fuzz & malformed input resilience
 * - Service fee arithmetic bounds & overflow prevention
 * - World language (RTL) & all-currency formatting sanity
 */
class WalletSecurityDeepTest {

    @Test
    fun quantumVault_hybridKyberDilithium_roundTripAndTamperDetection() {
        val selfTest = QuantumVaultEngine.runSelfTest()
        assertTrue("Kyber round-trip failed", selfTest.kyberRoundTripPassed)
        assertTrue("Kyber tampered ciphertext must be rejected", selfTest.kyberTamperRejected)
        assertTrue("Dilithium sign/verify failed", selfTest.dilithiumSignVerifyPassed)
        assertTrue("Dilithium forged message must be rejected", selfTest.dilithiumForgeryRejected)

        // Envelope serialization & wrong-key rejection
        val (kybPub1, kybPriv1) = QuantumVaultEngine.generateKyberKeyPair()
        val (kybPub2, kybPriv2) = QuantumVaultEngine.generateKyberKeyPair()
        val (dilPub1, dilPriv1) = QuantumVaultEngine.generateDilithiumKeyPair()
        val secret = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"

        val env = QuantumVaultEngine.sealHybrid(secret, kybPub1, dilPriv1)
        val parsed = PqEnvelope.parse(env.serialize())
        assertNotNull(parsed)
        assertEquals(secret, QuantumVaultEngine.openHybrid(parsed!!, kybPriv1, dilPub1).getOrThrow())

        // Wrong Kyber private key must fail decryption
        assertTrue(QuantumVaultEngine.openHybrid(parsed, kybPriv2, dilPub1).isFailure)
        // Fresh IV/encapsulation ensures identical plaintext never yields identical ciphertext
        val env2 = QuantumVaultEngine.sealHybrid(secret, kybPub1, dilPriv1)
        assertNotEquals(env.ciphertextB64, env2.ciphertextB64)
        assertNotEquals(env.ivB64, env2.ivB64)
        assertNotEquals(kybPub1.encoded.toList(), kybPub2.encoded.toList())
    }

    @Test
    fun mnemonicEngine_12And24Words_checksumAndPassphraseIsolation() {
        val words12 = MnemonicWalletEngine.generateMnemonicWords(use24Words = false)
        assertEquals(12, words12.size)
        assertTrue(MnemonicWalletEngine.validateMnemonic(words12.joinToString(" ")).isSuccess)

        val words24 = MnemonicWalletEngine.generateMnemonicWords(use24Words = true)
        assertEquals(24, words24.size)
        val phrase24 = words24.joinToString(" ")
        assertTrue(MnemonicWalletEngine.validateMnemonic(phrase24).isSuccess)

        // Determinism
        val r1 = MnemonicWalletEngine.deriveWalletFromMnemonic(phrase24, "secretPass#1", NemNetwork.MAINNET, 0).getOrThrow()
        val r2 = MnemonicWalletEngine.deriveWalletFromMnemonic(phrase24, "secretPass#1", NemNetwork.MAINNET, 0).getOrThrow()
        assertEquals(r1.wallet.address, r2.wallet.address)
        assertEquals(r1.wallet.privateKeyHex, r2.wallet.privateKeyHex)
        assertEquals(r1.pqFingerprintHex, r2.pqFingerprintHex)

        // Passphrase separation (quantum-safe word #25)
        val rDiffPass = MnemonicWalletEngine.deriveWalletFromMnemonic(phrase24, "secretPass#2", NemNetwork.MAINNET, 0).getOrThrow()
        assertNotEquals(r1.wallet.address, rDiffPass.wallet.address)
        assertNotEquals(r1.wallet.privateKeyHex, rDiffPass.wallet.privateKeyHex)

        // Account index rotation yields distinct receive address
        val rNextIdx = MnemonicWalletEngine.deriveWalletFromMnemonic(phrase24, "secretPass#1", NemNetwork.MAINNET, 1).getOrThrow()
        assertNotEquals(r1.wallet.address, rNextIdx.wallet.address)

        // Tampered word must fail checksum or wordlist validation
        val tamperedWords = words24.toMutableList()
        tamperedWords[0] = if (tamperedWords[0] == "abandon") "ability" else "abandon"
        assertTrue(MnemonicWalletEngine.validateMnemonic(tamperedWords.joinToString(" ")).isFailure)

        // Wrong word count rejected
        assertTrue(MnemonicWalletEngine.validateMnemonic("abandon ability able").isFailure)
    }

    @Test
    fun ed25519_rejectsInvalidKeysAndIsolatesNetworks() {
        assertTrue(NemCryptoEngine.deriveFromPrivateKeyHex("zzzz", NemNetwork.MAINNET).isFailure)
        assertTrue(NemCryptoEngine.deriveFromPrivateKeyHex("00112233", NemNetwork.MAINNET).isFailure)

        val fixedKey = "a1b2c3d4e5f60718293a4b5c6d7e8f90a1b2c3d4e5f60718293a4b5c6d7e8f90"
        val main = NemCryptoEngine.deriveFromPrivateKeyHex(fixedKey, NemNetwork.MAINNET).getOrThrow()
        val test = NemCryptoEngine.deriveFromPrivateKeyHex(fixedKey, NemNetwork.TESTNET).getOrThrow()

        assertTrue(main.address.startsWith("N"))
        assertTrue(test.address.startsWith("T"))
        assertNotEquals(main.address, test.address)
        assertTrue(NemAddressValidator.isValidAddress(main.address, NemNetwork.MAINNET))
        assertFalse(NemAddressValidator.isValidAddress(main.address, NemNetwork.TESTNET))
    }

    @Test
    fun exchangeSignatures_deterministicAndSensitiveToPayloadAndSecret() {
        val poloSig1 = ExchangeTradingClient.signPoloniexV3(
            method = "POST",
            path = "/orders",
            bodyJson = """{"symbol":"XEM_USDT","side":"BUY","type":"LIMIT","price":"0.02","quantity":"100"}""",
            timestampMs = "1700000000000",
            secret = "test-secret-alpha",
        )
        val poloSig2 = ExchangeTradingClient.signPoloniexV3(
            method = "POST",
            path = "/orders",
            bodyJson = """{"symbol":"XEM_USDT","side":"BUY","type":"LIMIT","price":"0.02","quantity":"100"}""",
            timestampMs = "1700000000000",
            secret = "test-secret-alpha",
        )
        val poloSigTampered = ExchangeTradingClient.signPoloniexV3(
            method = "POST",
            path = "/orders",
            bodyJson = """{"symbol":"XEM_USDT","side":"BUY","type":"LIMIT","price":"0.02","quantity":"999"}""",
            timestampMs = "1700000000000",
            secret = "test-secret-alpha",
        )
        assertEquals(poloSig1, poloSig2)
        assertNotEquals(poloSig1, poloSigTampered)
        assertFalse(poloSig1.contains("test-secret-alpha"))

        val gateSig1 = ExchangeTradingClient.signGateIoV4(
            method = "GET",
            path = "/api/v4/spot/accounts",
            queryString = "",
            bodyJson = "",
            timestampSec = "1700000000",
            secret = "gate-secret-beta",
        )
        val gateSigWrongSecret = ExchangeTradingClient.signGateIoV4(
            method = "GET",
            path = "/api/v4/spot/accounts",
            queryString = "",
            bodyJson = "",
            timestampSec = "1700000000",
            secret = "gate-secret-gamma",
        )
        assertEquals(128, gateSig1.length) // HMAC-SHA512 hex length
        assertNotEquals(gateSig1, gateSigWrongSecret)
        assertFalse(gateSig1.contains("gate-secret-beta"))
    }

    @Test
    fun urlAllowlistAndNodeValidation_blockInjectionAndMetadataEndpoints() {
        // Exchange API strictly HTTPS + official hosts only
        assertTrue(NemAddressValidator.validateExchangeUrl("https://api.poloniex.com/markets/XEM_USDT/ticker24h").isSuccess)
        assertTrue(NemAddressValidator.validateExchangeUrl("https://api.gateio.ws/api/v4/spot/tickers").isSuccess)
        assertTrue(NemAddressValidator.validateExchangeUrl("http://api.poloniex.com/markets").isFailure)
        assertTrue(NemAddressValidator.validateExchangeUrl("https://evil.example.com/api.poloniex.com").isFailure)
        assertTrue(NemAddressValidator.validateExchangeUrl("https://169.254.169.254/latest/meta-data").isFailure)
        assertTrue(NemAddressValidator.validateExchangeUrl("javascript:alert(1)").isFailure)

        // Custom node validator blocks metadata IP, loopback, private LAN & dangerous schemes
        assertTrue(NemAddressValidator.validateNodeUrl("https://hugealice3.nem.ninja:7891").isSuccess)
        assertTrue(NemAddressValidator.validateNodeUrl("http://75.119.142.41:7890").isSuccess)
        assertTrue(NemAddressValidator.validateNodeUrl("http://169.254.169.254/latest").isFailure)
        assertTrue(NemAddressValidator.validateNodeUrl("https://metadata.google.internal").isFailure)
        assertTrue(NemAddressValidator.validateNodeUrl("http://localhost:7890").isFailure)
        assertTrue(NemAddressValidator.validateNodeUrl("http://127.0.0.1:7890").isFailure)
        assertTrue(NemAddressValidator.validateNodeUrl("http://10.0.0.1:7890").isFailure)
        assertTrue(NemAddressValidator.validateNodeUrl("http://172.16.0.5:7890").isFailure)
        assertTrue(NemAddressValidator.validateNodeUrl("http://192.168.1.1:7890").isFailure)
        assertTrue(NemAddressValidator.validateNodeUrl("http://[::1]:7890").isFailure)
        assertTrue(NemAddressValidator.validateNodeUrl("http://printer.local:7890").isFailure)
        assertTrue(NemAddressValidator.validateNodeUrl("file:///etc/passwd").isFailure)
        assertTrue(NemAddressValidator.validateNodeUrl("https://node.example.com:99999").isFailure)
    }

    @Test
    fun qrParser_resistsMalformedAndFuzzInputs() {
        val nastyInputs = listOf(
            "",
            "   ",
            "{not valid json",
            """{"type":99,"data":{}}""",
            """{"type":3,"data":{"name":"pc"}}""",
            """{"type":2,"data":{"addr":"INVALID_ADDR"}}""",
            "' OR 1=1 --",
            "../../etc/passwd",
            "A".repeat(2000),
        )
        for (input in nastyInputs) {
            assertTrue("Expected Invalid for: $input", NemQrParser.parse(input) is ParsedNemQr.Invalid)
        }
    }

    @Test
    fun serviceFeeCalculation_enforcesSafeBoundsAndClamping() {
        assertEquals(0L, NemAddressValidator.calculateServiceFeeMicro(100_000_000L, false, "PERCENT", 0.25, 0L, 100_000L, 25_000_000L))
        assertEquals(0L, NemAddressValidator.calculateServiceFeeMicro(-500L, true, "PERCENT", 0.25, 0L, 100_000L, 25_000_000L))
        // Min clamping
        assertEquals(100_000L, NemAddressValidator.calculateServiceFeeMicro(1_000_000L, true, "PERCENT", 0.25, 0L, 100_000L, 25_000_000L))
        // Max clamping
        assertEquals(25_000_000L, NemAddressValidator.calculateServiceFeeMicro(50_000_000_000L, true, "PERCENT", 0.25, 0L, 100_000L, 25_000_000L))
        // Exact 0.25% of 1000 XEM = 2.5 XEM = 2_500_000 micro
        assertEquals(2_500_000L, NemAddressValidator.calculateServiceFeeMicro(1_000_000_000L, true, "PERCENT", 0.25, 0L, 100_000L, 25_000_000L))
    }

    @Test
    fun securityAuditorAndWorldCatalog_produceHealthyReportAndCoverage() {
        val tlsNode = NodeEntity(
            url = "https://hugealice3.nem.ninja:7891",
            name = "HugeAlice3",
            region = "Global",
            network = "MAINNET",
            isTls = true,
            online = true,
            latencyMs = 120L,
            blockHeight = 5000000L,
        )
        val report = WalletSecurityAuditor.runDeepAudit(
            keystoreVault = null,
            prefs = VaultPreferences(screenShieldEnabled = true),
            nodes = listOf(tlsNode),
            wallets = emptyList(),
            activeNode = tlsNode,
            allowBackupDisabled = true,
        )
        assertEquals("No critical failures expected", 0, report.failCount)
        assertTrue("Expected high audit score (>=85), got ${report.score}", report.score >= 85)
        assertTrue(report.checks.any { it.id == "pq_hybrid" && it.severity == AuditSeverity.PASS })

        // Verify world catalog & RTL languages
        assertTrue(WorldCatalog.languages.size >= 50)
        assertTrue(WorldCatalog.findLanguage("ar").isRtl)
        assertFalse(WorldCatalog.findLanguage("id").isRtl)
        assertTrue(WorldCatalog.getAllCurrencies().size >= 100)
        assertEquals("Home", LocalizedStrings.forLanguage("en").navHome)
        assertEquals("الرئيسية", LocalizedStrings.forLanguage("ar").navHome)
    }
}
