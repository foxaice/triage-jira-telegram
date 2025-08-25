package triage

import io.github.cdimascio.dotenv.dotenv
import kotlin.String

data class Config(
    val jiraBaseUrl: String,
    val jiraUsername: String,
    val jiraApiToken: String,
    val telegramToken: String?,
    val llmProvider: LlmProvider,
    val googleApiKey: String?,
    val deepseekApiKey: String?,
    val epicLinkFieldId: String,
    val storyPointsFieldId: String,
    val qaFieldId: String,
    val developerFieldId: String,
    val androidIssueTypeId: Long,
    val iOSIssueTypeId: Long,
    val subTaskIssueTypeId: Long,
    val projectKeyFallback: String?,
    val dryRun: Boolean
) {
    companion object {
        private val dotenv = dotenv {
            ignoreIfMalformed = true
            ignoreIfMissing = true
        }

        fun fromEnv(llmPreferred: String, projectKeyFallback: String?, dryRun: Boolean): Config {
            val jiraBase = env("JIRA_BASE_URL")
            val jiraUser = env("JIRA_USERNAME")
            val jiraToken = env("JIRA_API_TOKEN")

            val epicField = env("EPIC_LINK_FIELD_ID", "")
            val spField = env("STORY_POINTS_FIELD_ID", "")
            val devField = env("DEVELOPER_LINK_FIELD_ID", "")
            val qaField = env("QA_LINK_FIELD_ID", "")

            val androidIssueTypeId = env("ANDROID_ISSUE_TYPE_ID", "").toLong()
            val iOSIssueTypeId = env("IOS_ISSUE_TYPE_ID", "").toLong()
            val subTaskIssueTypeId = env("SUB_TASK_ISSUE_TYPE_ID", "").toLong()

            val tg = env("TELEGRAM_BOT_TOKEN")

            val googleKey = env("GOOGLE_API_KEY")
            val deepseekKey = env("DEEPSEEK_API_KEY")

            val provider = when (llmPreferred.lowercase()) {
                "gemini" -> LlmProvider.Gemini
                "deepseek" -> LlmProvider.Deepseek
                else -> LlmProvider.Gemini
            }

            return Config(
                jiraBaseUrl = jiraBase,
                jiraUsername = jiraUser,
                jiraApiToken = jiraToken,
                telegramToken = tg,
                llmProvider = provider,
                googleApiKey = googleKey,
                deepseekApiKey = deepseekKey,
                epicLinkFieldId = epicField,
                storyPointsFieldId = spField,
                qaFieldId = qaField,
                developerFieldId = devField,
                androidIssueTypeId = androidIssueTypeId,
                iOSIssueTypeId = iOSIssueTypeId,
                subTaskIssueTypeId = subTaskIssueTypeId,
                projectKeyFallback = projectKeyFallback,
                dryRun = dryRun
            )
        }

        private fun env(name: String, default: String? = null): String {
            val v = dotenv[name] ?: System.getenv(name) ?: default
            require(!v.isNullOrBlank()) { "Missing env var: $name" }
            return v
        }
    }
}

enum class LlmProvider { Gemini, Deepseek }
