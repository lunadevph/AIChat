package com.android5.ai

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class ChatGptLoopbackTest {
    private fun parse(request: String) = ChatGptLoopback.read(
        ByteArrayInputStream(request.toByteArray(Charsets.US_ASCII)), 45678)

    @Test fun browserHeadersAreConsumedBeforeReturningThePage() {
        val address = InetAddress.getByName("127.0.0.1")
        val executor = Executors.newSingleThreadExecutor()
        try {
            ServerSocket(0, 1, address).use { server ->
                server.soTimeout = 3000
                val handled = executor.submit<String> {
                    server.accept().use { incoming ->
                        incoming.soTimeout = 3000
                        val url = requireNotNull(ChatGptLoopback.read(incoming.getInputStream(), server.localPort))
                        val callback = ChatGptOAuth.callback(url, "expected", null)
                        ChatGptLoopback.respond(incoming.getOutputStream(), true, "Return to AI Chat — ready")
                        incoming.shutdownOutput()
                        callback.code
                    }
                }
                Socket(address, server.localPort).use { browser ->
                    browser.soTimeout = 3000
                    val request = "GET /auth/callback?code=fixture&state=expected&client_id=mock-client HTTP/1.1\r\n" +
                        "Host: 127.0.0.1:${server.localPort}\r\nUser-Agent: Browser fixture\r\nAccept: text/html\r\n\r\n"
                    browser.getOutputStream().apply { write(request.toByteArray()); flush() }
                    val response = browser.getInputStream().readBytes().toString(Charsets.UTF_8)
                    assertTrue(response.startsWith("HTTP/1.1 200 OK"))
                    assertTrue(response.endsWith("Return to AI Chat — ready"))
                    assertTrue(response.contains("Cache-Control: no-store"))
                    assertEquals("fixture", handled.get(3, TimeUnit.SECONDS))
                }
            }
        } finally { executor.shutdownNow() }
    }

    @Test fun malformedOrNonLoopbackRequestsAreRejected() {
        assertNull(parse("POST /auth/callback HTTP/1.1\r\nHost: 127.0.0.1:45678\r\n\r\n"))
        assertNull(parse("GET /auth/callback HTTP/1.1\r\nHost: example.com\r\n\r\n"))
        assertNull(parse("GET /auth/callback HTTP/1.1\r\n\r\n"))
        assertNull(parse("GET /auth/callback HTTP/1.1\r\nHost: 127.0.0.1:45678\r\nContent-Length: 8\r\n\r\n"))
        assertNull(parse("GET /auth/callback HTTP/1.1\r\nHost: 127.0.0.1:45678\r\nTransfer-Encoding: chunked\r\n\r\n"))
        assertNull(parse("GET //example.com/callback HTTP/1.1\r\nHost: 127.0.0.1:45678\r\n\r\n"))
        assertNull(parse("GET /auth/callback HTTP/1.1\r\nHost: 127.0.0.1:45678\r\nX-Long: " + "x".repeat(33000) + "\r\n\r\n"))
        assertNull(parse("GET /auth/callback HTTP/1.1\r\nHost: 127.0.0.1:45678\r\n"))
    }

    @Test fun wrongOrDuplicateOAuthStateCannotAuthenticate() {
        for (query in listOf("state=wrong", "state=expected&state=expected")) {
            val url = requireNotNull(parse("GET /auth/callback?code=fixture&client_id=mock-client&$query HTTP/1.1\r\nHost: 127.0.0.1:45678\r\n\r\n"))
            assertThrows(IllegalArgumentException::class.java) { ChatGptOAuth.callback(url, "expected", null) }
        }
    }

    @Test fun responseUsesByteLengthAndDoesNotAllowScripts() {
        val output = ByteArrayOutputStream()
        val body = "Sign-in rejected — try again"
        ChatGptLoopback.respond(output, false, body)
        val response = output.toString(Charsets.UTF_8.name())
        assertTrue(response.startsWith("HTTP/1.1 400 Bad Request"))
        assertTrue(response.contains("Content-Length: ${body.toByteArray(Charsets.UTF_8).size}\r\n"))
        assertTrue(response.contains("Content-Security-Policy: default-src 'none'"))
        assertTrue(response.endsWith(body))
        assertFalse(response.contains("unsafe-inline"))
    }
}
