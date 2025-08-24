package triage.parser

import triage.model.*

object FinalFormatParser {
    private val headerRegex = Regex(
        pattern = """(?s)^\s*СТОРИ:\s*(.+?)\s*\nОПИСАНИЕ:\s*(.+?)\s*\nЭПИК:\s*([A-Z]+-\d+)\s*\nОЦЕНКА:\s*(\d+)\s*SP\s*\nПРИОРИТЕТ:\s*(High|Medium|Low)\s*\n(?:ТИПЫ ПОДЗАДАЧ:.*\n)?ПОДЗАДАЧИ:\s*\n"""
    )

    fun parse(input: String): StorySpec {
        val m = headerRegex.find(input) ?: error("Неверный заголовок спецификации. Ожидаются блоки СТОРИ/ОПИСАНИЕ/ЭПИК/ОЦЕНКА/ПРИОРИТЕТ.")
        val (title, descr, epic, sp, prio) = m.destructured
        val rest = input.substring(m.range.last + 1)

        val subtasks = mutableListOf<SubtaskSpec>()
        var currentDesc: String? = null

        val lines = rest.lines()
        var i = 0
        while (i < lines.size) {
            val line = lines[i].trimEnd()
            if (line.startsWith("-")) {
                // flush previous desc if any
                if (currentDesc != null && subtasks.isNotEmpty()) {
                    val last = subtasks.removeLast()
                    subtasks.add(last.copy(description = currentDesc!!.trim()))
                    currentDesc = null
                }
                val st = parseSubtaskHeader(line.removePrefix("-").trim())
                subtasks.add(st)
            } else if (line.startsWith("  ") || line.startsWith("\t")) {
                currentDesc = ((currentDesc ?: "") + "\n" + line.trim()).trim()
            }
            i++
        }
        if (currentDesc != null && subtasks.isNotEmpty()) {
            val last = subtasks.removeLast()
            subtasks.add(last.copy(description = currentDesc!!.trim()))
        }

        return StorySpec(
            title = title.trim(),
            description = descr.trim(),
            epicKey = epic.trim(),
            storyPoints = sp.toInt(),
            priority = prio.trim(),
            subtasks = subtasks
        )
    }

    private fun parseSubtaskHeader(header: String): SubtaskSpec {
        // [Тип] Название | @исполнитель | разраб: @dev | тестер: @qa | приоритет: High/Medium/Low | X SP
        val type = Regex("""^\[(.+?)]""").find(header)?.groupValues?.get(1)?.trim()
        val withoutType = if (type != null) header.substringAfter("]").trim() else header
        val parts = withoutType.split("|").map { it.trim() }.toMutableList()

        val title = parts.removeAt(0).trim()
        var assignee: String? = null
        var dev: String? = null
        var tester: String? = null
        var prio: String? = null
        var sp: Int? = null

        parts.forEach {
            when {
                it.startsWith("@") -> assignee = it
                it.startsWith("разраб:") || it.startsWith("dev:") -> dev = it.substringAfter(":").trim()
                it.startsWith("тестер:") || it.startsWith("QA:") -> tester = it.substringAfter(":").trim()
                it.startsWith("приоритет:") -> prio = it.substringAfter(":").trim()
                it.endsWith("SP", ignoreCase = true) -> sp = it.substringBefore("SP").trim().toInt()
            }
        }

        return SubtaskSpec(
            type = when (type?.lowercase()) {
                "android" -> SubtaskType.ANDROID
                "ios" -> SubtaskType.IOS
                "qa auto" -> SubtaskType.QA_AUTO
                "sub-task" -> SubtaskType.SUB_TASK
                null -> SubtaskType.SUB_TASK
                else -> SubtaskType.SUB_TASK
            },
            title = title,
            assignee = assignee ?: error("В подзадаче отсутствует обязательный @исполнитель: $header"),
            developer = dev,
            tester = tester,
            priority = prio ?: "Medium",
            storyPoints = sp ?: error("В подзадаче отсутствует оценка SP: $header"),
            description = null
        )
    }
}
