package triage.jira

import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.apache.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import triage.Config
import triage.model.StorySpec
import triage.model.SubtaskSpec
import triage.model.SubtaskType
import triage.parser.toJsonElement
import triage.parser.toJsonMap

class JiraClient(private val config: Config) {
    private val http = HttpClient(Apache) {
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
    }

    private fun authHeader(): String {
        return "Bearer ${config.jiraApiToken}"
    }

    @Serializable
    data class IssueCreateRequest(val fields: Map<String, JsonElement>)

    @Serializable
    data class IssueCreateResponse(val key: String, val id: String)

    suspend fun createStory(spec: StorySpec, projectKeyFallback: String?): IssueCreateResponse {
        val projectKey = projectKeyFallback ?: spec.epicKey.substringBefore("-") // heuristic fallback

        fun String.secret() = this.toSecret(projectKey)

        println("[INFO] Создание Story: '${spec.title}' в проекте '${projectKey.secret()}'")
        println("[INFO] Epic: ${spec.epicKey.secret()}, Priority: ${spec.priority}")

        val fields = mutableMapOf<String, Any?>(
            "project" to mapOf("key" to projectKey),
            "summary" to spec.title,
            "issuetype" to mapOf("name" to "Story"),
            "description" to spec.description,
            "priority" to mapOf("name" to spec.priority)
        )
        // Epic Link custom field
        fields[config.epicLinkFieldId] = spec.epicKey

        val payload = IssueCreateRequest(fields.toJsonMap())
        if (config.dryRun) {
            println("DRY-RUN Story payload: " + payload.fields.toJsonElement())
            return IssueCreateResponse(key = "DRY-RUN-123", id = "0")
        }

        println("[INFO] Отправка запроса на создание Story...")
        val httpResponse = http.post("${config.jiraBaseUrl}/rest/api/2/issue") {
            headers {
                append(HttpHeaders.Authorization, authHeader())
                contentType(ContentType.Application.Json)
            }
            setBody(("fields" to payload.fields).toJsonElement())
        }
        if (httpResponse.status == HttpStatusCode.Created) {
            val body = httpResponse.body<IssueCreateResponse>()

            println("[SUCCESS] Story создана успешно: ${body.key.secret()}")
            return body
        } else {
            val message = httpResponse.body<String>()
            println("[ERROR] Ошибка при создании Story: $message")
            println("[ERROR] Request content: $fields")
            throw RuntimeException(message)
        }
    }

    suspend fun createSubtask(parentKey: String, spec: SubtaskSpec): IssueCreateResponse {
        val projectKey = parentKey.substringBefore("-")
        fun String.secret() = this.toSecret(projectKey)

        println("[INFO] Создание подзадачи: '${spec.titleWithType()}' для родительской задачи '${parentKey.secret()}'")
        println("[INFO] Тип: ${spec.type}, Приоритет: ${spec.priority ?: "не указан"}")

        val fields = mutableMapOf<String, Any?>(
            "project" to mapOf("key" to parentKey.substringBefore("-")),
            "summary" to spec.titleWithType(),
            "issuetype" to mapOf("id" to spec.issueTypeId()),
            "parent" to mapOf("key" to parentKey),
            "description" to (spec.description ?: "")
        )

        spec.typeLabel()?.let { label ->
            fields["labels"] = listOf(label)
        }

        spec.priority?.let { priority ->
            fields["priority"] = mapOf("name" to priority)
        }

        spec.storyPoints?.let { sp ->
            fields[config.storyPointsFieldId] = sp
        }

        spec.assignee?.let { assignee ->
            fields["assignee"] = mapOf("name" to assignee.removePrefix("@"))
        }

        spec.dev?.let { developer ->
            fields[config.developerFieldId] = mapOf("name" to developer.removePrefix("@"))
        }

        spec.qa?.let { qa ->
            fields[config.qaFieldId] = mapOf("name" to qa.removePrefix("@"))
        }

        val payload = IssueCreateRequest(fields.toJsonMap())
        if (config.dryRun) {
            println("DRY-RUN Sub-task payload: " + payload.fields.toJsonElement())
            return IssueCreateResponse(key = "DRY-RUN-124", id = "0")
        }

        println("[INFO] Отправка запроса на создание подзадачи...")
        val httpResponse = http.post("${config.jiraBaseUrl}/rest/api/2/issue") {
            headers {
                append(HttpHeaders.Authorization, authHeader())
                contentType(ContentType.Application.Json)
            }
            setBody(("fields" to payload.fields).toJsonElement())
        }

        if (httpResponse.status == HttpStatusCode.Created) {
            val body = httpResponse.body<IssueCreateResponse>()
            println("[SUCCESS] Подзадача создана успешно: ${body.key.secret()}")
            return body
        } else {
            val message = httpResponse.body<String>()
            println("[ERROR] Ошибка при создании подзадачи: $message")
            println("[ERROR] Request content: $fields")
            throw RuntimeException(message)
        }
    }

    private fun SubtaskSpec.typeLabel(): String? = when (type) {
        SubtaskType.ANDROID -> "Android"
        SubtaskType.IOS -> "iOS"
        SubtaskType.SUB_TASK -> null
    }

    private fun SubtaskSpec.titleWithType(): String = when (type) {
        SubtaskType.ANDROID -> "[Android] $title"
        SubtaskType.IOS -> "[iOS] $title"
        SubtaskType.SUB_TASK -> title
    }

    private fun SubtaskSpec.issueTypeId(): Long = when (type) {
        SubtaskType.ANDROID -> config.androidIssueTypeId
        SubtaskType.IOS -> config.iOSIssueTypeId
        SubtaskType.SUB_TASK -> config.subTaskIssueTypeId
    }

    private fun String.toSecret(projectKey: String): String {
        return this.replace(projectKey, "****")
    }
}
