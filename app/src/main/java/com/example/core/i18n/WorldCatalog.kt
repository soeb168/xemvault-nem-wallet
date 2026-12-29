package com.example.core.i18n

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Currency
import java.util.Locale

data class WorldLanguage(
    val code: String,
    val nativeName: String,
    val englishName: String,
    val region: String,
    val isRtl: Boolean = false,
)

data class WorldCurrency(
    val code: String,
    val name: String,
    val symbol: String,
    val decimals: Int = 2,
)

object WorldCatalog {
    val languages: List<WorldLanguage> = listOf(
        WorldLanguage("id", "Bahasa Indonesia", "Indonesian", "Asia Tenggara"),
        WorldLanguage("en", "English", "English", "Global"),
        WorldLanguage("ms", "Bahasa Melayu", "Malay", "Asia Tenggara"),
        WorldLanguage("zh", "中文 (简体)", "Chinese (Simplified)", "Asia Timur"),
        WorldLanguage("zh-TW", "中文 (繁體)", "Chinese (Traditional)", "Asia Timur"),
        WorldLanguage("ja", "日本語", "Japanese", "Asia Timur"),
        WorldLanguage("ko", "한국어", "Korean", "Asia Timur"),
        WorldLanguage("ar", "العربية", "Arabic", "Timur Tengah", isRtl = true),
        WorldLanguage("he", "עברית", "Hebrew", "Timur Tengah", isRtl = true),
        WorldLanguage("fa", "فارسی", "Persian", "Timur Tengah", isRtl = true),
        WorldLanguage("ur", "اردو", "Urdu", "Asia Selatan", isRtl = true),
        WorldLanguage("hi", "हिन्दी", "Hindi", "Asia Selatan"),
        WorldLanguage("bn", "বাংলা", "Bengali", "Asia Selatan"),
        WorldLanguage("ta", "தமிழ்", "Tamil", "Asia Selatan"),
        WorldLanguage("te", "తెలుగు", "Telugu", "Asia Selatan"),
        WorldLanguage("mr", "मराठी", "Marathi", "Asia Selatan"),
        WorldLanguage("gu", "ગુજરાતી", "Gujarati", "Asia Selatan"),
        WorldLanguage("pa", "ਪੰਜਾਬੀ", "Punjabi", "Asia Selatan"),
        WorldLanguage("th", "ไทย", "Thai", "Asia Tenggara"),
        WorldLanguage("vi", "Tiếng Việt", "Vietnamese", "Asia Tenggara"),
        WorldLanguage("fil", "Filipino / Tagalog", "Filipino", "Asia Tenggara"),
        WorldLanguage("my", "မြန်မာ", "Burmese", "Asia Tenggara"),
        WorldLanguage("km", "ខ្មែរ", "Khmer", "Asia Tenggara"),
        WorldLanguage("lo", "ລາວ", "Lao", "Asia Tenggara"),
        WorldLanguage("es", "Español", "Spanish", "Eropa & Amerika"),
        WorldLanguage("pt", "Português", "Portuguese", "Eropa & Amerika"),
        WorldLanguage("pt-BR", "Português (Brasil)", "Portuguese (Brazil)", "Amerika"),
        WorldLanguage("fr", "Français", "French", "Eropa & Afrika"),
        WorldLanguage("de", "Deutsch", "German", "Eropa"),
        WorldLanguage("it", "Italiano", "Italian", "Eropa"),
        WorldLanguage("nl", "Nederlands", "Dutch", "Eropa"),
        WorldLanguage("ru", "Русский", "Russian", "Eropa & Asia"),
        WorldLanguage("uk", "Українська", "Ukrainian", "Eropa"),
        WorldLanguage("pl", "Polski", "Polish", "Eropa"),
        WorldLanguage("tr", "Türkçe", "Turkish", "Eropa & Asia"),
        WorldLanguage("sv", "Svenska", "Swedish", "Eropa Utara"),
        WorldLanguage("no", "Norsk", "Norwegian", "Eropa Utara"),
        WorldLanguage("da", "Dansk", "Danish", "Eropa Utara"),
        WorldLanguage("fi", "Suomi", "Finnish", "Eropa Utara"),
        WorldLanguage("cs", "Čeština", "Czech", "Eropa"),
        WorldLanguage("sk", "Slovenčina", "Slovak", "Eropa"),
        WorldLanguage("hu", "Magyar", "Hungarian", "Eropa"),
        WorldLanguage("ro", "Română", "Romanian", "Eropa"),
        WorldLanguage("bg", "Български", "Bulgarian", "Eropa"),
        WorldLanguage("hr", "Hrvatski", "Croatian", "Eropa"),
        WorldLanguage("sr", "Српски", "Serbian", "Eropa"),
        WorldLanguage("el", "Ελληνικά", "Greek", "Eropa"),
        WorldLanguage("ca", "Català", "Catalan", "Eropa"),
        WorldLanguage("lt", "Lietuvių", "Lithuanian", "Eropa"),
        WorldLanguage("lv", "Latviešu", "Latvian", "Eropa"),
        WorldLanguage("et", "Eesti", "Estonian", "Eropa"),
        WorldLanguage("is", "Íslenska", "Icelandic", "Eropa Utara"),
        WorldLanguage("sw", "Kiswahili", "Swahili", "Afrika"),
        WorldLanguage("am", "አማርኛ", "Amharic", "Afrika"),
        WorldLanguage("ha", "Hausa", "Hausa", "Afrika"),
        WorldLanguage("yo", "Yorùbá", "Yoruba", "Afrika"),
        WorldLanguage("af", "Afrikaans", "Afrikaans", "Afrika"),
        WorldLanguage("kk", "Қазақ тілі", "Kazakh", "Asia Tengah"),
        WorldLanguage("uz", "Oʻzbek", "Uzbek", "Asia Tengah"),
        WorldLanguage("az", "Azərbaycan", "Azerbaijani", "Asia Barat"),
        WorldLanguage("ka", "ქართული", "Georgian", "Kaukasus"),
        WorldLanguage("hy", "Հայերեն", "Armenian", "Kaukasus"),
        WorldLanguage("mn", "Монгол", "Mongolian", "Asia Timur"),
        WorldLanguage("ne", "नेपाली", "Nepali", "Asia Selatan"),
        WorldLanguage("si", "සිංහල", "Sinhala", "Asia Selatan"),
    )

    private val priorityCurrencyCodes = listOf(
        "IDR", "USD", "EUR", "JPY", "GBP", "SGD", "MYR", "CNY", "KRW", "THB",
        "PHP", "VND", "AUD", "CAD", "CHF", "HKD", "TWD", "INR", "AED", "SAR",
        "TRY", "BRL", "MXN", "RUB", "ZAR", "NZD", "PLN", "SEK", "NOK", "DKK",
    )

    private val zeroDecimalCurrencies = setOf(
        "IDR", "JPY", "KRW", "VND", "CLP", "ISK", "PYG", "UGX", "RWF", "BIF", "DJF", "GNF", "KMF", "XAF", "XOF", "XPF",
    )

    private val currencySymbolsOverride = mapOf(
        "IDR" to "Rp",
        "USD" to "$",
        "EUR" to "€",
        "GBP" to "£",
        "JPY" to "¥",
        "CNY" to "¥",
        "KRW" to "₩",
        "SGD" to "S$",
        "MYR" to "RM",
        "THB" to "฿",
        "PHP" to "₱",
        "VND" to "₫",
        "INR" to "₹",
        "TRY" to "₺",
        "RUB" to "₽",
        "BRL" to "R$",
        "AUD" to "A$",
        "CAD" to "C$",
        "HKD" to "HK$",
        "TWD" to "NT$",
        "NZD" to "NZ$",
        "CHF" to "CHF",
        "AED" to "د.إ",
        "SAR" to "﷼",
    )

    /**
     * Maps the device's system Locale to the best matching supported language code.
     * Falls back to "en" if the device language is not in the catalog.
     */
    fun resolveDeviceLanguageCode(locale: Locale = Locale.getDefault()): String {
        val rawLang = locale.language.lowercase(Locale.US).let {
            when (it) {
                "in" -> "id" // legacy Java code for Indonesian
                "iw" -> "he" // legacy Java code for Hebrew
                "ji" -> "yi" // legacy Java code for Yiddish
                else -> it
            }
        }
        val country = locale.country.uppercase(Locale.US)
        val script = locale.script
        val candidateTag = when {
            rawLang == "zh" && (script.equals("Hant", true) || country in setOf("TW", "HK", "MO")) -> "zh-TW"
            rawLang == "pt" && country == "BR" -> "pt-BR"
            country.isNotBlank() -> "$rawLang-$country"
            else -> rawLang
        }
        val exactMatch = languages.firstOrNull { it.code.equals(candidateTag, ignoreCase = true) }
        if (exactMatch != null) return exactMatch.code
        val baseMatch = languages.firstOrNull { it.code.equals(rawLang, ignoreCase = true) }
        return baseMatch?.code ?: "en"
    }

    fun findLanguage(code: String): WorldLanguage {
        val effective = if (code.isBlank() || code.equals("SYSTEM", ignoreCase = true)) {
            resolveDeviceLanguageCode()
        } else {
            code
        }
        return languages.firstOrNull { it.code.equals(effective, ignoreCase = true) }
            ?: languages.firstOrNull { it.code.equals("en", ignoreCase = true) }
            ?: languages.first()
    }

    /**
     * Builds the full list of ISO 4217 world currencies, prioritizing popular currencies
     * first and merging any extra codes returned by live exchange-rate APIs.
     */
    fun getAllCurrencies(extraCodes: Collection<String> = emptyList()): List<WorldCurrency> {
        val jvmCodes = runCatching {
            Currency.getAvailableCurrencies()
                .map { it.currencyCode }
                .filter { it.length == 3 && !it.startsWith("X") || it in setOf("XAF", "XOF", "XPF", "XAU", "XAG") }
        }.getOrDefault(priorityCurrencyCodes)

        val merged = linkedSetOf<String>()
        merged.addAll(priorityCurrencyCodes)
        merged.addAll(extraCodes.map { it.uppercase(Locale.US) }.filter { it.length == 3 })
        merged.addAll(jvmCodes.sorted())

        return merged.map { code -> buildCurrency(code) }
    }

    fun buildCurrency(code: String): WorldCurrency {
        val upper = code.uppercase(Locale.US)
        val jvmCurrency = runCatching { Currency.getInstance(upper) }.getOrNull()
        val displayName = runCatching { jvmCurrency?.getDisplayName(Locale.US) }.getOrNull().orEmpty().ifBlank { upper }
        val symbol = currencySymbolsOverride[upper]
            ?: runCatching { jvmCurrency?.getSymbol(Locale.US) }.getOrNull().orEmpty().ifBlank { upper }
        val decimals = if (upper in zeroDecimalCurrencies) 0 else 2
        return WorldCurrency(code = upper, name = displayName, symbol = symbol, decimals = decimals)
    }

    fun formatFiatAmount(amount: Double, currencyCode: String, isUnitPrice: Boolean = false): String {
        val meta = buildCurrency(currencyCode)
        val symbols = DecimalFormatSymbols(Locale.US)
        val pattern = when {
            isUnitPrice && amount > 0 && amount < 0.01 -> "#,##0.######"
            isUnitPrice && amount > 0 && amount < 1.0 -> "#,##0.####"
            meta.decimals == 0 -> "#,##0"
            else -> "#,##0.00"
        }
        val formatted = DecimalFormat(pattern, symbols).format(amount)
        return if (meta.symbol.length <= 3 && !meta.symbol.all { it.isLetter() }) {
            "${meta.symbol}$formatted"
        } else {
            "${meta.symbol} $formatted"
        }
    }
}
