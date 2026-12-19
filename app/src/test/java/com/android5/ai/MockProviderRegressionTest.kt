package com.android5.ai

import com.google.gson.Gson
import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.ConcurrentLinkedQueue

class MockProviderRegressionTest {
    private data class Recorded(val path: String, val authorization: String?, val body: String)
    private class Fixture(vararg replies: Pair<Int, String>) {
        private val responses = ConcurrentLinkedQueue(replies.toList())
        val requests = ConcurrentLinkedQueue<Recorded>()
        private val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            requests.add(Recorded(request.url.encodedPath, request.header("Authorization"),
                Buffer().also { requireNotNull(request.body).writeTo(it) }.readUtf8()))
            val (code, json) = responses.poll() ?: error("Unexpected request")
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                .code(code).message("fixture")
                .body(json.toResponseBody("application/json".toMediaType())).build()
        }.build()
        val api = Retrofit.Builder().baseUrl("https://mock.invalid/v1/").client(client)
            .addConverterFactory(GsonConverterFactory.create()).build().create(OpenRouterApi::class.java)
    }

    private val request = ChatRequest("mock-model", listOf(ApiMessage("user", "hello")))

    @Test fun completionAndAssistantImage() = runBlocking {
        withTimeout(10_000) {
            val fixture = Fixture(200 to """{"choices":[{"message":{"role":"assistant","content":"hi","images":[{"type":"image_url","image_url":{"url":"https://mock.invalid/image.png"}}]}}]}""")
            val message = fixture.api.getCompletion(authorization = "Bearer fake", request = request).choices.single().message!!
            assertEquals("hi", message.content)
            assertEquals("https://mock.invalid/image.png", message.images!!.single().imageUrl!!.url)
            val sent = fixture.requests.single()
            assertEquals("/v1/chat/completions", sent.path)
            assertEquals("Bearer fake", sent.authorization)
            val json = JsonParser.parseString(sent.body).asJsonObject
            assertEquals("mock-model", json["model"].asString)
            assertEquals("hello", json.getAsJsonArray("messages")[0].asJsonObject["content"].asString)
        }
    }

    @Test fun rateLimitAndExplicitRecoveryRequest() = runBlocking {
        withTimeout(10_000) {
            val fixture = Fixture(429 to "{}", 200 to """{"choices":[{"message":{"role":"assistant","content":"recovered"}}]}""")
            try {
                fixture.api.getCompletion(authorization = "Bearer fake", request = request)
                fail("Expected HTTP 429")
            } catch (e: HttpException) { assertEquals(429, e.code()) }
            val retry = ReplyRecovery.retryRequest(request, "OpenRouter", true)
            assertEquals("recovered", fixture.api.getCompletion(authorization = "Bearer fake", request = retry).choices.single().message!!.content)
            assertEquals(2, fixture.requests.size)
            assertEquals("low", JsonParser.parseString(fixture.requests.last().body)
                .asJsonObject.getAsJsonObject("reasoning")["effort"].asString)
        }
    }

    @Test fun mislabeledStreamingResponseIsNotConsumedByDetection() = runBlocking {
        withTimeout(10_000) {
            val chunk = """{"choices":[{"delta":{"content":"hello","images":[{"type":"image_url","image_url":{"url":"https://mock.invalid/image.png"}}]}}]}"""
            val fixture = Fixture(200 to "data: $chunk\n\ndata: [DONE]\n\n")
            fixture.api.getCompletionStream(authorization = "Bearer fake", request = request.copy(stream = true)).use { body ->
                val source = body.source()
                assertFalse(ReplyRecovery.isJson(source))
                val parsed = Gson().fromJson(source.readUtf8LineStrict().removePrefix("data: "), StreamChunk::class.java)
                val delta = requireNotNull(parsed.choices?.single()?.delta)
                assertEquals("hello", delta.content)
                assertEquals("https://mock.invalid/image.png", delta.images!!.single().imageUrl!!.url)
                assertEquals("", source.readUtf8LineStrict())
                assertEquals("data: [DONE]", source.readUtf8LineStrict())
            }
            assertTrue(JsonParser.parseString(fixture.requests.single().body).asJsonObject["stream"].asBoolean)
        }
    }
}
