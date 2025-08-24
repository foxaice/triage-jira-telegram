package triage

import triage.jira.JiraClient
import triage.llm.DeepseekClient
import triage.llm.GeminiClient
import triage.llm.LlmClient
import triage.model.StorySpec
import triage.parser.FinalFormatParser

class Agent(private val config: Config) {
    private val llm: LlmClient? = when (config.llmProvider) {
        LlmProvider.Gemini -> config.googleApiKey?.let { GeminiClient(it) }
        LlmProvider.Deepseek -> config.deepseekApiKey?.let { DeepseekClient(it) }
    }

    suspend fun process(rawText: String, projectKeyFallback: String?): Result {
        val normalized = tryNormalize(rawText)
        val spec = FinalFormatParser.parse(normalized)
        val jira = JiraClient(config)

        val story = jira.createStory(spec, projectKeyFallback)
        val subResults = spec.subtasks.map {
            val created = jira.createSubtask(story.key, it)
            SubtaskResult(title = it.title, key = created.key)
        }

        return Result(
            storyTitle = spec.title,
            storyKey = story.key,
            subtasks = subResults
        )
    }

    private suspend fun tryNormalize(input: String): String {
        return if (llm == null) input else try {
            llm.normalizeToFinalFormat(input)
        } catch (e: Exception) {
            // Fallback to input to avoid blocking the flow
            input
        }
    }

    data class Result(
        val storyTitle: String,
        val storyKey: String,
        val subtasks: List<SubtaskResult>
    )
    data class SubtaskResult(val title: String, val key: String) {
        fun link(base: String) = "$base/browse/$key"
    }
}
