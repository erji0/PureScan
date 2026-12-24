package com.purescan.app.data.remote

import com.purescan.app.data.local.entity.UserProfileEntity
import com.purescan.app.domain.model.IngredientAnalysisResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * 基于 OkHttp SSE 的 OpenAI 兼容协议流式 AI 营养师客户端
 * 支持 DeepSeek、通义千问（DashScope 兼容模式）、Moonshot、OpenAI 等任意兼容端点
 */
class AiNutritionistClient(
    private val okHttpClient: OkHttpClient,
    private val json: Json
) {
    @Serializable
    private data class ChatMessage(val role: String, val content: String)

    @Serializable
    private data class ChatRequest(
        val model: String,
        val messages: List<ChatMessage>,
        val stream: Boolean = true,
        val temperature: Double = 0.6
    )

    @Serializable
    private data class StreamChunk(
        val choices: List<StreamChoice> = emptyList()
    )

    @Serializable
    private data class StreamChoice(
        val delta: StreamDelta? = null
    )

    @Serializable
    private data class StreamDelta(
        val content: String? = null
    )

    internal fun resolveModelsEndpoint(rawBaseUrl: String): String {
        val cleaned = rawBaseUrl.trim().trimEnd('/')
        return when {
            cleaned.endsWith("/chat/completions") -> cleaned.removeSuffix("/chat/completions") + "/models"
            cleaned.endsWith("/models") -> cleaned
            else -> "$cleaned/models"
        }
    }

    internal fun parseModelIds(responseBody: String): List<String> {
        val root = json.parseToJsonElement(responseBody)
        val rawIds = mutableListOf<String>()

        fun extractFromArray(arr: JsonArray) {
            for (elem in arr) {
                when (elem) {
                    is JsonObject -> {
                        val id = (elem["id"] ?: elem["name"] ?: elem["model"])
                            ?.jsonPrimitive?.contentOrNull?.trim()
                        if (!id.isNullOrEmpty()) rawIds.add(id)
                    }
                    is JsonPrimitive -> {
                        val id = elem.contentOrNull?.trim()
                        if (!id.isNullOrEmpty()) rawIds.add(id)
                    }
                    else -> Unit
                }
            }
        }

        when (root) {
            is JsonObject -> {
                (root["data"] as? JsonArray)?.let { extractFromArray(it) }
                if (rawIds.isEmpty()) {
                    (root["models"] as? JsonArray)?.let { extractFromArray(it) }
                }
            }
            is JsonArray -> extractFromArray(root)
            else -> Unit
        }

        return rawIds.distinct().sorted()
    }

    internal fun mapNetworkErrorToChinese(throwable: Throwable): String {
        val raw = throwable.message.orEmpty()
        return when (throwable) {
            is UnknownHostException -> "无法连接到 AI 服务器（域名解析失败），请检查手机或模拟器网络及代理设置后重试"
            is SocketTimeoutException -> "连接 AI 服务器超时，请检查网络状况或稍后重试"
            is ConnectException -> "无法建立到 AI 服务器的连接，请检查 API Base URL 是否填写正确"
            is SSLException -> "HTTPS 安全连接握手失败，请检查设备系统时间或网络代理设置"
            is IllegalArgumentException, is IllegalStateException -> raw.ifBlank { "请求参数或服务端响应异常" }
            else -> if (raw.contains("Unable to resolve host", ignoreCase = true)) {
                "无法连接到 AI 服务器（域名解析失败），请检查网络或代理设置后重试"
            } else {
                "网络请求失败，请检查网络连接后重试"
            }
        }
    }

    suspend fun fetchModels(
        baseUrl: String,
        apiKey: String
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        try {
            val cleanedBase = baseUrl.trim()
            require(cleanedBase.startsWith("http://") || cleanedBase.startsWith("https://")) {
                "请填写以 http:// 或 https:// 开头的有效接口地址"
            }

            val endpoint = resolveModelsEndpoint(cleanedBase)
            val requestBuilder = Request.Builder()
                .url(endpoint)
                .addHeader("Accept", "application/json")
                .get()

            val cleanedKey = apiKey.trim()
            if (cleanedKey.isNotEmpty()) {
                requestBuilder.addHeader("Authorization", "Bearer $cleanedKey")
            }

            okHttpClient.newCall(requestBuilder.build()).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val hint = when (response.code) {
                        401, 403 -> "认证失败（HTTP ${response.code}）：请检查 API Key 是否有效或有访问权限"
                        404 -> "未找到模型列表接口（HTTP 404）：该服务商可能不支持 /models，请手动填写模型名"
                        429 -> "请求过于频繁或额度不足（HTTP 429），请稍后再试"
                        in 500..599 -> "AI 服务端暂时不可用（HTTP ${response.code}），请稍后重试"
                        else -> "获取模型列表失败（HTTP ${response.code}），请检查接口地址与密钥"
                    }
                    return@withContext Result.failure(IllegalStateException(hint))
                }
                val models = parseModelIds(bodyStr)
                if (models.isEmpty()) {
                    return@withContext Result.failure(IllegalStateException("接口连接成功，但未返回可用模型，请手动输入模型名称"))
                }
                Result.success(models)
            }
        } catch (e: Throwable) {
            Result.failure(IllegalStateException(mapNetworkErrorToChinese(e), e))
        }
    }

    fun streamCommentary(
        productName: String,
        rawIngredients: String,
        analysis: IngredientAnalysisResult,
        profile: UserProfileEntity
    ): Flow<String> = callbackFlow {
        val apiKey = profile.aiApiKey.trim()
        if (apiKey.isEmpty()) {
            trySend(buildLocalFallbackSummary(productName, analysis, profile))
            close()
            return@callbackFlow
        }

        val baseUrl = profile.aiBaseUrl.trim().trimEnd('/')
        val endpoint = if (baseUrl.endsWith("/chat/completions")) {
            baseUrl
        } else {
            "$baseUrl/chat/completions"
        }
        val model = profile.aiModel.trim().ifEmpty { "deepseek-chat" }

        val systemPrompt = """
            你是一位专业且说话接地气的注册食品营养师。请根据用户扫描的食品配料表、风险评分和个人饮食档案，用通俗易懂的中文给出 120~180 字的购买建议。
            要求：
            1. 第一句话直接给出“推荐买 / 偶尔解馋 / 建议避坑”的明确结论；
            2. 指出最值得关注的前 2 个配料亮点或雷点；
            3. 结合用户的饮食目标和过敏原给出具体食用或替代建议；
            4. 不要使用 Markdown 标题符号，分 2~3 行清晰表达。
        """.trimIndent()

        val userPrompt = buildString {
            appendLine("食品名称：$productName")
            if (analysis.healthScore < 0) appendLine("配料信息不足，暂不提供综合评分。") else appendLine("综合健康评分：${analysis.healthScore}/100（${analysis.riskGrade.label}）")
            appendLine("红灯成分数：${analysis.redCount}，黄灯数：${analysis.yellowCount}，绿灯数：${analysis.greenCount}")
            appendLine("原始配料表：$rawIngredients")
            appendLine("用户饮食目标：${profile.dietGoalEnum().label}")
            if (profile.allergenSet().isNotEmpty()) {
                appendLine("用户过敏原：${profile.allergenSet().joinToString("、")}")
            }
            if (analysis.triggeredAlerts.isNotEmpty()) {
                appendLine("系统已触发预警：${analysis.triggeredAlerts.joinToString("；")}")
            }
        }

        val bodyJson = json.encodeToString(
            ChatRequest(
                model = model,
                messages = listOf(
                    ChatMessage("system", systemPrompt),
                    ChatMessage("user", userPrompt)
                ),
                stream = true
            )
        )

        val request = Request.Builder()
            .url(endpoint)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .addHeader("Accept", "text/event-stream")
            .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        val listener = object : EventSourceListener() {
            override fun onEvent(
                eventSource: EventSource,
                id: String?,
                type: String?,
                data: String
            ) {
                if (data == "[DONE]") {
                    close()
                    return
                }
                val delta = runCatching {
                    json.decodeFromString<StreamChunk>(data)
                        .choices.firstOrNull()?.delta?.content
                }.getOrNull()
                if (!delta.isNullOrEmpty()) {
                    trySend(delta)
                }
            }

            override fun onClosed(eventSource: EventSource) {
                close()
            }

            override fun onFailure(eventSource: EventSource, t: Throwable?, response: Response?) {
                val statusHint = when {
                    response != null && (response.code == 401 || response.code == 403) ->
                        "API Key 无效或无权限（HTTP ${response.code}）"
                    response != null ->
                        "服务端返回异常（HTTP ${response.code}）"
                    t != null ->
                        mapNetworkErrorToChinese(t)
                    else ->
                        "网络连接异常"
                }
                trySend("【云端 AI 暂不可用：$statusHint，已切换本地营养师摘要】\n")
                trySend(buildLocalFallbackSummary(productName, analysis, profile))
                close()
            }
        }

        val factory = EventSources.createFactory(okHttpClient)
        val eventSource = factory.newEventSource(request, listener)

        awaitClose {
            eventSource.cancel()
        }
    }

    fun buildLocalFallbackSummary(
        productName: String,
        analysis: IngredientAnalysisResult,
        profile: UserProfileEntity
    ): String {
        val verdict = when {
            analysis.triggeredAlerts.any { it.contains("过敏原") } -> "【强烈避坑】检测到您的个人过敏原冲突，不建议购买食用！"
            analysis.healthScore < 0 -> "配料信息不足，暂不提供综合评分。请核对配料表并查看已识别的提示。"
            analysis.healthScore >= 85 -> "【放心优选】「$productName」配料干净度优秀（${analysis.healthScore} 分），适合日常选择。"
            analysis.healthScore >= 60 -> "【偶尔解馋】「$productName」综合 ${analysis.healthScore} 分，存在一定糖油或添加剂负担，建议控制频率。"
            else -> "【建议避坑】「$productName」综合仅 ${analysis.healthScore} 分，高风险成分较多，建议寻找更清洁的替代品。"
        }
        val redSummary = analysis.items
            .filter { it.riskLevel.name == "RED" }
            .take(3)
            .joinToString("、") { it.matchedName }
        val detail = if (redSummary.isNotEmpty()) {
            "重点留意红灯项：$redSummary。"
        } else {
            "未发现高危红灯添加剂，整体配方较为克制。"
        }
        val goalTip = "当前已按「${profile.dietGoalEnum().label}」档案评估（在「我的」配置 API Key 后可开启云端 AI 深度流式解读）。"
        return "$verdict\n$detail\n$goalTip"
    }
}
