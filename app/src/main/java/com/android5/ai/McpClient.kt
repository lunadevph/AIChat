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
    private val client = OkHttpClient.Builder().addInterceptor(LocalMcpTransport).followRedirects(false).retryOnConnectionFailure(false)
        .callTimeout(45, TimeUnit.SECONDS).build()
    private val gson = Gson()
    val names = setOf("mcp_list", "mcp_call")
    fun valid(url: String) = url.toHttpUrlOrNull()?.let {
        (it.isHttps || localHost(it.host)) && it.username.isEmpty() && it.password.isEmpty() && it.fragment == null
    } == true

    fun localHost(host: String): Boolean {
        val literal = host.removeSurrounding("[", "]")
        if (literal == "localhost") return true
        if (':' in literal) {
            val address = runCatching { java.net.InetAddress.getByName(literal) }.getOrNull() ?: return false
            return address.isLoopbackAddress || address.isLinkLocalAddress ||
                (address.address.size == 16 && (address.address[0].toInt() and 0xfe) == 0xfc)
        }
        val parts = literal.split('.')
        if (parts.size != 4 || parts.any { it.toIntOrNull()?.let { n -> n in 0..255 && n.toString() == it } != true }) return false
        val first = parts[0].toInt()
        val second = parts[1].toInt()
        return first == 127 || first == 10 || first == 192 && second == 168 ||
            first == 172 && second in 16..31 || first == 169 && second == 254
    }

    /** Full URLs keep their scheme and path. Shorthand uses HTTP on the local network. */
    fun normalizeEndpoint(input: String): String? {
        val value = input.trim()
        if (value.contains("://")) return value.takeIf(::valid)
        val match = Regex("""(localhost|\[[0-9a-fA-F:._]+]|(?:\d{1,3}\.){3}\d{1,3}):(\d+)(/[^\s]*)?""").matchEntire(value) ?: return null
        val (host, port, path) = match.destructured
        if (host != "localhost" && !host.startsWith("[") && host.split('.').any { it.toInt() > 255 || it != it.toInt().toString() }) return null
        val portNumber = port.toIntOrNull() ?: return null
        if (portNumber !in 1..65535) return null
        val scheme = if (localHost(host)) "http" else "https"
        return "$scheme://$host:$port${path.ifEmpty { "/mcp" }}".takeIf(::valid)
    }

    private fun serverId(endpoint: String): String {
        val host = requireNotNull(endpoint.toHttpUrlOrNull()).host
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(endpoint.toByteArray(Charsets.UTF_8))
        return host + "-" + digest.take(8).joinToString("") { "%02x".format(it) }
    }

    fun definitions(endpoints: List<String>, disabled: Set<String>, anthropic: Boolean = false): List<Map<String, Any>> {
        if (endpoints.isEmpty()) return emptyList()
        val server = mapOf("type" to "string", "enum" to endpoints.map(::serverId))
        return (names - disabled).map { name ->
            val list = name == "mcp_list"
            val properties = if (list) mapOf("cursor" to mapOf("type" to "string"))
                else mapOf("name" to mapOf("type" to "string"), "arguments" to mapOf("type" to "object"))
            val schema = mapOf("type" to "object", "properties" to properties + ("server" to server),
                "required" to if (list) listOf("server") else listOf("server", "name", "arguments"))
            val description = if (list) "Discover remote MCP tools and their input schemas. Use nextCursor for additional pages."
                else "Call a remote MCP tool on the same server used for mcp_list, with its listed name and arguments."
            if (anthropic) mapOf("name" to name, "description" to description, "input_schema" to schema)
            else mapOf("type" to "function", "function" to mapOf("name" to name, "description" to description, "parameters" to schema))
        }
    }

    fun execute(endpoints: List<String>, call: StreamToolCall, httpClient: OkHttpClient = client): AiTools.Run {
        val name = requireNotNull(call.function?.name)
        require(name in names)
        val args = JsonParser.parseString(call.function?.arguments?.ifBlank { "{}" } ?: "{}").asJsonObject
        val target = args.remove("server")?.asString
        val endpoint = endpoints.singleOrNull { serverId(it) == target }
            ?: error("Select a configured MCP server from the tool schema")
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
            return httpClient.newCall(req).execute().use { response ->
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
                httpClient.newCall(request().header("MCP-Protocol-Version", version).delete().build()).execute().close()
            }
        }
    }

    private fun result(reply: JsonObject): JsonObject {
        require(!reply.has("error")) { reply.getAsJsonObject("error")["message"]?.asString ?: "MCP request failed" }
        return requireNotNull(reply.getAsJsonObject("result"))
    }
}
