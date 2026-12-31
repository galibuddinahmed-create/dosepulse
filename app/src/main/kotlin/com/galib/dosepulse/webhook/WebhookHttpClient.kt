package com.galib.dosepulse.webhook

import java.net.URL
import javax.net.ssl.HttpsURLConnection

interface WebhookTransport {
    fun post(
        url: String,
        eventType: String,
        bodyBytes: ByteArray,
        signatureHeader: String,
        appVersion: String
    ): WebhookHttpResult
}

/**
 * Strict HTTPS-only transport using Android's built-in [HttpsURLConnection].
 * - Rejects non-HTTPS URLs before opening any socket.
 * - Disables redirects so HTTPS can never downgrade to HTTP or leak the HMAC signature header.
 * - Never logs shared secrets or signature headers.
 */
class HttpsWebhookTransport : WebhookTransport {

    override fun post(
        url: String,
        eventType: String,
        bodyBytes: ByteArray,
        signatureHeader: String,
        appVersion: String
    ): WebhookHttpResult {
        val urlErr = WebhookUrlValidator.validate(url)
        if (urlErr != null) {
            return WebhookHttpResult.NetworkFailure(urlErr)
        }

        var conn: HttpsURLConnection? = null
        return try {
            val opened = URL(url.trim()).openConnection()
            if (opened !is HttpsURLConnection) {
                return WebhookHttpResult.NetworkFailure("HTTPS connection required")
            }
            conn = opened.apply {
                requestMethod = "POST"
                doOutput = true
                doInput = true
                useCaches = false
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setFixedLengthStreamingMode(bodyBytes.size)
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("X-DosePulse-Event", eventType)
                setRequestProperty("X-DosePulse-Signature", signatureHeader)
                setRequestProperty("User-Agent", "DosePulse/$appVersion")
            }

            conn.outputStream.use { os ->
                os.write(bodyBytes)
                os.flush()
            }

            val code = conn.responseCode
            val msg = runCatching { conn.responseMessage ?: "" }.getOrDefault("")
            // Drain stream cleanly so connection closes gracefully
            runCatching {
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                stream?.use { it.readBytes() }
            }
            WebhookHttpResult.HttpResponse(statusCode = code, message = msg)
        } catch (e: Exception) {
            val reason = e.javaClass.simpleName + (e.message?.let { ": $it" } ?: "")
            WebhookHttpResult.NetworkFailure(reason.take(200))
        } finally {
            conn?.disconnect()
        }
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 15_000
    }
}
