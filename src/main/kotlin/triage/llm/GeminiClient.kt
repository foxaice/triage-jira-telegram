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
    private val json = Json { 
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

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
      "type": "ANDROID|IOS|SUB_TASK|QA_AUTO", 
      "title": "название подзадачи",
      "assignee": "исполнитель без @" (может быть null),
      "developer": "разработчик без @" (может быть null),
      "tester": "тестер без @" (может быть null), 
      "priority": "High|Medium|Low" (может быть null),
      "storyPoints": число (может быть null),
      "description": "описание" (может быть null)
    }
  ]
}

Для поля "type" используйте ТОЛЬКО одно из значений: ANDROID, IOS, SUB_TASK, QA_AUTO.
Если тип подзадачи не указан или неопределен, используйте SUB_TASK.
Выведите ТОЛЬКО JSON, никаких дополнительных комментариев.""".trimIndent()
            )
        )
        val cfg = GenerateContentConfig.builder().systemInstruction(system).build()
        val response: GenerateContentResponse =
            client.models.generateContent(model, input, cfg)
        val jsonText = response.text() ?: ""

        println("jsonText: $jsonText")

        return try {
            val cleanJson = extractJsonFromMarkdown(jsonText)
            json.decodeFromString<StorySpec>(cleanJson)
        } catch (e: Exception) {
            throw IllegalArgumentException("Failed to parse response as StorySpec: ${e.message}", e)
        }
    }

    private fun extractJsonFromMarkdown(text: String): String {
        // Удаляем markdown разметку для JSON блока
        val jsonBlockRegex = "```json\\s*([\\s\\S]*?)\\s*```".toRegex()
        val match = jsonBlockRegex.find(text)
        return match?.groupValues?.get(1)?.trim() ?: text.trim()
    }
}
