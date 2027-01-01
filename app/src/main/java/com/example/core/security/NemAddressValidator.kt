package com.example.core.security

import java.math.BigDecimal
import java.math.RoundingMode
import java.net.URI
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class NemNetwork(val label: String, val addressPrefix: Char, val networkId: Int) {
    MAINNET("Mainnet", 'N', 104),
    TESTNET("Testnet", 'T', -104),
}

object NemAddressValidator {
    // NEM Genesis Epoch: 2015-03-29T00:06:25Z
    const val NEM_EPOCH_UNIX_SECONDS = 1427587585L
    const val MICRO_XEM_PER_XEM = 1_000_000L

    private val BASE32_REGEX = Regex("^[A-Z2-7]{40}$")
    private val HEX_64_REGEX = Regex("^[0-9a-fA-F]{64}$")
    private val HEX_EVEN_REGEX = Regex("^[0-9a-fA-F]+$")

    fun normalizeAddress(raw: String): String =
        raw.trim().uppercase(Locale.US).replace("-", "").replace(" ", "")

    fun isValidAddress(raw: String, expectedNetwork: NemNetwork? = null): Boolean {
        val clean = normalizeAddress(raw)
        if (!BASE32_REGEX.matches(clean)) return false
        val first = clean.first()
        return if (expectedNetwork != null) {
            first == expectedNetwork.addressPrefix
        } else {
            first == 'N' || first == 'T'
        }
    }

    fun detectNetwork(raw: String): NemNetwork? {
        val clean = normalizeAddress(raw)
        if (!BASE32_REGEX.matches(clean)) return null
        return when (clean.first()) {
            'N' -> NemNetwork.MAINNET
            'T' -> NemNetwork.TESTNET
            else -> null
        }
    }

    fun formatAddress(raw: String): String {
        val clean = normalizeAddress(raw)
        if (clean.length != 40) return raw.trim()
        return clean.chunked(6).joinToString("-")
    }

    fun shortenAddress(raw: String): String {
        val clean = normalizeAddress(raw)
        return if (clean.length >= 12) {
            "${clean.take(6)}…${clean.takeLast(4)}"
        } else {
            clean
        }
    }

    fun isValidPrivateKeyHex(raw: String): Boolean {
        val clean = raw.trim().removePrefix("0x").removePrefix("0X")
        return HEX_64_REGEX.matches(clean)
    }

    fun isValidHexPayload(raw: String): Boolean {
        val clean = raw.trim().removePrefix("0x").removePrefix("0X")
        return clean.isNotEmpty() && clean.length % 2 == 0 && HEX_EVEN_REGEX.matches(clean)
    }

    /**
     * Validates and normalizes a custom NEM NIS1 node base URL.
     * Allows only http/https schemes and rejects whitespace or invalid ports.
     */
    fun validateNodeUrl(raw: String): Result<String> = runCatching {
        val trimmed = raw.trim()
        require(trimmed.isNotEmpty()) { "URL node tidak boleh kosong" }
        require(trimmed.length <= 512) { "URL node terlalu panjang" }
        require(!trimmed.any { it.isWhitespace() || it.isISOControl() }) {
            "URL node tidak boleh mengandung spasi atau karakter kontrol"
        }
        require(!trimmed.startsWith("javascript:", ignoreCase = true) && !trimmed.startsWith("data:", ignoreCase = true)) {
            "Skema URL tidak diizinkan"
        }
        val hasExplicitScheme = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://").containsMatchIn(trimmed)
        if (hasExplicitScheme) {
            require(trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
                "Hanya protokol http:// atau https:// yang didukung"
            }
        }
        val withScheme = if (hasExplicitScheme) trimmed else "https://$trimmed"
        val uri = URI(withScheme)
        val scheme = uri.scheme?.lowercase(Locale.US)
        require(scheme == "http" || scheme == "https") {
            "Hanya protokol http:// atau https:// yang didukung"
        }
        val host = uri.host
        require(!host.isNullOrBlank()) { "Hostname node tidak valid" }
        require(uri.rawUserInfo == null) { "URL node tidak boleh mengandung kredensial user:pass@" }
        require(!isBlockedHost(host)) {
            "Alamat jaringan internal atau loopback tidak diizinkan"
        }
        val port = uri.port
        if (port != -1) {
            require(port in 1..65535) { "Port node harus antara 1–65535" }
        }
        val path = uri.rawPath?.trimEnd('/').orEmpty()
        val portPart = if (port != -1) ":$port" else ""
        "$scheme://$host$portPart$path"
    }

    /**
     * Validates that a URL strictly points to the trusted NEMSCAN explorer source
     * (https://nemscan.io/) over HTTPS with no credentials, custom port, or path traversal.
     */
    fun validateNemScanUrl(raw: String): Result<String> = runCatching {
        val trimmed = raw.trim()
        require(trimmed.isNotEmpty() && trimmed.length <= 512) { "URL nemscan.io tidak valid" }
        require(!trimmed.any { it.isWhitespace() || it.isISOControl() }) {
            "URL nemscan.io tidak boleh mengandung spasi atau karakter kontrol"
        }
        val uri = URI(trimmed)
        require(uri.scheme?.equals("https", ignoreCase = true) == true) {
            "Sumber nemscan.io wajib menggunakan HTTPS"
        }
        require(uri.rawUserInfo == null) { "URL nemscan.io tidak boleh mengandung kredensial" }
        require(uri.port == -1 || uri.port == 443) { "Port nemscan.io wajib 443 (HTTPS)" }
        val host = uri.host?.lowercase(Locale.US).orEmpty()
        require(host == "nemscan.io" || host == "www.nemscan.io") {
            "Host bukan sumber resmi nemscan.io"
        }
        val rawPath = uri.rawPath.orEmpty()
        require(!rawPath.contains("..")) {
            "Path sumber nemscan.io tidak valid"
        }
        trimmed
    }

    /**
     * Validates external resource/community URLs opened in the system browser.
     * Enforces HTTPS, standard port 443, no embedded credentials, no path traversal,
     * and an exact host allowlist.
     */
    fun validateTrustedExternalUrl(raw: String, allowedHosts: Set<String>): Result<String> = runCatching {
        val trimmed = raw.trim()
        require(trimmed.isNotEmpty() && trimmed.length <= 512) { "URL tidak valid" }
        require(!trimmed.any { it.isWhitespace() || it.isISOControl() }) {
            "URL tidak boleh mengandung spasi atau karakter kontrol"
        }
        val uri = URI(trimmed)
        require(uri.scheme?.equals("https", ignoreCase = true) == true) {
            "Tautan eksternal wajib menggunakan HTTPS"
        }
        require(uri.rawUserInfo == null) { "URL tidak boleh mengandung kredensial" }
        require(uri.port == -1 || uri.port == 443) { "Port tautan wajib 443 (HTTPS)" }
        val host = uri.host?.lowercase(Locale.US).orEmpty()
        val normalizedAllow = allowedHosts.map { it.lowercase(Locale.US) }.toSet()
        require(host in normalizedAllow) { "Domain tautan tidak berada dalam daftar resmi" }
        require(!uri.rawPath.orEmpty().contains("..")) { "Path URL tidak valid" }
        trimmed
    }

    /**
     * Blocks loopback, link-local, metadata, private LAN, IPv6-mapped IPv4,
     * and non-canonical decimal/hex/octal IPv4 hostnames.
     */
    fun isBlockedHost(rawHost: String): Boolean {
        val lowerHost = rawHost.trim().lowercase(Locale.US).trim('[', ']').trimEnd('.')
        if (lowerHost.isEmpty()) return true
        if (
            lowerHost == "localhost" ||
            lowerHost == "metadata.google.internal" ||
            lowerHost == "169.254.169.254" ||
            lowerHost == "0.0.0.0" ||
            lowerHost == "::" ||
            lowerHost == "::1" ||
            lowerHost.endsWith(".local") ||
            lowerHost.endsWith(".internal")
        ) {
            return true
        }
        // IPv6 literals (loopback expanded, link-local fe80::/10, ULA fc00::/7, IPv4-mapped ::ffff:a.b.c.d)
        if (lowerHost.contains(':')) {
            val mappedIpv4 = Regex("^::ffff:(\\d+\\.\\d+\\.\\d+\\.\\d+)$").find(lowerHost)?.groupValues?.get(1)
            if (mappedIpv4 != null) return isPrivateOrLoopbackIpv4(mappedIpv4)
            if (lowerHost.startsWith("::ffff:")) return true
            if (lowerHost.startsWith("fe8") || lowerHost.startsWith("fe9") || lowerHost.startsWith("fea") || lowerHost.startsWith("feb")) return true
            if (lowerHost.startsWith("fc") || lowerHost.startsWith("fd")) return true
            if (lowerHost.replace(":", "").all { it == '0' } || lowerHost.matches(Regex("^0+(:0+)*:0*1$"))) return true
            return false
        }
        // Reject integer/hex/octal shorthand IPv4 encodings (e.g., 2130706433, 0x7f000001)
        if (lowerHost.startsWith("0x") || lowerHost.all { it.isDigit() }) return true
        if (isPrivateOrLoopbackIpv4(lowerHost)) return true
        return false
    }

    private fun isPrivateOrLoopbackIpv4(host: String): Boolean {
        val parts = host.split('.')
        // Block shorthand numeric IPv4 (e.g., 127.1, 127.0.1)
        if (parts.size in 1..3 && parts.all { p -> p.isNotEmpty() && (p.all { it.isDigit() } || p.startsWith("0x", true)) }) {
            return true
        }
        if (parts.size != 4) return false
        // Flag octal-prefixed segments (e.g., 0177.0.0.1) as unsafe
        if (parts.any { it.length > 1 && it.startsWith("0") }) return true
        val octets = parts.map { it.toIntOrNull() ?: return false }
        if (octets.any { it !in 0..255 }) return false
        val (a, b) = octets[0] to octets[1]
        return a == 127 ||
            a == 10 ||
            (a == 100 && b in 64..127) ||
            (a == 169 && b == 254) ||
            (a == 192 && b == 168) ||
            (a == 172 && b in 16..31) ||
            a == 0
    }

    private val ALLOWED_EXCHANGE_HOSTS = setOf("api.poloniex.com", "api.gateio.ws")

    fun validateExchangeUrl(rawUrl: String): Result<String> = runCatching {
        val trimmed = rawUrl.trim()
        require(!trimmed.any { it.isWhitespace() || it.isISOControl() }) {
            "URL exchange tidak valid"
        }
        val uri = URI(trimmed)
        require(uri.scheme?.equals("https", ignoreCase = true) == true) {
            "API exchange wajib menggunakan HTTPS"
        }
        require(uri.rawUserInfo == null) {
            "URL exchange tidak boleh mengandung kredensial user:pass@"
        }
        require(uri.port == -1 || uri.port == 443) {
            "Port API exchange harus 443 (HTTPS standar)"
        }
        val host = uri.host?.lowercase(Locale.US)
        require(host != null && host in ALLOWED_EXCHANGE_HOSTS) {
            "Host exchange tidak termasuk allowlist resmi"
        }
        trimmed
    }

    fun isSecureHttps(url: String): Boolean = url.trim().startsWith("https://", ignoreCase = true)

    fun parseXemToMicro(raw: String): Long? {
        val cleaned = raw.trim().replace(",", "")
        if (cleaned.isEmpty()) return null
        return runCatching {
            val bd = BigDecimal(cleaned)
            if (bd <= BigDecimal.ZERO) return null
            if (bd > BigDecimal("9000000000")) return null
            bd.multiply(BigDecimal(MICRO_XEM_PER_XEM))
                .setScale(0, RoundingMode.UNNECESSARY)
                .longValueExact()
        }.getOrNull()
    }

    /**
     * Exact NEM NIS1 minimum transfer fee in micro-XEM:
     * - Amount fee: 0.05 XEM per 10,000 XEM transferred, min 0.05 XEM, max 1.25 XEM.
     * - Message fee: 0.05 XEM per 32 bytes (when message is non-empty).
     */
    fun calculateNis1FeeMicro(amountMicro: Long, plainMessage: String): Long {
        val amountXem = amountMicro / MICRO_XEM_PER_XEM
        val buckets = (amountXem / 10_000L).coerceIn(1L, 25L)
        val amountFeeMicro = buckets * 50_000L
        val msgBytes = plainMessage.toByteArray(Charsets.UTF_8).size
        val messageFeeMicro = if (msgBytes == 0) {
            0L
        } else {
            ((msgBytes / 32L) + 1L) * 50_000L
        }
        return amountFeeMicro + messageFeeMicro
    }

    /**
     * Computes the transparent wallet operator service fee in micro-XEM using
     * exact BigDecimal arithmetic with safe min/max clamping.
     */
    fun calculateServiceFeeMicro(
        amountMicro: Long,
        enabled: Boolean,
        mode: String, // "PERCENT" or "FIXED"
        percentValue: Double,
        fixedMicro: Long,
        minMicro: Long,
        maxMicro: Long,
    ): Long {
        if (!enabled || amountMicro <= 0L) return 0L
        val rawFee = if (mode == "FIXED") {
            fixedMicro.coerceAtLeast(0L)
        } else {
            val safePct = percentValue.coerceIn(0.0, 10.0)
            BigDecimal.valueOf(amountMicro)
                .multiply(BigDecimal.valueOf(safePct))
                .divide(BigDecimal.valueOf(100L), 0, RoundingMode.HALF_UP)
                .toLong()
        }
        val safeMin = minMicro.coerceAtLeast(0L)
        val safeMax = maxMicro.coerceAtLeast(safeMin)
        return rawFee.coerceIn(safeMin, safeMax)
    }

    fun formatMicroXem(micro: Long, maxDecimals: Int = 4, showUnit: Boolean = false): String {
        val bd = BigDecimal.valueOf(micro)
            .divide(BigDecimal.valueOf(MICRO_XEM_PER_XEM), 6, RoundingMode.HALF_UP)
        val pattern = buildString {
            append("#,##0")
            if (maxDecimals > 0) {
                append('.')
                repeat(maxDecimals.coerceAtMost(6)) { append('#') }
            }
        }
        val symbols = DecimalFormatSymbols(Locale.US)
        val formatted = DecimalFormat(pattern, symbols).format(bd)
        return if (showUnit) "$formatted XEM" else formatted
    }

    fun formatNemTimestamp(nemSeconds: Long): String {
        val unixMs = (NEM_EPOCH_UNIX_SECONDS + nemSeconds) * 1000L
        val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID"))
        sdf.timeZone = TimeZone.getDefault()
        return sdf.format(Date(unixMs))
    }

    fun formatUnixMs(unixMs: Long): String {
        if (unixMs <= 0L) return "Belum pernah"
        val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        return sdf.format(Date(unixMs))
    }

    fun formatImportance(importance: Double): String {
        return String.format(Locale.US, "%.4f%%", importance * 100.0)
    }

    fun stringToHex(text: String): String {
        val bytes = text.toByteArray(Charsets.UTF_8)
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            sb.append(String.format(Locale.US, "%02x", b))
        }
        return sb.toString()
    }

    fun decodeNemPlainMessage(hexPayload: String?): String {
        if (hexPayload.isNullOrBlank()) return ""
        val clean = hexPayload.trim()
        if (clean.length % 2 != 0 || !HEX_EVEN_REGEX.matches(clean)) return ""
        return runCatching {
            val bytes = ByteArray(clean.length / 2) { i ->
                clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
            String(bytes, Charsets.UTF_8).replace(Regex("[\\p{Cntrl}]"), " ").trim()
        }.getOrDefault("")
    }
}
