package triage.llm

import com.google.genai.Client
import com.google.genai.types.Content
import com.google.genai.types.GenerateContentConfig
import com.google.genai.types.GenerateContentResponse
import com.google.genai.types.Part
import kotlinx.serialization.json.Json
import triage.model.StorySpec

class GeminiClient(private val apiKey: String) : LlmClient {
    private val client: Client = Client.builder().apiKey(apiKey).build()
    private val model = "gemini-2.0-flash-exp"
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun parseToStorySpec(input: String): StorySpec {
        val system = Content.fromParts(
            Part.fromText(
                """Вы - парсер спецификаций. Извлеките данные из текста в финальном формате и выведите только валидный JSON в следующем формате:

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
            )
        )
        val cfg = GenerateContentConfig.builder().systemInstruction(system).build()
        val response: GenerateContentResponse =
            client.models.generateContent(model, input, cfg)
        val jsonText = response.text() ?: ""

        println("jsonText: $jsonText")

        return try {
            json.decodeFromString<StorySpec>(jsonText)
        } catch (e: Exception) {
            throw IllegalArgumentException("Failed to parse response as StorySpec: ${e.message}", e)
        }
    }
}
