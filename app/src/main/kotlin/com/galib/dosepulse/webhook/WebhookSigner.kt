package com.galib.dosepulse.webhook

import java.net.URI
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Pure HMAC-SHA256 signer and strict HTTPS URL validator for DosePulse Assistant Webhook exports.
 */
object WebhookSigner {

    private const val HMAC_ALGORITHM = "HmacSHA256"

    fun computeHex(secret: String, rawBodyBytes: ByteArray): String {
        val mac = Mac.getInstance(HMAC_ALGORITHM)
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), HMAC_ALGORITHM))
        val digest = mac.doFinal(rawBodyBytes)
        val hex = StringBuilder(digest.size * 2)
        for (b in digest) {
            val v = b.toInt() and 0xFF
            hex.append(HEX_CHARS[v ushr 4])
            hex.append(HEX_CHARS[v and 0x0F])
        }
        return hex.toString()
    }

    fun signatureHeaderValue(secret: String, rawBodyBytes: ByteArray): String =
        "sha256=${computeHex(secret, rawBodyBytes)}"

    private val HEX_CHARS = charArrayOf(
        '0', '1', '2', '3', '4', '5', '6', '7',
        '8', '9', 'a', 'b', 'c', 'd', 'e', 'f'
    )
}

object WebhookUrlValidator {

    /**
     * Returns null when [rawUrl] is a valid HTTPS endpoint URL, or a user-facing inline error message.
     */
    fun validate(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return "Enter an HTTPS webhook URL"
        if (trimmed.any { it.isWhitespace() }) return "URL cannot contain spaces"

        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return "Invalid URL format"
        }

        val scheme = uri.scheme?.lowercase()
        if (scheme != "https") {
            return if (scheme == "http") {
                "HTTPS is required (http:// is not allowed)"
            } else {
                "URL must start with https://"
            }
        }

        val host = uri.host
        if (host.isNullOrBlank()) {
            return "URL must include a valid host"
        }
        return null
    }

    fun isValid(rawUrl: String): Boolean = validate(rawUrl) == null
}
