package triage.jira

import io.ktor.client.*
import io.ktor.client.engine.apache.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.plugins.logging.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import triage.Config
import triage.model.SubtaskSpec
import triage.model.StorySpec

class JiraClient(private val config: Config) {
    private val http = HttpClient(Apache) {
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        install(Logging) { level = LogLevel.INFO }
    }

    private fun authHeader(): String {
        val raw = "${config.jiraUsername}:${config.jiraApiToken}"
        val encoded = java.util.Base64.getEncoder().encodeToString(raw.toByteArray())
        return "Basic $encoded"
    }

    @Serializable
    data class IssueCreateRequest(val fields: Map<String, Any?>)
    @Serializable
    data class IssueCreateResponse(val key: String, val id: String)

    suspend fun createStory(spec: StorySpec, projectKeyFallback: String?): IssueCreateResponse {
        val projectKey = projectKeyFallback ?: spec.epicKey.substringBefore("-") // heuristic fallback

        val fields = mutableMapOf<String, Any?>(
            "project" to mapOf("key" to projectKey),
            "summary" to spec.title,
            "issuetype" to mapOf("name" to "Story"),
            "description" to spec.description,
            config.storyPointsFieldId to spec.storyPoints,
            "priority" to mapOf("name" to spec.priority),
            "labels" to listOf(config.sourceLabel, config.sourceChannelLabel)
        )
        // Epic Link custom field
        fields[config.epicLinkFieldId] = spec.epicKey

        val payload = IssueCreateRequest(fields)
        if (config.dryRun) {
            println("DRY-RUN Story payload: " + payload)
            return IssueCreateResponse(key = "DRY-RUN-123", id = "0")
        }

        val resp: IssueCreateResponse = http.post("${config.jiraBaseUrl}/rest/api/2/issue") {
            headers {
                append(HttpHeaders.Authorization, authHeader())
                contentType(ContentType.Application.Json)
            }
            setBody(payload)
        }.body()

        return resp
    }

    suspend fun createSubtask(parentKey: String, spec: SubtaskSpec): IssueCreateResponse {
        val fields = mutableMapOf<String, Any?>(
            "project" to mapOf("key" to parentKey.substringBefore("-")),
            "summary" to spec.titleWithType(),
            "issuetype" to mapOf("name" to "Sub-task"),
            "parent" to mapOf("key" to parentKey),
            "priority" to mapOf("name" to spec.priority),
            "labels" to buildList {
                add(config.sourceLabel)
                add(config.sourceChannelLabel)
                add(spec.typeLabel())
                spec.developer?.removePrefix("@")?.let { add("dev_${it}") }
                spec.tester?.removePrefix("@")?.let { add("qa_${it}") }
            },
            "description" to spec.composeDescription()
        )
        // SP on sub-task (if your scheme allows)
        fields[config.storyPointsFieldId] = spec.storyPoints

        // Assign
        fields["assignee"] = mapOf("name" to spec.assignee.removePrefix("@"))

        val payload = IssueCreateRequest(fields)
        if (config.dryRun) {
            println("DRY-RUN Sub-task payload: " + payload)
            return IssueCreateResponse(key = "DRY-RUN-124", id = "0")
        }

        val resp: IssueCreateResponse = http.post("${config.jiraBaseUrl}/rest/api/2/issue") {
            headers {
                append(HttpHeaders.Authorization, authHeader())
                contentType(ContentType.Application.Json)
            }
            setBody(payload)
        }.body()

        return resp
    }

    private fun SubtaskSpec.typeLabel(): String = when (type) {
        triage.model.SubtaskType.ANDROID -> "android"
        triage.model.SubtaskType.IOS -> "ios"
        triage.model.SubtaskType.QA_AUTO -> "qa-auto"
        triage.model.SubtaskType.SUB_TASK -> "sub-task"
    }

    private fun SubtaskSpec.titleWithType(): String = when (type) {
        triage.model.SubtaskType.ANDROID -> "[Android] $title"
        triage.model.SubtaskType.IOS -> "[iOS] $title"
        triage.model.SubtaskType.QA_AUTO -> "[QA Auto] $title"
        triage.model.SubtaskType.SUB_TASK -> title
    }

    private fun SubtaskSpec.composeDescription(): String {
        val sb = StringBuilder()
        description?.let { sb.appendLine(it) }
        sb.appendLine()
        developer?.let { sb.appendLine("Developer: $it") }
        tester?.let { sb.appendLine("Tester: $it") }
        sb.appendLine("Assignee: $assignee")
        return sb.toString().trim()
    }
}
