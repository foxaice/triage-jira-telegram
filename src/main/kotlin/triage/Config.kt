package triage

import io.github.cdimascio.dotenv.dotenv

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
    val sourceChannelLabel: String,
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

            val epicField = env("EPIC_LINK_FIELD_ID", "customfield_10014")
            val spField = env("STORY_POINTS_FIELD_ID", "customfield_10002")
            val sourceLabel = env("SOURCE_LABEL", "triage-bot")
            val channelLabel = env("SOURCE_CHANNEL_LABEL", "telegram")

            val tg = System.getenv("TELEGRAM_BOT_TOKEN")

            val googleKey = System.getenv("GOOGLE_API_KEY")
            val deepseekKey = System.getenv("DEEPSEEK_API_KEY")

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
                sourceChannelLabel = channelLabel,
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
