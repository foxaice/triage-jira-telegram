package triage.llm

interface LlmClient {
    /**
     * Normalize arbitrary text about a feature into the strict Final Format (RU).
     * The model must output only the normalized spec.
     */
    suspend fun normalizeToFinalFormat(input: String): String
}
