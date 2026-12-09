package com.android5.ai

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/** MCP tools over Streamable HTTP. Each operation owns its negotiated session. */
internal object McpClient {
    private const val protocol = "2025-11-25"
    private val supported = setOf(protocol, "2025-06-18", "2025-03-26")
    private val client = OkHttpClient.Builder().followRedirects(false).retryOnConnectionFailure(false)
        .callTimeout(45, TimeUnit.SECONDS).build()
    private val gson = Gson()
    val names = setOf("mcp_list", "mcp_call")
    fun valid(url: String) = url.toHttpUrlOrNull()?.let {
        it.isHttps && it.username.isEmpty() && it.password.isEmpty() && it.fragment == null
    } == true

    fun definitions(enabled: Boolean, disabled: Set<String>, anthropic: Boolean = false): List<Map<String, Any>> {
        if (!enabled) return emptyList()
        return (names - disabled).map { name ->
            val list = name == "mcp_list"
            val properties = if (list) mapOf("cursor" to mapOf("type" to "string"))
                else mapOf("name" to mapOf("type" to "string"), "arguments" to mapOf("type" to "object"))
            val schema = mapOf("type" to "object", "properties" to properties,
                "required" to if (list) emptyList() else listOf("name", "arguments"))
            val description = if (list) "Discover remote MCP tools and their input schemas. Use nextCursor for additional pages."
                else "Call a remote MCP tool using its name and arguments from mcp_list."
            if (anthropic) mapOf("name" to name, "description" to description, "input_schema" to schema)
            else mapOf("type" to "function", "function" to mapOf("name" to name, "description" to description, "parameters" to schema))
        }
    }

    fun execute(endpoint: String, call: StreamToolCall): AiTools.Run {
        require(valid(endpoint)) { "Configure an HTTPS MCP endpoint first" }
        val name = requireNotNull(call.function?.name)
        require(name in names)
        val args = JsonParser.parseString(call.function?.arguments?.ifBlank { "{}" } ?: "{}").asJsonObject
        var session: String? = null
        var version = protocol
        fun request() = Request.Builder().url(endpoint).apply {
            header("Accept", "application/json, text/event-stream")
            session?.let { header("Mcp-Session-Id", it) }
        }
        fun rpc(method: String, id: Int?, params: Any?): JsonObject {
            val payload = JsonObject().apply {
                addProperty("jsonrpc", "2.0")
                addProperty("method", method)
                if (id != null) addProperty("id", id)
                if (params != null) add("params", gson.toJsonTree(params))
            }
            val req = request().apply { if (method != "initialize") header("MCP-Protocol-Version", version) }
                .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
            return client.newCall(req).execute().use { response ->
                require(response.isSuccessful) { "MCP HTTP ${response.code}" }
                if (method == "initialize") session = response.header("Mcp-Session-Id")
                if (id == null) return@use JsonObject()
                val body = requireNotNull(response.body)
                val source = body.source()
                val sse = body.contentType()?.subtype == "event-stream"
                var bytes = 0L
                var data = StringBuilder()
                while (sse) {
                    val line = source.readUtf8LineStrict(1_048_576)
                    bytes += line.toByteArray().size + 1
                    require(bytes <= 1_048_576) { "MCP response exceeds 1 MiB" }
                    if (line.startsWith("data:")) data.appendLine(line.removePrefix("data:").removePrefix(" "))
                    if (line.isEmpty() && data.isNotEmpty()) {
                        val event = JsonParser.parseString(data.toString()).asJsonObject
                        if (event["id"]?.asString == id.toString() && !event.has("method")) return@use result(event)
                        data = StringBuilder()
                    }
                }
                require(!source.request(1_048_577L)) { "MCP response exceeds 1 MiB" }
                val reply = JsonParser.parseString(source.readUtf8()).asJsonObject
                require(reply["id"]?.asString == id.toString()) { "Unexpected MCP response ID" }
                result(reply)
            }
        }
        try {
            val init = rpc("initialize", 1, mapOf("protocolVersion" to protocol, "capabilities" to emptyMap<String, Any>(),
                "clientInfo" to mapOf("name" to "AIChat", "version" to BuildConfig.VERSION_NAME)))
            version = init["protocolVersion"].asString
            require(version in supported && init.getAsJsonObject("capabilities")?.has("tools") == true) { "Server does not support compatible MCP tools" }
            rpc("notifications/initialized", null, null)
            val answer = rpc(if (name == "mcp_list") "tools/list" else "tools/call", 2, args)
            return AiTools.Run(name, answer["isError"]?.asBoolean != true, args["name"]?.asString.orEmpty(), answer.toString())
        } finally {
            if (session != null) runCatching {
                client.newCall(request().header("MCP-Protocol-Version", version).delete().build()).execute().close()
            }
        }
    }

    private fun result(reply: JsonObject): JsonObject {
        require(!reply.has("error")) { reply.getAsJsonObject("error")["message"]?.asString ?: "MCP request failed" }
        return requireNotNull(reply.getAsJsonObject("result"))
    }
}
