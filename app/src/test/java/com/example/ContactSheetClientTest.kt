package com.example

import com.example.core.data.PreferencesStore
import com.example.core.network.ContactSheetClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactSheetClientTest {
    @Test
    fun defaultContactSheetUrl_isValidAppsScriptWebhook() {
        val url = PreferencesStore.DEFAULT_CONTACT_SHEET_URL
        val validated = ContactSheetClient.validateHttpsUrl(url)
        assertTrue(validated.isSuccess)
        assertEquals(url, validated.getOrThrow())
        assertTrue(ContactSheetClient.isAppsScriptWebhook(url))
    }

    @Test
    fun validateHttpsUrl_rejectsInsecureOrInternalUrls() {
        assertTrue(ContactSheetClient.validateHttpsUrl("http://script.google.com/macros/s/abc/exec").isFailure)
        assertTrue(ContactSheetClient.validateHttpsUrl("https://localhost/test").isFailure)
        assertTrue(ContactSheetClient.validateHttpsUrl("https://192.168.1.1/hook").isFailure)
        assertTrue(ContactSheetClient.validateHttpsUrl("   ").isFailure)
    }
}
