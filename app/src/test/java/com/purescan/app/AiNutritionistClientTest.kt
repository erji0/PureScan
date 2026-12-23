package com.purescan.app

import com.purescan.app.data.remote.AiNutritionistClient
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class AiNutritionistClientTest {

    private val client = AiNutritionistClient(
        okHttpClient = OkHttpClient(),
        json = Json { ignoreUnknownKeys = true }
    )

    @Test
    fun `resolveModelsEndpoint normalizes common OpenAI compatible base URLs`() {
        assertEquals(
            "https://api.deepseek.com/v1/models",
            client.resolveModelsEndpoint("https://api.deepseek.com/v1")
        )
        assertEquals(
            "https://api.deepseek.com/v1/models",
            client.resolveModelsEndpoint("https://api.deepseek.com/v1/")
        )
        assertEquals(
            "https://api.deepseek.com/v1/models",
            client.resolveModelsEndpoint("https://api.deepseek.com/v1/chat/completions")
        )
        assertEquals(
            "https://dashscope.aliyuncs.com/compatible-mode/v1/models",
            client.resolveModelsEndpoint("https://dashscope.aliyuncs.com/compatible-mode/v1/models")
        )
    }

    @Test
    fun `parseModelIds parses standard OpenAI data array and deduplicates`() {
        val sampleJson = """
            {
              "object": "list",
              "data": [
                {"id": "deepseek-reasoner", "object": "model"},
                {"id": "deepseek-chat", "object": "model"},
                {"id": "deepseek-chat", "object": "model"}
              ]
            }
        """.trimIndent()

        assertEquals(
            listOf("deepseek-chat", "deepseek-reasoner"),
            client.parseModelIds(sampleJson)
        )
    }

    @Test
    fun `mapNetworkErrorToChinese translates low-level network exceptions`() {
        val dnsMsg = client.mapNetworkErrorToChinese(UnknownHostException("api.deepseek.com"))
        val timeoutMsg = client.mapNetworkErrorToChinese(SocketTimeoutException("timeout"))
        val connectMsg = client.mapNetworkErrorToChinese(ConnectException("failed to connect"))

        assertTrue(dnsMsg.contains("域名解析失败"))
        assertTrue(timeoutMsg.contains("超时"))
        assertTrue(connectMsg.contains("连接"))
    }
}
