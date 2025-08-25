package triage.files

import triage.Agent
import triage.Config
import java.nio.file.Files
import java.nio.file.Paths
import kotlinx.coroutines.runBlocking
import kotlin.text.substringBefore

class FileProcessor(private val config: Config) {
    fun process(path: String): String = runBlocking {
        val content = Files.readString(Paths.get(path))
        val agent = Agent(config)
        val result = agent.process(content, config.projectKeyFallback)

        val projectKey= result.storyKey.substringBefore("-")
        fun String.secret() = this.toSecret(projectKey)

        buildString {
            appendLine("Story: ${result.storyKey.secret()}")
            result.subtasks.forEach { appendLine("- ${it.key.secret()} ${it.title}") }
            appendLine("Links: \${jiraBaseUrl}/browse/${result.storyKey.secret()}")
        }
    }

    private fun String.toSecret(projectKey: String): String {
        return this.replace(projectKey, "****")
    }
}
