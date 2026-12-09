package com.android5.ai

import cz.msebera.android.httpclient.client.config.RequestConfig
import cz.msebera.android.httpclient.client.methods.HttpDelete
import cz.msebera.android.httpclient.client.methods.HttpPost
import cz.msebera.android.httpclient.entity.ByteArrayEntity
import cz.msebera.android.httpclient.impl.client.HttpClients
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.asResponseBody
import okio.Buffer
import okio.buffer
import okio.source

/** Allow HTTP for configured local MCP destinations without enabling app-wide cleartext. */
internal object LocalMcpTransport : Interceptor {
    private val http = HttpClients.custom().disableRedirectHandling().disableAutomaticRetries()
        .disableCookieManagement().setDefaultRequestConfig(RequestConfig.custom()
            .setConnectTimeout(10_000).setConnectionRequestTimeout(10_000).setSocketTimeout(45_000).build()).build()

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.url.isHttps) return chain.proceed(request)
        require(McpClient.localHost(request.url.host))
        val url = request.url.toString()
        val local = when (request.method) {
            "POST" -> HttpPost(url).apply {
                val body = requireNotNull(request.body)
                entity = ByteArrayEntity(Buffer().also { body.writeTo(it) }.readByteArray())
                setHeader("Content-Type", body.contentType().toString())
            }
            "DELETE" -> HttpDelete(url)
            else -> error("Unsupported MCP method")
        }
        for ((name, value) in request.headers) local.setHeader(name, value)
        val reply = http.execute(local)
        try {
            val builder = Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                .code(reply.statusLine.statusCode).message(reply.statusLine.reasonPhrase.orEmpty())
            for (header in reply.allHeaders) builder.addHeader(header.name, header.value)
            val entity = reply.entity
            val stream = object : java.io.FilterInputStream(entity?.content ?: java.io.ByteArrayInputStream(byteArrayOf())) {
                override fun close() = reply.close()
            }
            return builder.body(stream.source().buffer().asResponseBody(
                entity?.contentType?.value?.toMediaTypeOrNull(), entity?.contentLength ?: 0)).build()
        } catch (e: Exception) {
            reply.close()
            throw e
        }
    }
}
