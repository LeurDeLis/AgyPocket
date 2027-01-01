package com.example.agypocket

import com.example.agypocket.data.network.PairingUrlParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PairingUrlParserTest {
    @Test
    fun parsesQrHashPairingUrlWithEncodedToken() {
        val parsed = PairingUrlParser.parsePairingPayload(
            "http://192.168.1.42:18765/#token=abc%2B123%3Dxyz",
        )
        assertEquals("http://192.168.1.42:18765", parsed?.baseUrl)
        assertEquals("abc+123=xyz", parsed?.token)
    }

    @Test
    fun parsesBareHostAndDefaultsPortTo18765() {
        val parsed = PairingUrlParser.parsePairingPayload("192.168.31.100")
        assertEquals("http://192.168.31.100:18765", parsed?.baseUrl)
        assertNull(parsed?.token)
    }

    @Test
    fun parsesHostWithCustomPort() {
        val parsed = PairingUrlParser.parsePairingPayload("10.0.0.8:18766")
        assertEquals("http://10.0.0.8:18766", parsed?.baseUrl)
        assertNull(parsed?.token)
    }

    @Test
    fun convertsHttpAndHttpsToWebSocketUrls() {
        assertEquals("ws://192.168.1.5:18765/ws", PairingUrlParser.toWebSocketUrl("http://192.168.1.5:18765"))
        assertEquals("wss://lan.local:8443/ws", PairingUrlParser.toWebSocketUrl("https://lan.local:8443/"))
    }

    @Test
    fun rejectsEmptyInput() {
        assertNull(PairingUrlParser.parsePairingPayload("   "))
    }
}
