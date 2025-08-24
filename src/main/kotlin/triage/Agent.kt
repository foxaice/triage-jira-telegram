package triage

import triage.jira.JiraClient
import triage.llm.DeepseekClient
import triage.llm.GeminiClient
import triage.llm.LlmClient
import triage.model.StorySpec

class Agent(private val config: Config) {
    private val llm: LlmClient? = when (config.llmProvider) {
        LlmProvider.Gemini -> config.googleApiKey?.let { GeminiClient(it) }
        LlmProvider.Deepseek -> config.deepseekApiKey?.let { DeepseekClient(it) }
    }

    suspend fun process(rawText: String, projectKeyFallback: String?): Result {
        val spec = tryParseWithLlm(rawText) ?: throw IllegalArgumentException("LLM is not configured and cannot parse the input")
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

    private suspend fun tryParseWithLlm(input: String): StorySpec? {
        return if (llm == null) null else try {
            llm.parseToStorySpec(input)
        } catch (e: Exception) {
            throw IllegalArgumentException("Failed to parse input with LLM: ${e.message}", e)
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
