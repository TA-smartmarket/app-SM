package id.smartmarket.app

import id.smartmarket.app.data.GatewayClient
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GatewayUrlTest {
    @Test fun acceptsGatewayOrigins() {
        assertTrue(GatewayClient.validUrl("http://10.0.2.2:8765"))
        assertTrue(GatewayClient.validUrl(" https://trolley.example/ "))
    }
    @Test fun rejectsInvalidOrAmbiguousOrigins() {
        listOf("http://", "http:host", "ftp://host", "https://user:secret@host", "https://host/api",
            "https://host/?token=secret", "https://host/#fragment").forEach {
            assertFalse(it, GatewayClient.validUrl(it))
        }
    }
}
