package triage.llm

import com.google.genai.Client
import com.google.genai.types.GenerateContentConfig
import com.google.genai.types.GenerateContentResponse
import com.google.genai.types.Part
import com.google.genai.types.Content

class GeminiClient(private val apiKey: String) : LlmClient {
    private val client: Client = Client.builder().apiKey(apiKey).build()
    private val model = "gemini-2.5-pro"

    override suspend fun normalizeToFinalFormat(input: String): String {
        val system = Content.fromParts(
            Part.fromText(
                """Вы — помощник по нормализации требований.
Выводите ТОЛЬКО текст спецификации в следующем финальном формате на русском:
СТОРИ: ...
ОПИСАНИЕ: ...
ЭПИК: EPIC-XXX
ОЦЕНКА: X SP
ПРИОРИТЕТ: High/Medium/Low

ТИПЫ ПОДЗАДАЧ: [Android], [iOS], [Sub-task], [QA Auto]

ПОДЗАДАЧИ:
- [Тип] Название | @исполнитель | разраб: @dev | тестер: @qa | приоритет: High/Medium/Low | X SP
  Описание (опционально)

Если тип опущен — считать [Sub-task]. Не добавляйте комментарии, префиксы и постфиксы.
""".trimIndent()
            )
        )
        val cfg = GenerateContentConfig.builder().systemInstruction(system).build()
        val response: GenerateContentResponse =
            client.models.generateContent(model, input, cfg)
        return response.text().orElse("").ifBlank { input }
    }
}
