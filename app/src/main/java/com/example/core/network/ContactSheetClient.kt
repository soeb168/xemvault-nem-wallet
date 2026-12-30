package com.example.core.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

sealed interface ContactSubmitResult {
    data class SentToWebhook(val statusCode: Int, val serverMessage: String) : ContactSubmitResult
    data class BrowserLinkOnly(val url: String, val reason: String) : ContactSubmitResult
}

/**
 * Sends user-submitted Contact Us messages to a configured Google Apps Script Web App URL
 * backed by the owner's Google Sheet.
 *
 * Direct `docs.google.com/spreadsheets` or `docs.google.com/forms` browser links cannot
 * accept unauthenticated JSON POSTs from mobile apps directly; those return
 * [ContactSubmitResult.BrowserLinkOnly] so the UI can copy the message and open the link.
 */
class ContactSheetClient {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(8_000, TimeUnit.MILLISECONDS)
        .readTimeout(12_000, TimeUnit.MILLISECONDS)
        .writeTimeout(10_000, TimeUnit.MILLISECONDS)
        .followRedirects(true)
        .followSslRedirects(false)
        .addNetworkInterceptor { chain ->
            val hopUrl = chain.request().url.toString()
            validateHttpsUrl(hopUrl).getOrElse { err ->
                throw java.io.IOException(err.message ?: "URL redirect tidak diizinkan.")
            }
            chain.proceed(chain.request())
        }
        .build()

    companion object {
        const val APPS_SCRIPT_SNIPPET = """function doPost(e) {
  var sheet = SpreadsheetApp.getActiveSpreadsheet().getActiveSheet();
  var data = JSON.parse(e.postData.contents);
  sheet.appendRow([
    new Date(),
    data.name || "",
    data.contact || "",
    data.message || "",
    data.language || "",
    data.network || "",
    data.appVersion || ""
  ]);
  return ContentService
    .createTextOutput(JSON.stringify({ ok: true }))
    .setMimeType(ContentService.MimeType.JSON);
}"""

        fun validateHttpsUrl(rawUrl: String): Result<String> = runCatching {
            val trimmed = rawUrl.trim()
            require(trimmed.isNotEmpty()) { "Link Google Sheet / Apps Script tidak boleh kosong." }
            require(!trimmed.any { it.isWhitespace() || it.isISOControl() }) {
                "URL tidak boleh mengandung spasi atau karakter kontrol."
            }
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase(Locale.US)
            require(scheme == "https") { "Link wajib menggunakan protokol https://." }
            val host = uri.host?.lowercase(Locale.US)?.trim('[', ']')
            require(!host.isNullOrBlank()) { "Hostname URL tidak valid." }
            require(uri.rawUserInfo == null) { "URL tidak boleh mengandung kredensial user:pass@." }
            require(uri.port == -1 || uri.port == 443) { "URL webhook wajib menggunakan port HTTPS standar (443)." }
            require(!com.example.core.security.NemAddressValidator.isBlockedHost(host)) {
                "Alamat jaringan internal tidak diizinkan."
            }
            trimmed
        }

        fun isAppsScriptWebhook(url: String): Boolean {
            val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return false
            val host = uri.host?.lowercase(Locale.US).orEmpty()
            val path = uri.rawPath.orEmpty()
            return (host == "script.google.com" && path.contains("/macros/s/")) ||
                host == "script.googleusercontent.com"
        }
    }

    suspend fun submitMessage(
        rawUrl: String,
        senderName: String,
        senderContact: String,
        message: String,
        languageCode: String,
        network: String,
        appVersion: String,
    ): Result<ContactSubmitResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanMsg = message.trim()
            require(cleanMsg.length >= 3) { "Tulis pesan minimal 3 karakter." }
            require(cleanMsg.length <= 2000) { "Pesan maksimal 2000 karakter." }
            val validUrl = validateHttpsUrl(rawUrl).getOrThrow()

            val uri = URI(validUrl)
            val host = uri.host?.lowercase(Locale.US).orEmpty()
            if (host == "docs.google.com") {
                return@runCatching ContactSubmitResult.BrowserLinkOnly(
                    url = validUrl,
                    reason = "Link docs.google.com dibuka di browser. Untuk simpan otomatis ke baris Google Sheet, gunakan URL Web App Google Apps Script.",
                )
            }

            val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val payload = JSONObject().apply {
                put("timestamp", isoFormat.format(Date()))
                put("name", senderName.trim().take(120))
                put("contact", senderContact.trim().take(160))
                put("message", cleanMsg)
                put("language", languageCode)
                put("network", network)
                put("appVersion", appVersion)
            }.toString()

            val req = Request.Builder()
                .url(validUrl)
                .header("Accept", "application/json, text/plain, */*")
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty().take(500)
                if (resp.isSuccessful || resp.code in listOf(301, 302, 303)) {
                    val trimmedBody = body.trim()
                    if (resp.isSuccessful && trimmedBody.startsWith("<")) {
                        throw IllegalStateException("Respons bukan JSON dari Google Apps Script. Pastikan deployment disetel ke 'Anyone' dan fungsi doPost(e) sudah di-deploy ulang.")
                    }
                    val okFlag = runCatching {
                        if (trimmedBody.startsWith("{")) JSONObject(trimmedBody).optBoolean("ok", true) else true
                    }.getOrDefault(true)
                    if (!okFlag) {
                        throw IllegalStateException("Google Apps Script mengembalikan ok=false: $trimmedBody")
                    }
                    ContactSubmitResult.SentToWebhook(
                        statusCode = resp.code,
                        serverMessage = "Pesan terkirim ke Google Sheet Anda.",
                    )
                } else {
                    throw IllegalStateException("Server menolak permintaan (HTTP ${resp.code}): ${body.ifBlank { "Periksa deployment Apps Script (akses: Anyone)." }}")
                }
            }
        }
    }
}
