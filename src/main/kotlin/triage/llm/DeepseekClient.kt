package triage.llm

import io.ktor.client.*
import io.ktor.client.call.body
import io.ktor.client.engine.apache.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.plugins.logging.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

class DeepseekClient(private val apiKey: String) : LlmClient {
    private val http = HttpClient(Apache) {
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        install(Logging) { level = LogLevel.INFO }
    }
    private val baseUrl = "https://api.deepseek.com"

    @Serializable
    data class ChatReq(val model: String = "deepseek-chat", val messages: List<Message>)
    @Serializable
    data class Message(val role: String, val content: String)
    @Serializable
    data class ChatResp(val choices: List<Choice> = emptyList())
    @Serializable
    data class Choice(val message: Message? = null)

    override suspend fun normalizeToFinalFormat(input: String): String {
        val sys = """Вы — помощник по нормализации требований.
Выводите ТОЛЬКО текст спецификации в следующем финальном формате (русский), никаких пояснений и кода:
СТОРИ: ...
ОПИСАНИЕ: ...
ЭПИК: EPIC-XXX
ОЦЕНКА: X SP
ПРИОРИТЕТ: High/Medium/Low

ТИПЫ ПОДЗАДАЧ: [Android], [iOS], [Sub-task], [QA Auto]

ПОДЗАДАЧИ:
- [Тип] Название | @исполнитель | разраб: @dev | тестер: @qa | приоритет: High/Medium/Low | X SP
  Описание (опционально)
""".trimIndent()
        val req = ChatReq(messages = listOf(
            Message("system", sys),
            Message("user", input)
        ))
        val resp: ChatResp = http.post("$baseUrl/chat/completions") {
            contentType(ContentType.Application.Json)
            headers { append(HttpHeaders.Authorization, "Bearer $apiKey") }
            setBody(req)
        }.body<ChatResp>()
        return resp.choices.firstOrNull()?.message?.content ?: input
    }
}
