package triage.parser

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject

fun Any?.toJsonElement(): JsonElement = when (this) {
    null -> JsonNull
    is JsonElement -> this
    is String -> JsonPrimitive(this)
    is Number -> JsonPrimitive(this)
    is Boolean -> JsonPrimitive(this)
    is Map<*, *> -> buildJsonObject {
        for ((k, v) in this@toJsonElement) if (k is String) put(k, v.toJsonElement())
    }
    is Pair<*,*> -> mapOf(this).toJsonElement()

    is Iterable<*> -> buildJsonArray { this@toJsonElement.forEach { add(it.toJsonElement()) } }
    is Array<*> -> buildJsonArray { for (e in this@toJsonElement) add(e.toJsonElement()) }
    is Enum<*> -> JsonPrimitive(this.name)
    else -> error("Unsupported value type: ${this::class.qualifiedName}")
}

fun Map<String, Any?>.toJsonObject(): JsonObject =
    buildJsonObject { for ((k, v) in this@toJsonObject) put(k, v.toJsonElement()) }

fun Map<String, Any?>.toJsonMap(): Map<String, JsonElement> = this.mapValues { (_, v) -> v.toJsonElement() }

fun String.extractJsonFromMarkdown(): String {
    // Удаляем markdown разметку для JSON блока
    val jsonBlockRegex = "```json\\s*([\\s\\S]*?)\\s*```".toRegex()
    val match = jsonBlockRegex.find(this)
    return match?.groupValues?.get(1)?.trim() ?: this.trim()
}