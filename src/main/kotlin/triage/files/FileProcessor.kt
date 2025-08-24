package triage.files

import triage.Agent
import triage.Config
import java.nio.file.Files
import java.nio.file.Paths
import kotlinx.coroutines.runBlocking

class FileProcessor(private val config: Config) {
    fun process(path: String): String = runBlocking {
        val content = Files.readString(Paths.get(path))
        val agent = Agent(config)
        val result = agent.process(content, config.projectKeyFallback)
        buildString {
            appendLine("Story: ${result.storyKey}")
            result.subtasks.forEach { appendLine("- ${it.key} ${it.title}") }
            appendLine("Links: ${config.jiraBaseUrl}/browse/${result.storyKey}")
        }
    }
}
