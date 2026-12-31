package com.galib.dosepulse.webhook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebhookSignerAndValidatorTest {

    @Test
    fun hmacSha256_matchesKnownRfcTestVector() {
        // Known vector: HMAC-SHA256(key="key", data="The quick brown fox jumps over the lazy dog")
        val expected = "f7bc83f430538424b13298e6aa6fb143ef4d59a14946175997479dbc2d1a3cd8"
        val body = "The quick brown fox jumps over the lazy dog".toByteArray(Charsets.UTF_8)

        assertEquals(expected, WebhookSigner.computeHex("key", body))
        assertEquals("sha256=$expected", WebhookSigner.signatureHeaderValue("key", body))
    }

    @Test
    fun hmacSha256_signsUtf8BytesConsistentlyWithUnicode() {
        val json = """{"event":"anchor_taken","note":"café — ✓"}"""
        val bytes = json.toByteArray(Charsets.UTF_8)
        val sig1 = WebhookSigner.signatureHeaderValue("super-secret-123", bytes)
        val sig2 = WebhookSigner.signatureHeaderValue("super-secret-123", bytes)
        assertEquals(sig1, sig2)
        assertTrue(sig1.startsWith("sha256="))
        assertEquals(7 + 64, sig1.length)
    }

    @Test
    fun urlValidator_acceptsHttpsAndRejectsHttpAndMalformed() {
        assertNull(WebhookUrlValidator.validate("https://assistant.example.com/dosepulse"))
        assertNull(WebhookUrlValidator.validate("https://192.168.1.50:8443/hooks/dosepulse"))
        assertTrue(WebhookUrlValidator.isValid("https://hooks.myserver.net/v1/events"))

        assertNotNull(WebhookUrlValidator.validate(""))
        assertNotNull(WebhookUrlValidator.validate("   "))
        assertNotNull(WebhookUrlValidator.validate("http://assistant.example.com/dosepulse"))
        assertTrue(WebhookUrlValidator.validate("http://example.com")!!.contains("HTTPS"))
        assertNotNull(WebhookUrlValidator.validate("ftp://example.com/hook"))
        assertNotNull(WebhookUrlValidator.validate("https://"))
        assertNotNull(WebhookUrlValidator.validate("https://bad host/hook"))
        assertFalse(WebhookUrlValidator.isValid("http://localhost:8080/hook"))
    }
}
