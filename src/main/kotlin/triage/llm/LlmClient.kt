package triage.llm

import triage.model.StorySpec

interface LlmClient {
    /**
     * Parse and validate arbitrary text about a feature into StorySpec.
     * The model must validate the format and return a properly structured StorySpec.
     */
    suspend fun parseToStorySpec(input: String): StorySpec
}
