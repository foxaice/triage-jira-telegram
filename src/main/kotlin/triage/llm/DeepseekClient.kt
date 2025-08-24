package triage.llm

import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.apache.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.plugins.logging.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import triage.model.StorySpec

class DeepseekClient(private val apiKey: String) : LlmClient {
    private val http = HttpClient(Apache) {
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        install(Logging) { level = LogLevel.INFO }
    }
    private val baseUrl = "https://api.deepseek.com"
    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    data class ChatReq(val model: String = "deepseek-chat", val messages: List<Message>)
    @Serializable
    data class Message(val role: String, val content: String)
    @Serializable
    data class ChatResp(val choices: List<Choice> = emptyList())
    @Serializable
    data class Choice(val message: Message? = null)

    override suspend fun parseToStorySpec(input: String): StorySpec {
        val sys = """Вы - парсер спецификаций. Извлеките данные из текста в финальном формате и выведите только валидный JSON в следующем формате:

{
  "title": "заголовок стори",
  "description": "описание стори", 
  "epicKey": "EPIC-XXX",
  "storyPoints": число,
  "priority": "High|Medium|Low",
  "subtasks": [
    {
      "type": "тип задачи",
      "title": "название подзадачи", 
      "assignee": "исполнитель без @" (может быть null),
      "developer": "разработчик без @" (может быть null),
      "tester": "тестер без @" (может быть null),
      "priority": "High|Medium|Low", 
      "storyPoints": число (может быть null),
      "description": "описание" (может быть null)
    }
  ]
}

Выведите ТОЛЬКО JSON, никаких дополнительных комментариев.""".trimIndent()

        val req = ChatReq(messages = listOf(
            Message("system", sys),
            Message("user", input)
        ))
        val resp: ChatResp = http.post("$baseUrl/chat/completions") {
            contentType(ContentType.Application.Json)
            headers { append(HttpHeaders.Authorization, "Bearer $apiKey") }
            setBody(req)
        }.body<ChatResp>()

        val jsonText = resp.choices.firstOrNull()?.message?.content ?: ""

        return try {
            json.decodeFromString<StorySpec>(jsonText)
        } catch (e: Exception) {
            throw IllegalArgumentException("Failed to parse response as StorySpec: ${e.message}", e)
        }
    }
}
