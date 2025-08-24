package app

import kotlinx.cli.*
import triage.Agent
import triage.Config
import triage.files.FileProcessor
import triage.telegram.TelegramBotRunner

fun main(args: Array<String>) {
    val parser = ArgParser("triage")
    val mode by parser.option(ArgType.Choice(listOf("telegram","file")), shortName = "m", fullName = "mode", description = "telegram|file")
        .required()
    val input by parser.option(ArgType.String, shortName = "i", fullName = "input", description = "Path to input file (for --mode=file)")
    val llm by parser.option(ArgType.Choice(listOf("gemini","deepseek")), fullName = "llm", description = "LLM provider").default("gemini")
    val projectKey by parser.option(ArgType.String, fullName = "project-key", description = "Jira project key fallback")
    val dryRun by parser.option(ArgType.Boolean, fullName = "dry-run", description = "Do not call Jira").default(false)
    parser.parse(args)

    val config = Config.fromEnv(llmPreferred = llm, projectKeyFallback = projectKey, dryRun = dryRun)

    when (mode) {
        "telegram" -> TelegramBotRunner(config).run()
        "file" -> {
            val path = input ?: error("--input is required for --mode=file")
            val output = FileProcessor(config).process(path)
            println(output)
        }
    }
}
