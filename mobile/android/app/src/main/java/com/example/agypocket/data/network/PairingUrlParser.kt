package com.example.agypocket.data.network

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

data class ParsedPairing(
    val baseUrl: String,
    val token: String? = null,
)

object PairingUrlParser {
    private const val DEFAULT_PORT = 18765
    private val TOKEN_REGEX = Regex("(?:^|[&#?])token=([^&#\\s]+)")

    /**
     * Parses QR payloads or pasted pairing URLs such as:
     * - `http://192.168.1.5:18765/#token=abc123`
     * - `http://192.168.1.5:18765/?token=abc123`
     * - `192.168.1.5:18765`
     */
    fun parsePairingPayload(raw: String): ParsedPairing? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null

        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "http://$trimmed"
        }

        val uri = runCatching { URI(withScheme) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: "http"
        if (scheme != "http" && scheme != "https") return null

        val host = uri.host?.takeIf { it.isNotBlank() } ?: return null
        val port = when {
            uri.port > 0 -> uri.port
            scheme == "https" -> 443
            trimmed.contains(":$DEFAULT_PORT") || !trimmed.startsWith("http", ignoreCase = true) -> DEFAULT_PORT
            else -> 80
        }

        val isDefaultPort = (scheme == "http" && port == 80) || (scheme == "https" && port == 443)
        val baseUrl = if (isDefaultPort) {
            "$scheme://$host"
        } else {
            "$scheme://$host:$port"
        }

        val fragmentToken = uri.rawFragment?.let { extractToken(it) }
        val queryToken = uri.rawQuery?.let { extractToken(it) }
        val token = fragmentToken ?: queryToken

        return ParsedPairing(baseUrl = baseUrl, token = token)
    }

    /**
     * Normalizes a user-typed server address like `192.168.1.5` or `192.168.1.5:18765`
     * or `http://192.168.1.5:18765/`.
     */
    fun normalizeServerUrl(raw: String): String? {
        return parsePairingPayload(raw)?.baseUrl
    }

    fun toWebSocketUrl(baseUrl: String): String {
        val clean = baseUrl.trimEnd('/')
        val wsBase = when {
            clean.startsWith("https://", ignoreCase = true) -> "wss://" + clean.substring(8)
            clean.startsWith("http://", ignoreCase = true) -> "ws://" + clean.substring(7)
            else -> "ws://$clean"
        }
        return "$wsBase/ws"
    }

    fun displayHost(baseUrl: String): String {
        return baseUrl
            .removePrefix("http://")
            .removePrefix("https://")
            .trimEnd('/')
    }

    private fun extractToken(segment: String): String? {
        val match = TOKEN_REGEX.find(segment) ?: return null
        val encoded = match.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() } ?: return null
        return runCatching {
            URLDecoder.decode(encoded, StandardCharsets.UTF_8.name())
        }.getOrDefault(encoded)
    }
}
