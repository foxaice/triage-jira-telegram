package triage.telegram

import triage.Agent
import triage.Config
import com.github.kotlintelegrambot.Bot
import com.github.kotlintelegrambot.dispatch
import com.github.kotlintelegrambot.dispatcher.command
import com.github.kotlintelegrambot.dispatcher.document
import com.github.kotlintelegrambot.dispatcher.text
import com.github.kotlintelegrambot.entities.ChatId
import com.github.kotlintelegrambot.entities.ParseMode
import com.github.kotlintelegrambot.logging.LogLevel as TelegramLogLevel
import io.ktor.client.*
import io.ktor.client.call.body
import io.ktor.client.engine.apache.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.plugins.logging.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Paths

class TelegramBotRunner(private val config: Config) {

    private val http = HttpClient(Apache) {
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        install(Logging) { level = io.ktor.client.plugins.logging.LogLevel.INFO }
    }

    @Serializable
    data class GetFileResp(val ok: Boolean, val result: TgFile?)
    @Serializable
    data class TgFile(val file_id: String, val file_unique_id: String? = null, val file_path: String? = null)

    fun run() {
        val token = config.telegramToken ?: error("TELEGRAM_BOT_TOKEN not set")
        val bot = Bot.Builder().apply {
            this.token = token
            this.logLevel = TelegramLogLevel.Network.Body
            dispatch {
                command("start") {
                    bot.sendMessage(chatId = ChatId.fromId(message.chat.id), text = welcomeText(), parseMode = ParseMode.MARKDOWN)
                }
                command("ping") {
                    bot.sendMessage(chatId = ChatId.fromId(message.chat.id), text = "pong")
                }
                // Also accept plain text for convenience
                text {
                    handleSpec(bot, message.chat.id, text)
                }
                document {
                    val fileId = message.document?.fileId ?: error("No document found")
                    val text = kotlinx.coroutines.runBlocking { downloadTextFile(token, fileId) }
                    handleSpec(bot, message.chat.id, text)
                }
            }
        }.build()

        bot.startPolling()
    }

    private fun welcomeText() = """Пришлите текстовый файл со спецификацией (RU) в *финальном формате*. 
Бот создаст Story + Sub-tasks в Jira и вернёт ссылки.
""".trimIndent()

    private fun mdEscape(s: String) = s
        .replace("_", "\\_")
        .replace("*", "\\*")
        .replace("[", "\\[")
        .replace("`", "\\`")

    private fun renderResult(r: Agent.Result): String {
        val storyUrl = "${config.jiraBaseUrl}/browse/${r.storyKey}"
        val sb = StringBuilder()
        sb.appendLine("*Создано:* [${mdEscape(r.storyTitle)}]($storyUrl) — `${r.storyKey}`")
        sb.appendLine()
        sb.appendLine("*Подзадачи:*")
        r.subtasks.forEachIndexed { idx, st ->
            val link = st.link(config.jiraBaseUrl)
            sb.appendLine("${idx+1}. [${mdEscape(st.title)}]($link) — `${st.key}`")
        }
        return sb.toString().trim()
    }

    private fun handleSpec(bot: Bot, chatId: Long, text: String) {
        val agent = Agent(config)
        kotlinx.coroutines.runBlocking {
            try {
                val result = agent.process(text, config.projectKeyFallback)
                bot.sendMessage(chatId = ChatId.fromId(chatId), text = renderResult(result), parseMode = ParseMode.MARKDOWN)
            } catch (e: Exception) {
                bot.sendMessage(chatId = ChatId.fromId(chatId), text = "Ошибка: ${e.message}")
            }
        }
    }

    private suspend fun downloadTextFile(token: String, fileId: String): String {
        val getFileUrl = "https://api.telegram.org/bot${token}/getFile?file_id=${fileId}"
        val meta: GetFileResp = http.get(getFileUrl).body<GetFileResp>()
        val path = meta.result?.file_path ?: error("Не удалось получить file_path для файла")
        val fileUrl = "https://api.telegram.org/file/bot${token}/${path}"
        val bytes: ByteArray = http.get(fileUrl).body<ByteArray>()
        return bytes.toString(Charsets.UTF_8)
    }
}
