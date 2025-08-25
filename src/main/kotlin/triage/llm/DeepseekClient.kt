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
import triage.parser.extractJsonFromMarkdown
import triage.parser.toJsonMap

class DeepseekClient(private val apiKey: String) : LlmClient {
    private val http = HttpClient(Apache) {
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        install(Logging) { level = LogLevel.INFO }
        engine {
            connectTimeout = 260_000
            socketTimeout = 260_000
            connectionRequestTimeout = 260_000
        }
    }
    private val baseUrl = "https://api.deepseek.com"
    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    data class Message(val role: String, val content: String)

    @Serializable
    data class ChatResp(val choices: List<Choice> = emptyList())

    @Serializable
    data class Choice(val message: Message? = null)

    override suspend fun parseToStorySpec(input: String): StorySpec {
        println("[INFO] Начинаем парсинг текста в StorySpec с помощью DeepSeek API")

        val sys = """
Вы - парсер спецификаций. Извлеките данные из текста в финальном формате и выведите только валидный JSON в следующем формате:

{
  "title": "заголовок стори",
  "description": "описание стори",
  "epicKey": "EPIC-XXX",
  "priority": "High|Medium|Low",
  "subtasks": [
    {
      "type": "ANDROID|IOS|SUB_TASK|QA_AUTO", 
      "title": "название подзадачи",
      "assignee": "исполнитель без @" (может быть null),
      "dev": "разработчик без @" (может быть null),
      "qa": "тестер без @" (может быть null), 
      "priority": "High|Medium|Low" (может быть null),
      "storyPoints": число (может быть null),
      "description": "описание" (может быть null)
    }
  ]
}

Для поля "type" используйте ТОЛЬКО одно из значений: ANDROID, IOS, SUB_TASK, QA_AUTO.
Если тип подзадачи не указан или неопределён, используйте SUB_TASK.
Выведите ТОЛЬКО JSON, никаких дополнительных комментариев.
""".trimIndent()

        val req = mapOf<String, Any?>(
            "model" to "deepseek-chat",
            "temperature" to 0.3,
            "messages" to listOf(
                mapOf(
                    "role" to "system",
                    "content" to sys
                ),
                mapOf(
                    "role" to "user",
                    "content" to input
                )
            )
        ).toJsonMap()

        println("[INFO] Отправка запроса к DeepSeek API: $baseUrl/chat/completions")

        val resp: ChatResp = http.post("$baseUrl/chat/completions") {
            contentType(ContentType.Application.Json)
            headers { append(HttpHeaders.Authorization, "Bearer $apiKey") }
            setBody(req)
        }.body<ChatResp>()

        println("[INFO] Получен ответ от DeepSeek API")

        val jsonText = resp.choices.firstOrNull()?.message?.content ?: ""

        return try {
            json.decodeFromString<StorySpec>(jsonText.extractJsonFromMarkdown())
        } catch (e: Exception) {
            println("[ERROR] Ошибка при обращении к DeepSeek API: ${e.message}")
            throw IllegalArgumentException("Failed to parse response as StorySpec: ${e.message}", e)
        }
    }
}
