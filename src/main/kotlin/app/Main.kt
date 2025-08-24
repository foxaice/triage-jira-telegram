package app

import kotlinx.cli.ArgParser
import kotlinx.cli.ArgType
import kotlinx.cli.default
import kotlinx.cli.required
import triage.Config
import triage.files.FileProcessor
import triage.telegram.TelegramBotRunner

fun main(args: Array<String>) {
    val parser = ArgParser("triage")
    val mode by parser.option(ArgType.String, shortName = "m", fullName = "mode", description = "telegram|file")
        .required()
    val input by parser.option(ArgType.String, shortName = "i", fullName = "input", description = "Path to input file (for --mode=file)")
    val llm by parser.option(ArgType.String, fullName = "llm", description = "LLM provider (gemini|deepseek)").default("gemini")
    val projectKey by parser.option(ArgType.String, fullName = "project-key", description = "Jira project key fallback")
    val dryRun by parser.option(ArgType.Boolean, fullName = "dry-run", description = "Do not call Jira").default(false)
    parser.parse(args)

    // Валидация значений
    if (mode !in listOf("telegram", "file")) {
        error("Invalid mode: $mode. Must be 'telegram' or 'file'")
    }
    if (llm !in listOf("gemini", "deepseek")) {
        error("Invalid llm: $llm. Must be 'gemini' or 'deepseek'")
    }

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
