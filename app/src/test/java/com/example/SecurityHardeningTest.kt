package com.example

import com.example.core.network.ContactSheetClient
import com.example.core.security.NemAddressValidator
import com.example.core.security.NemCryptoEngine
import com.example.core.security.NemNetwork
import com.example.core.security.WalletLockManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class SecurityHardeningTest {

    @Test
    fun validateNodeUrl_blocksBypassVariantsAndUserInfo() {
        val blocked = listOf(
            "http://[::ffff:127.0.0.1]:7890",
            "http://[::ffff:169.254.169.254]:7890",
            "http://0:0:0:0:0:0:0:1:7890",
            "http://[0:0:0:0:0:0:0:1]:7890",
            "http://[fe80::1]:7890",
            "http://[fc00::1]:7890",
            "http://[fd12:3456::1]:7890",
            "http://2130706433:7890",
            "http://0x7f000001:7890",
            "http://0177.0.0.1:7890",
            "http://100.64.0.1:7890",
            "http://metadata.google.internal:7890",
            "http://metadata.google.internal.:7890",
            "http://localhost.:7890",
            "https://printer.local.:7891",
            "https://api.poloniex.com@evil.example:7891",
            "http://127.1:7890",
            "http://127.0.1:7890",
            "http://0x7f.1:7890",
            "https://example.org/" + "a".repeat(520),
        )
        for (url in blocked) {
            assertTrue("Expected blocked node URL: $url", NemAddressValidator.validateNodeUrl(url).isFailure)
        }
        assertTrue(NemAddressValidator.validateNodeUrl("https://hugealice3.nem.ninja:7891").isSuccess)
    }

    @Test
    fun validateNemScanUrl_enforcesExactHttpsHostAndNoTraversal() {
        assertTrue(NemAddressValidator.validateNemScanUrl("https://nemscan.io/").isSuccess)
        assertTrue(NemAddressValidator.validateNemScanUrl("https://nemscan.io/nodes").isSuccess)
        assertTrue(NemAddressValidator.validateNemScanUrl("https://www.nemscan.io/api/status").isSuccess)

        val blocked = listOf(
            "http://nemscan.io/",
            "https://nemscan.io/../secret",
            "https://nemscan.io@evil.example/",
            "https://nemscan.io:8443/",
            "https://evil.example/nemscan.io/",
            "https://soeb168.github.io/ScanXemVault/",
            "https://nemscan.io/" + "x".repeat(520),
        )
        for (url in blocked) {
            assertTrue("Expected blocked nemscan.io URL: $url", NemAddressValidator.validateNemScanUrl(url).isFailure)
        }

        val allowedAboutHosts = setOf("nem.io", "nemnodes.org", "nem.fyi", "github.com", "discord.com", "x.com", "docs.symbolplatform.com")
        assertTrue(NemAddressValidator.validateTrustedExternalUrl("https://nem.io/", allowedAboutHosts).isSuccess)
        assertTrue(NemAddressValidator.validateTrustedExternalUrl("https://nemnodes.org/supernodes/", allowedAboutHosts).isSuccess)
        assertTrue(NemAddressValidator.validateTrustedExternalUrl("http://nem.io/", allowedAboutHosts).isFailure)
        assertTrue(NemAddressValidator.validateTrustedExternalUrl("https://nem.io@evil.example/", allowedAboutHosts).isFailure)
        assertTrue(NemAddressValidator.validateTrustedExternalUrl("https://phishing.example/", allowedAboutHosts).isFailure)
    }

    @Test
    fun validateExchangeUrl_blocksUserInfoAndNonStandardPort() {
        assertTrue(NemAddressValidator.validateExchangeUrl("https://api.poloniex.com@evil.example/markets").isFailure)
        assertTrue(NemAddressValidator.validateExchangeUrl("https://api.poloniex.com:8443/markets").isFailure)
        assertTrue(NemAddressValidator.validateExchangeUrl("https://api.gateio.ws/api/v4/spot/tickers").isSuccess)
    }

    @Test
    fun contactSheetClient_blocksMappedIpv6UserInfoAndCustomPort() {
        assertTrue(ContactSheetClient.validateHttpsUrl("https://[::ffff:169.254.169.254]/").isFailure)
        assertTrue(ContactSheetClient.validateHttpsUrl("https://user:pass@script.google.com/macros/s/x/exec").isFailure)
        assertTrue(ContactSheetClient.validateHttpsUrl("https://script.google.com:8443/macros/s/x/exec").isFailure)
        assertTrue(ContactSheetClient.validateHttpsUrl("https://0x7f000001/hook").isFailure)
    }

    @Test
    fun addressChecksum_acceptsValidAndRejectsSingleCharTypo() {
        val knownMainnet = "NB3HYYXEBPMK3UI76BKQ7MCXK7B6YPGC3OZ3LZMD"
        assertTrue(NemCryptoEngine.isValidAddressChecksum(knownMainnet))

        val generated = NemCryptoEngine.generateNewWallet(NemNetwork.MAINNET)
        assertTrue(NemCryptoEngine.isValidAddressChecksum(generated.address))

        val flippedLast = if (generated.address.last() == 'A') 'B' else 'A'
        val typoAddress = generated.address.dropLast(1) + flippedLast
        assertFalse(NemCryptoEngine.isValidAddressChecksum(typoAddress))
    }

    @Test
    fun buildAndSignTransfer_rejectsInvalidRecipientChecksum() {
        val sender = NemCryptoEngine.generateNewWallet(NemNetwork.MAINNET)
        val recipient = NemCryptoEngine.generateNewWallet(NemNetwork.MAINNET)
        val badChar = if (recipient.address.last() == 'A') 'B' else 'A'
        val badRecipient = recipient.address.dropLast(1) + badChar

        val res = NemCryptoEngine.buildAndSignTransfer(
            privateKeyHex = sender.privateKeyHex,
            network = NemNetwork.MAINNET,
            recipientAddress = badRecipient,
            amountMicro = 1_000_000L,
            plainMessage = "test",
            feeMicro = 100_000L,
            nemTimestamp = 1_000L,
        )
        assertTrue(res.isFailure)
    }

    @Test
    fun verifySignedTransfer_rejectsTrailingGarbageBytes() {
        val sender = NemCryptoEngine.generateNewWallet(NemNetwork.MAINNET)
        val recipient = NemCryptoEngine.generateNewWallet(NemNetwork.MAINNET)
        val signed = NemCryptoEngine.buildAndSignTransfer(
            privateKeyHex = sender.privateKeyHex,
            network = NemNetwork.MAINNET,
            recipientAddress = recipient.address,
            amountMicro = 1_000_000L,
            plainMessage = "ok",
            feeMicro = 100_000L,
            nemTimestamp = 1_000L,
        ).getOrThrow()

        assertTrue(NemCryptoEngine.verifySignedTransfer(signed.dataHex, signed.signatureHex).isSuccess)
        assertTrue(NemCryptoEngine.verifySignedTransfer(signed.dataHex + "00", signed.signatureHex).isFailure)
    }

    @Test
    fun walletLockManager_rejectsShortSaltOrHash() {
        val hashed = WalletLockManager.hashSecret("S3curePass!")
        assertTrue(WalletLockManager.verifySecret("S3curePass!", hashed.hashBase64, hashed.saltBase64))
        assertFalse(WalletLockManager.verifySecret("WrongPass!", hashed.hashBase64, hashed.saltBase64))

        val shortSalt = Base64.getEncoder().encodeToString(ByteArray(8))
        val shortHash = Base64.getEncoder().encodeToString(ByteArray(16))
        assertFalse(WalletLockManager.verifySecret("S3curePass!", hashed.hashBase64, shortSalt))
        assertFalse(WalletLockManager.verifySecret("S3curePass!", shortHash, hashed.saltBase64))
    }

    @Test
    fun parseAndValidatePublicIp_acceptsValidAndRejectsInvalidPayloads() {
        val validJson = com.example.core.network.ExchangeTradingClient.parseAndValidatePublicIp("""{"ip":"203.0.113.42"}""")
        assertTrue(validJson == "203.0.113.42")
        val validPlain = com.example.core.network.ExchangeTradingClient.parseAndValidatePublicIp("198.51.100.7\n")
        assertTrue(validPlain == "198.51.100.7")
        val validV6 = com.example.core.network.ExchangeTradingClient.parseAndValidatePublicIp("""{"ip":"2001:db8::1"}""")
        assertTrue(validV6 == "2001:db8::1")

        assertTrue(com.example.core.network.ExchangeTradingClient.parseAndValidatePublicIp("""{"ip":"999.0.0.1"}""") == null)
        assertTrue(com.example.core.network.ExchangeTradingClient.parseAndValidatePublicIp("""{"ip":"01.02.03.04"}""") == null)
        assertTrue(com.example.core.network.ExchangeTradingClient.parseAndValidatePublicIp("<html>Error</html>") == null)
        assertTrue(com.example.core.network.ExchangeTradingClient.parseAndValidatePublicIp("   ") == null)
    }

    @Test
    fun isIpWhitelistError_detectsIllegalIpAndIgnoresOtherErrors() {
        val fn = com.example.core.network.ExchangeTradingClient.Companion::isIpWhitelistError
        assertTrue(fn("""Exchange HTTP 401: {"code":401,"message":"Illegal of IP"}"""))
        assertTrue(fn("""Exchange HTTP 401: {"code":401,"message":"Illegal IP"}"""))
        assertTrue(fn("""Exchange HTTP 401: {"code":400006,"message":"The IP address is not in the API whitelist"}"""))
        assertFalse(fn("""Exchange HTTP 401: {"code":401,"message":"Invalid signature"}"""))
        assertFalse(fn("""Exchange HTTP 400: {"code":400,"message":"Insufficient balance"}"""))
        assertFalse(fn(null))
    }

    @Test
    fun appUpdateChecker_validatesVersionAndGithubHttpsAllowlist() {
        val checker = com.example.core.network.AppUpdateChecker
        assertTrue(checker.isNewerVersion("v1.2.0", "1.1.0"))
        assertTrue(checker.isNewerVersion("v1.10.0", "1.2.0"))
        assertFalse(checker.isNewerVersion("v1.2.0", "1.2.0"))
        assertFalse(checker.isNewerVersion("v1.0.9", "1.2.0"))
        assertFalse(checker.isNewerVersion("invalid-tag", "1.2.0"))

        assertTrue(checker.validateGithubHttpsUrl("https://github.com/soeb168/xemvault-nem-wallet/releases/latest").isSuccess)
        assertTrue(checker.validateGithubHttpsUrl("https://objects.githubusercontent.com/some/path/XemVault-v1.2.0.apk").isSuccess)
        assertTrue(checker.validateGithubHttpsUrl("http://github.com/soeb168/xemvault-nem-wallet/releases").isFailure)
        assertTrue(checker.validateGithubHttpsUrl("https://github.com@evil.example/app.apk").isFailure)
        assertTrue(checker.validateGithubHttpsUrl("https://evil.example/XemVault-v1.2.0.apk").isFailure)
        assertTrue(checker.validateGithubHttpsUrl("https://github.com:8443/soeb168/xemvault-nem-wallet").isFailure)
    }
}
