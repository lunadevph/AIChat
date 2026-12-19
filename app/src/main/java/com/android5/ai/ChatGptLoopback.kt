package com.android5.ai

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream

/** Reads a complete, bounded HTTP callback before responding and closing the socket. */
internal object ChatGptLoopback {
    private const val MAX_HEADER_BYTES = 32 * 1024

    fun read(input: InputStream, port: Int): HttpUrl? {
        val bytes = ByteArrayOutputStream()
        var tail = 0
        while (bytes.size() < MAX_HEADER_BYTES) {
            val byte = input.read()
            if (byte < 0) return null
            bytes.write(byte)
            tail = (tail shl 8) or byte
            if (tail == 0x0d0a0d0a) {
                val lines = bytes.toString(Charsets.ISO_8859_1.name()).split("\r\n")
                val request = lines.first().split(' ')
                if (request.size != 3 || request[0] != "GET" ||
                    request[2] !in setOf("HTTP/1.0", "HTTP/1.1") ||
                    !request[1].startsWith("/") || request[1].startsWith("//") ||
                    '#' in request[1] || '\\' in request[1]) return null
                val headers = lines.drop(1).takeWhile { it.isNotEmpty() }
                if (headers.any { ':' !in it || it.first().isWhitespace() }) return null
                val hosts = headers.filter { it.substringBefore(':').equals("Host", true) }
                if (hosts.size > 1 || (request[2] == "HTTP/1.1" && hosts.isEmpty()) ||
                    hosts.any { it.substringAfter(':').trim() != "127.0.0.1:$port" }) return null
                if (headers.any {
                    it.substringBefore(':').equals("Transfer-Encoding", true) ||
                        (it.substringBefore(':').equals("Content-Length", true) &&
                            it.substringAfter(':').trim() != "0")
                }) return null
                return ("http://127.0.0.1:$port" + request[1]).toHttpUrlOrNull()
                    ?.takeIf { it.host == "127.0.0.1" && it.port == port }
            }
        }
        return null
    }

    fun respond(output: OutputStream, accepted: Boolean, html: String) {
        val body = html.toByteArray(Charsets.UTF_8)
        val status = if (accepted) "200 OK" else "400 Bad Request"
        val header = "HTTP/1.1 $status\r\nContent-Type: text/html; charset=utf-8\r\n" +
            "Cache-Control: no-store\r\nReferrer-Policy: no-referrer\r\nX-Content-Type-Options: nosniff\r\n" +
            "Content-Security-Policy: default-src 'none'; frame-ancestors 'none'\r\n" +
            "Content-Length: ${body.size}\r\nConnection: close\r\n\r\n"
        output.write(header.toByteArray(Charsets.US_ASCII))
        output.write(body)
        output.flush()
    }
}
