package com.android5.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class McpEndpointTest {
    @Test fun shorthandDefaultsAndCustomPaths() {
        assertEquals("http://192.168.1.20:8443/mcp", McpClient.normalizeEndpoint("192.168.1.20:8443"))
        assertEquals("http://[::1]:8443/tools", McpClient.normalizeEndpoint("[::1]:8443/tools"))
        assertEquals("https://example.com/", McpClient.normalizeEndpoint("https://example.com/"))
    }

    @Test fun rejectsInvalidAddressesAndPorts() {
        for (input in listOf("256.1.2.3:80", "127.0.0.1:0", "127.0.0.1:65536", "127.0.0.1", "[:::]:80", "http://8.8.8.8/mcp", "http://example.com/mcp")) {
            assertNull(input, McpClient.normalizeEndpoint(input))
        }
    }
}
