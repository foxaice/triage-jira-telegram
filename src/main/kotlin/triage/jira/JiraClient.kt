package triage.jira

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
        install(Logging) { level = LogLevel.INFO }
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

        val resp: IssueCreateResponse = http.post("${config.jiraBaseUrl}/rest/api/2/issue") {
            headers {
                append(HttpHeaders.Authorization, authHeader())
                contentType(ContentType.Application.Json)
            }
            setBody(("fields" to payload.fields).toJsonElement())
        }.body<IssueCreateResponse>()

        return resp
    }

    suspend fun createSubtask(parentKey: String, spec: SubtaskSpec): IssueCreateResponse {
        val fields = mutableMapOf<String, Any?>(
            "project" to mapOf("key" to parentKey.substringBefore("-")),
            "summary" to spec.titleWithType(),
            "issuetype" to mapOf("name" to "Sub-task"),
            "parent" to mapOf("key" to parentKey),
            "priority" to mapOf("name" to spec.priority),
            "description" to spec.composeDescription()
        )
        // SP on sub-task (if your scheme allows)
        fields[config.storyPointsFieldId] = spec.storyPoints

        // Assign
        spec.assignee?.let { assignee ->
            fields["assignee"] = mapOf("name" to assignee.removePrefix("@"))
        }

        val payload = IssueCreateRequest(fields.toJsonMap())
        if (config.dryRun) {
            println("DRY-RUN Sub-task payload: " + payload.fields.toJsonElement())
            return IssueCreateResponse(key = "DRY-RUN-124", id = "0")
        }

        val resp: IssueCreateResponse = http.post("${config.jiraBaseUrl}/rest/api/2/issue") {
            headers {
                append(HttpHeaders.Authorization, authHeader())
                contentType(ContentType.Application.Json)
            }
            setBody(("fields" to payload.fields).toJsonElement())
        }.body<IssueCreateResponse>()

        return resp
    }

    private fun SubtaskSpec.typeLabel(): String = when (type) {
        SubtaskType.ANDROID -> "android"
        SubtaskType.IOS -> "ios"
        SubtaskType.QA_AUTO -> "qa-auto"
        SubtaskType.SUB_TASK -> "sub-task"
    }

    private fun SubtaskSpec.titleWithType(): String = when (type) {
        SubtaskType.ANDROID -> "[Android] $title"
        SubtaskType.IOS -> "[iOS] $title"
        SubtaskType.QA_AUTO -> "[QA Auto] $title"
        SubtaskType.SUB_TASK -> title
    }

    private fun SubtaskSpec.composeDescription(): String {
        val sb = StringBuilder()
        description?.let { sb.appendLine(it) }
        sb.appendLine()
        developer?.let { sb.appendLine("Developer: $it") }
        tester?.let { sb.appendLine("Tester: $it") }
        assignee?.let { sb.appendLine("Assignee: $it") }
        return sb.toString().trim()
    }
}
