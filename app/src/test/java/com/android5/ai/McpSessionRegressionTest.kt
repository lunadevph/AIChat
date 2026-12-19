package com.android5.ai

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test

class McpSessionRegressionTest {
    private val endpoint = "https://mock.invalid/mcp"

    private fun call(name: String): StreamToolCall {
        val definitions = Gson().toJsonTree(McpClient.definitions(listOf(endpoint), emptySet())).asJsonArray
        val server = definitions.first { it.asJsonObject.getAsJsonObject("function")["name"].asString == name }
            .asJsonObject.getAsJsonObject("function").getAsJsonObject("parameters")
            .getAsJsonObject("properties").getAsJsonObject("server").getAsJsonArray("enum")[0].asString
        val args = JsonObject().apply {
            addProperty("server", server)
            if (name == "mcp_call") { addProperty("name", "echo"); add("arguments", JsonObject().apply { addProperty("text", "hi") }) }
        }
        return StreamToolCall(function = StreamToolFunction(name, args.toString()))
    }

    private data class Observed(val method: String, val rpc: JsonObject?, val session: String?, val version: String?)
    private class Fixture(private val result: String, private val sse: Boolean = false) {
        val requests = mutableListOf<Observed>()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val req = chain.request()
            // OkHttp may attach a zero-length body to DELETE. Only parse JSON-RPC bodies.
            val rpc = req.body?.let { body ->
                Buffer().also { body.writeTo(it) }.readUtf8().takeIf { it.isNotBlank() }
                    ?.let { JsonParser.parseString(it).asJsonObject }
            }
            requests.add(Observed(req.method, rpc, req.header("Mcp-Session-Id"), req.header("MCP-Protocol-Version")))
            val method = rpc?.get("method")?.asString
            var type = "application/json"
            val (code, body) = when (method) {
                "initialize" -> 200 to """{"jsonrpc":"2.0","id":1,"result":{"protocolVersion":"2025-06-18","capabilities":{"tools":{}}}}"""
                "notifications/initialized" -> 202 to ""
                "tools/list", "tools/call" -> {
                    if (sse) { type = "text/event-stream"; 200 to "data: $result\n\n" } else 200 to result
                }
                null -> 204 to ""
                else -> error("Unexpected MCP method")
            }
            Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(code).message("fixture")
                .apply { if (method == "initialize") header("Mcp-Session-Id", "test-session") }
                .body(body.toResponseBody(type.toMediaType())).build()
        }.build()
    }

    private fun assertLifecycle(fixture: Fixture, method: String) {
        assertEquals(listOf("initialize", "notifications/initialized", method, null), fixture.requests.map { it.rpc?.get("method")?.asString })
        assertNull(fixture.requests.first().session)
        fixture.requests.drop(1).forEach {
            assertEquals("test-session", it.session)
            assertEquals("2025-06-18", it.version)
        }
        assertEquals("DELETE", fixture.requests.last().method)
        assertFalse(fixture.requests[1].rpc!!.has("id"))
    }

    @Test fun discoverToolsAndCloseNegotiatedSession() {
        val fixture = Fixture("""{"jsonrpc":"2.0","id":2,"result":{"tools":[{"name":"echo","inputSchema":{"type":"object"}}]}}""")
        val run = McpClient.execute(listOf(endpoint), call("mcp_list"), fixture.client)
        assertTrue(run.ok)
        assertTrue(run.result.contains("echo"))
        assertLifecycle(fixture, "tools/list")
    }

    @Test fun invokeToolOverSseAndKeepArguments() {
        val fixture = Fixture("""{"jsonrpc":"2.0","id":2,"result":{"content":[{"type":"text","text":"hi"}]}}""", sse = true)
        val run = McpClient.execute(listOf(endpoint), call("mcp_call"), fixture.client)
        assertTrue(run.ok)
        assertEquals("echo", run.label)
        assertTrue(run.result.contains("hi"))
        val params = fixture.requests[2].rpc!!.getAsJsonObject("params")
        assertFalse(params.has("server"))
        assertEquals("hi", params.getAsJsonObject("arguments")["text"].asString)
        assertLifecycle(fixture, "tools/call")
    }

    @Test fun rpcFailureStillClosesSession() {
        val fixture = Fixture("""{"jsonrpc":"2.0","id":2,"error":{"code":-32603,"message":"fixture failure"}}""")
        try {
            McpClient.execute(listOf(endpoint), call("mcp_call"), fixture.client)
            fail("Expected protocol failure")
        } catch (e: IllegalArgumentException) { assertEquals("fixture failure", e.message) }
        assertLifecycle(fixture, "tools/call")
    }
}
