package com.example.apitool.network

import com.example.apitool.agent.AgentTools
import com.example.apitool.data.ApiProvider
import com.example.apitool.data.ChatMessage
import com.example.apitool.data.EnvSelection
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * 与 OpenAI 兼容接口通信：发送消息、解析 SSE 流式响应。
 *
 * 关键约束：
 * - 单次请求只允许有限的 Agent 工具往返（[MAX_TOOL_ROUNDS]），避免模型无限循环调工具。
 * - 读超时可配置（[readTimeoutMs]），默认无限（流式需要），但空闲时会由 [readTimeoutMs] 控制。
 * - 所有回调都在调用线程（后台线程）触发，UI 层需要自行切回主线程。
 */
object ChatClient {
    const val MAX_TOOL_ROUNDS = 6

    private const val CONNECT_TIMEOUT_MS = 30_000
    const val DEFAULT_READ_TIMEOUT_MS = 0

    data class ToolCall(val id: String, val name: String, val arguments: String)

    class Response(
        val reasoning: String,
        val content: String,
        val toolCalls: List<ToolCall>
    )

    /**
     * 发送一条消息并处理一次响应。
     *
     * @param onRound 可选回调，每完成一轮 Agent 工具往返调用一次，参数为当前轮次（从 0 开始）。
     */
    fun send(
        provider: ApiProvider,
        message: String,
        history: List<ChatMessage>,
        projectPath: String?,
        envSelections: List<EnvSelection> = emptyList(),
        readTimeoutMs: Int = DEFAULT_READ_TIMEOUT_MS,
        onRound: (Int) -> Unit = {},
        onReasoning: (String) -> Unit = {},
        onContent: (String) -> Unit = {},
        onDone: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        var round = 0
        sendInternal(provider, message, history, projectPath, envSelections, readTimeoutMs, onRound, onReasoning, onContent, onDone, onError) { shouldContinue ->
            if (!shouldContinue) return@sendInternal
            round++
            if (round >= MAX_TOOL_ROUNDS) {
                onDone()
                return@sendInternal
            }
            onRound(round)
        }
    }

    private fun sendInternal(
        provider: ApiProvider,
        message: String,
        history: List<ChatMessage>,
        projectPath: String?,
        envSelections: List<EnvSelection>,
        readTimeoutMs: Int,
        onRound: (Int) -> Unit,
        onReasoning: (String) -> Unit,
        onContent: (String) -> Unit,
        onDone: () -> Unit,
        onError: (String) -> Unit,
        continueLoop: (Boolean) -> Unit
    ) {
        val isAgentsMode = projectPath != null
        val body = buildBody(provider, message, history, projectPath, envSelections, isAgentsMode)
        try {
            val response = request(body, provider, readTimeoutMs)
            onReasoning(response.reasoning)
            onContent(response.content)

            if (!isAgentsMode || response.toolCalls.isEmpty()) {
                onDone()
                return
            }

            // 执行工具并把结果回传
            val toolResults = response.toolCalls.map { tc ->
                val result = AgentTools.execute(projectPath!!, tc.name, tc.arguments)
                onContent("工具 ${tc.name} 执行结果:\n$result")
                tc to result
            }
            val followHistory = history.toMutableList()
            followHistory.add(ChatMessage("user", message))
            followHistory.add(ChatMessage("assistant_tool_call", JSONObject().apply {
                put("tool_calls", JSONArray().apply {
                    response.toolCalls.forEach { tc ->
                        put(JSONObject().apply {
                            put("id", tc.id)
                            put("type", "function")
                            put("function", JSONObject().apply {
                                put("name", tc.name)
                                put("arguments", tc.arguments)
                            })
                        })
                    }
                })
            }.toString()))
            toolResults.forEach { (tc, result) ->
                followHistory.add(ChatMessage("tool", JSONObject().apply {
                    put("tool_call_id", tc.id)
                    put("content", result)
                }.toString()))
            }

            sendInternal(provider, message, followHistory, projectPath, envSelections, readTimeoutMs, onRound, onReasoning, onContent, onDone, onError) { shouldContinue ->
                if (!shouldContinue) return@sendInternal
                continueLoop(true)
            }
        } catch (e: Exception) {
            onError(e.message ?: "请求失败")
        }
    }

    private fun buildBody(
        provider: ApiProvider,
        message: String,
        history: List<ChatMessage>,
        projectPath: String?,
        envSelections: List<EnvSelection>,
        isAgentsMode: Boolean
    ): JSONObject = JSONObject().apply {
        put("model", provider.modelName)
        put("messages", JSONArray().apply {
            if (isAgentsMode && projectPath != null) {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", AgentTools.prompt(projectPath, envSelections))
                })
            }
            history.forEach { h ->
                when (h.role) {
                    "tool" -> {
                        val toolJson = JSONObject(h.content)
                        put(JSONObject().apply {
                            put("role", "tool")
                            put("content", toolJson.getString("content"))
                            put("tool_call_id", toolJson.getString("tool_call_id"))
                        })
                    }
                    "assistant_tool_call" -> {
                        val parsed = JSONObject(h.content)
                        put(JSONObject().apply {
                            put("role", "assistant")
                            put("content", JSONObject.NULL)
                            put("tool_calls", parsed.getJSONArray("tool_calls"))
                        })
                    }
                    else -> put(JSONObject().apply {
                        put("role", h.role)
                        put("content", h.content)
                    })
                }
            }
            put(JSONObject().apply {
                put("role", "user")
                put("content", message)
            })
        })
        if (isAgentsMode) {
            put("tools", AgentTools.definitions())
            put("tool_choice", "auto")
        }
        put("stream", true)
    }

    /**
     * 执行一次 HTTP 流式请求并解析 SSE。
     */
    fun request(body: JSONObject, provider: ApiProvider, readTimeoutMs: Int): Response {
        val conn = URL(provider.apiUrl).openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.setRequestProperty("Content-Type", "application/json")
        conn.setRequestProperty("Accept", "text/event-stream")
        conn.setRequestProperty("Authorization", "Bearer ${provider.apiKey}")
        conn.doOutput = true
        conn.connectTimeout = CONNECT_TIMEOUT_MS
        conn.readTimeout = readTimeoutMs

        try {
            OutputStreamWriter(conn.outputStream).use { it.write(body.toString()) }

            if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                val errorBody = try {
                    BufferedReader(InputStreamReader(conn.errorStream, Charsets.UTF_8)).readText()
                } catch (_: Exception) { "" }
                throw IllegalStateException("HTTP ${conn.responseCode}: ${errorBody.take(500)}")
            }

            val reader = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8))
            val reasoning = StringBuilder()
            val content = StringBuilder()
            val toolCalls = mutableListOf<ToolCall>()

            var line: String?
            while (reader.readLine().also { line = it } != null) {
                val l = line ?: continue
                if (!l.startsWith("data: ")) continue
                val data = l.removePrefix("data: ").trim()
                if (data == "[DONE]") break

                try {
                    val chunk = JSONObject(data)
                    val choices = chunk.optJSONArray("choices")
                    if (choices == null || choices.length() == 0) continue
                    val delta = choices.getJSONObject(0).optJSONObject("delta") ?: continue

                    val rc = delta.opt("reasoning_content")
                    if (rc is String && rc.isNotEmpty()) reasoning.append(rc)

                    val c = delta.opt("content")
                    if (c is String && c.isNotEmpty()) content.append(c)

                    val tcArr = delta.optJSONArray("tool_calls")
                    if (tcArr != null) {
                        for (i in 0 until tcArr.length()) {
                            val tc = tcArr.getJSONObject(i)
                            val index = tc.optInt("index", i)
                            val existing = toolCalls.getOrNull(index)
                            val id = tc.optString("id", "").ifEmpty { existing?.id ?: "" }
                            val func = tc.optJSONObject("function")
                            val name = func?.optString("name", "").orEmpty().ifEmpty { existing?.name ?: "" }
                            val argsPart = func?.optString("arguments", "").orEmpty()
                            val args = (existing?.arguments ?: "") + argsPart
                            val merged = ToolCall(id, name, args)
                            if (index < toolCalls.size) toolCalls[index] = merged else toolCalls.add(merged)
                        }
                    }
                } catch (_: Exception) {
                    // 忽略无法解析的分片
                }
            }
            reader.close()
            return Response(reasoning.toString(), content.toString(), toolCalls.filter { it.name.isNotEmpty() })
        } finally {
            conn.disconnect()
        }
    }
}
