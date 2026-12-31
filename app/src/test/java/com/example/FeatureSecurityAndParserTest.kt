package com.example

import com.example.core.network.NemScanNodeFetcher
import com.example.core.security.NemCryptoEngine
import com.example.core.security.NemNetwork
import com.example.core.security.NemQrParser
import com.example.core.security.ParsedNemQr
import com.example.core.security.SupportDonationConfig
import com.example.core.security.WalletLockManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class FeatureSecurityAndParserTest {

    @Test
    fun donationAddresses_matchExactUserProvidedValues() {
        assertEquals(
            "0x8510d3bec1323fa223c3b5274cafde148b0ac166",
            SupportDonationConfig.USDT_BEP20_ADDRESS,
        )
        assertEquals(
            "NB3HYYXEBPMK3UI76BKQ7MCXK7B6YPGC3OZ3LZMD",
            SupportDonationConfig.XEM_MAINNET_ADDRESS,
        )
    }

    @Test
    fun walletLockManager_passwordHashAndVerify_usesUniqueSaltAndRejectsWrongSecret() {
        assertTrue(WalletLockManager.validatePasswordStrength("12345").isFailure)
        assertTrue(WalletLockManager.validatePasswordStrength("      ").isFailure)
        assertTrue(WalletLockManager.validatePasswordStrength("xemvault2026").isSuccess)

        val first = WalletLockManager.hashSecret("xemvault2026")
        val second = WalletLockManager.hashSecret("xemvault2026")
        assertNotEquals(first.saltBase64, second.saltBase64)
        assertNotEquals(first.hashBase64, second.hashBase64)

        assertTrue(WalletLockManager.verifySecret("xemvault2026", first.hashBase64, first.saltBase64))
        assertFalse(WalletLockManager.verifySecret("wrongpass", first.hashBase64, first.saltBase64))
        assertFalse(WalletLockManager.verifySecret("", first.hashBase64, first.saltBase64))
    }

    @Test
    fun walletLockManager_patternValidationAndVerification() {
        assertTrue(WalletLockManager.validatePattern(listOf(0, 1, 2)).isFailure)
        assertTrue(WalletLockManager.validatePattern(listOf(0, 1, 1, 2)).isFailure)
        assertTrue(WalletLockManager.validatePattern(listOf(0, 1, 4, 9)).isFailure)

        val valid = WalletLockManager.validatePattern(listOf(0, 1, 4, 7)).getOrThrow()
        val hashed = WalletLockManager.hashSecret(valid)
        assertTrue(WalletLockManager.verifySecret(WalletLockManager.encodePattern(listOf(0, 1, 4, 7)), hashed.hashBase64, hashed.saltBase64))
        assertFalse(WalletLockManager.verifySecret(WalletLockManager.encodePattern(listOf(0, 1, 4, 8)), hashed.hashBase64, hashed.saltBase64))
    }

    @Test
    fun nemScanNodeFetcher_extractNodesFromText_allowsValidHttpHttpsAndBlocksUnsafeUrls() {
        val fetcher = NemScanNodeFetcher()
        val sample = """
            {"nodes":[
              "https://alice2.nem.ninja:7891",
              "http://hugealice.nem.ninja:7890",
              "file:///etc/passwd:7890",
              "javascript:alert(1)",
              "http://169.254.169.254:7890/latest/meta-data",
              "http://127.0.0.1:7890"
            ]}
        """.trimIndent()
        val nodes = fetcher.extractNodesFromText(sample, network = "MAINNET")
        val urls = nodes.map { it.url }.toSet()
        assertTrue(urls.contains("https://alice2.nem.ninja:7891"))
        assertTrue(urls.contains("http://hugealice.nem.ninja:7890"))
        assertFalse(urls.any { it.startsWith("file:") || it.contains("169.254.169.254") || it.contains("127.0.0.1") })
    }

    @Test
    fun nemScanNodeFetcher_extractNodesFromPeerListJson_filtersMainnetAndAddsHttpsSibling() {
        val fetcher = NemScanNodeFetcher()
        val peerJson = """
            {
              "data": [
                {
                  "metaData": { "networkId": 104, "application": "NIS" },
                  "endpoint": { "protocol": "http", "host": "bigalice3.nem.ninja", "port": 7890 },
                  "identity": { "name": "BigAlice3" }
                },
                {
                  "metaData": { "networkId": -104 },
                  "endpoint": { "protocol": "http", "host": "hugetestalice.nem.ninja", "port": 7890 },
                  "identity": { "name": "TestAlice" }
                },
                {
                  "metaData": { "networkId": 104 },
                  "endpoint": { "protocol": "http", "host": "localhost", "port": 7890 },
                  "identity": { "name": "Local" }
                }
              ]
            }
        """.trimIndent()
        val nodes = fetcher.extractNodesFromPeerListJson(peerJson, network = "MAINNET")
        val urls = nodes.map { it.url }.toSet()
        assertTrue(urls.contains("https://bigalice3.nem.ninja:7891"))
        assertTrue(urls.contains("http://bigalice3.nem.ninja:7890"))
        assertFalse(urls.any { it.contains("hugetestalice") })
        assertFalse(urls.any { it.contains("localhost") })
    }

    @Test
    fun nemScanNodeFetcher_extractNodesFromNodeWatchJson_prefersTipHeightAndDomainTls() {
        val fetcher = NemScanNodeFetcher()
        val json = """
            [
              { "name": "Lagging", "endpoint": "http://slow.example.org:7890", "height": 5000000 },
              { "name": "Arasio", "endpoint": "http://arasio.tsvr.net:7890", "height": 5931506 },
              { "name": "Alpaquita", "endpoint": "http://75.119.142.41:7890", "height": 5931506 },
              { "name": "Unsafe", "endpoint": "http://127.0.0.1:7890", "height": 5931506 }
            ]
        """.trimIndent()
        val nodes = fetcher.extractNodesFromNodeWatchJson(json, network = "MAINNET")
        val urls = nodes.map { it.url }
        assertEquals("https://arasio.tsvr.net:7891", urls.first())
        assertTrue(urls.contains("http://arasio.tsvr.net:7890"))
        assertTrue(urls.contains("http://75.119.142.41:7890"))
        // Should not fabricate HTTPS:7891 for raw IPv4 hosts
        assertFalse(urls.contains("https://75.119.142.41:7891"))
        assertFalse(urls.any { it.contains("127.0.0.1") })
    }

    @Test
    fun nemQrParser_handlesHyphenatedAddressAndAlternateKeys() {
        val hyphenated = "NB3HYY-XEBPMK-3UI76B-KQ7MCX-K7B6YP-GC3OZ3-LZMD"
        val parsedPlain = NemQrParser.parse(hyphenated)
        assertTrue(parsedPlain is ParsedNemQr.AddressOnly)
        assertEquals("NB3HYYXEBPMK3UI76BKQ7MCXK7B6YPGC3OZ3LZMD", (parsedPlain as ParsedNemQr.AddressOnly).address)
        assertEquals(NemNetwork.MAINNET, parsedPlain.network)

        val invoiceJson = """{"v":2,"type":2,"data":{"address":"NB3HYY-XEBPMK-3UI76B-KQ7MCX-K7B6YP-GC3OZ3-LZMD","label":"Support"}}"""
        val parsedInvoice = NemQrParser.parse(invoiceJson)
        assertTrue(parsedInvoice is ParsedNemQr.AddressOnly)
        assertEquals("Support", (parsedInvoice as ParsedNemQr.AddressOnly).label)

        val testnetType3 = """{"v":2,"type":3,"network_id":-104,"data":{"name":"TestPC","enc_priv":"abcd1234","salt":"00112233445566778899aabbccddeeff"}}"""
        val parsedEnc = NemQrParser.parse(testnetType3)
        assertTrue(parsedEnc is ParsedNemQr.EncryptedPcWallet)
        assertEquals(NemNetwork.TESTNET, (parsedEnc as ParsedNemQr.EncryptedPcWallet).suggestedNetwork)
        assertEquals("abcd1234", parsedEnc.encryptedPrivKeyHex)
    }

    @Test
    fun nemQrParser_parsesInvoiceAmountAndSanitizesMessage() {
        val invoice = """{"v":2,"type":2,"data":{"addr":"NB3HYYXEBPMK3UI76BKQ7MCXK7B6YPGC3OZ3LZMD","name":"Toko NEM","amount":2500000,"msg":"Bayar\u0007 kopi"}}"""
        val parsed = NemQrParser.parse(invoice)
        assertTrue(parsed is ParsedNemQr.AddressOnly)
        val addr = parsed as ParsedNemQr.AddressOnly
        assertEquals("NB3HYYXEBPMK3UI76BKQ7MCXK7B6YPGC3OZ3LZMD", addr.address)
        assertEquals("Toko NEM", addr.label)
        assertEquals(2_500_000L, addr.amountMicro)
        assertEquals("Bayar kopi", addr.message)
    }

    @Test
    fun nemScanNodeFetcher_extractNodesFromScanXemVaultJson_supportsWrappedSchemasAndFiltersUnsafe() {
        val fetcher = NemScanNodeFetcher()
        val wrapped = """
            {
              "nodes": [
                "https://alice2.nem.ninja:7891",
                "http://127.1:7890",
                { "host": "bigalice3.nem.ninja", "port": 7890, "protocol": "http", "name": "BigAlice3", "network": "MAINNET" },
                { "url": "http://169.254.169.254:7890", "name": "Meta" },
                { "endpoint": "https://hugetestalice.nem.ninja:7891", "network": "TESTNET" }
              ]
            }
        """.trimIndent()
        val nodes = fetcher.extractNodesFromScanXemVaultJson(wrapped, network = "MAINNET")
        val urls = nodes.map { it.url }.toSet()
        assertTrue(urls.contains("https://alice2.nem.ninja:7891"))
        assertTrue(urls.contains("http://bigalice3.nem.ninja:7890"))
        assertFalse(urls.any { it.contains("127.1") || it.contains("169.254.169.254") || it.contains("hugetestalice") })
        assertTrue(nodes.all { it.source == NemScanNodeFetcher.SOURCE_LABEL })
    }

    @Test
    fun nemQrParser_decryptsNanoWalletAesCbc_keccak256AndSha256_hexAndBase64() {
        val privateKeyHex = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
        val password = "pc-wallet-secret"
        val iv = ByteArray(16) { (it + 1).toByte() }
        val saltHex = iv.joinToString("") { "%02x".format(it) }

        // Variant 1: Keccak-256 x 20 (standard nem-sdk) encoded as hex with iv prepended
        var keccakKey = password.toByteArray(Charsets.UTF_8)
        repeat(20) { keccakKey = NemCryptoEngine.keccak256(keccakKey) }
        val cipher1 = Cipher.getInstance("AES/CBC/PKCS5Padding").apply {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(keccakKey, "AES"), IvParameterSpec(iv))
        }
        val ct1 = cipher1.doFinal(privateKeyHex.toByteArray(Charsets.UTF_8))
        val payloadHex = (iv + ct1).joinToString("") { "%02x".format(it) }
        val decrypted1 = NemQrParser.decryptNanoWalletQr(payloadHex, saltHex, password).getOrThrow()
        assertEquals(privateKeyHex, decrypted1)

        // Variant 2: SHA-256 x 20 encoded as Base64
        var shaKey = password.toByteArray(Charsets.UTF_8)
        val sha256 = MessageDigest.getInstance("SHA-256")
        repeat(20) { shaKey = sha256.digest(shaKey) }
        val cipher2 = Cipher.getInstance("AES/CBC/PKCS5Padding").apply {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(shaKey, "AES"), IvParameterSpec(iv))
        }
        val ct2 = cipher2.doFinal(privateKeyHex.toByteArray(Charsets.UTF_8))
        val payloadB64 = Base64.getEncoder().encodeToString(ct2)
        val decrypted2 = NemQrParser.decryptNanoWalletQr(payloadB64, saltHex, password).getOrThrow()
        assertEquals(privateKeyHex, decrypted2)
    }
}
