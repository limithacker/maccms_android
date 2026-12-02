package com.biubiu.vodcms.data.remote

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** 宽松 JSON：清洗字符串里的裸控制字符，再做 lenient 解析。 */
object JsonIn {

    val json = Json {
        isLenient = true
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    fun sanitize(input: String): String {
        val sb = StringBuilder(input.length)
        var inString = false
        var escaped = false
        for (c in input) {
            if (inString) {
                when {
                    escaped -> { sb.append(c); escaped = false }
                    c == '\\' -> { sb.append(c); escaped = true }
                    c == '"' -> { sb.append(c); inString = false }
                    c == '\n' -> sb.append("\\n")
                    c == '\r' -> sb.append("\\r")
                    c == '\t' -> sb.append("\\t")
                    c.code < 0x20 -> sb.append(' ')
                    else -> sb.append(c)
                }
            } else {
                if (c == '"') inString = true
                sb.append(c)
            }
        }
        return sb.toString()
    }

    fun parse(text: String): JsonElement? = try {
        json.parseToJsonElement(sanitize(text.trim()))
    } catch (e: Exception) {
        null
    }

    fun parseObject(text: String): JsonObject? = parse(text) as? JsonObject
    fun parseArray(text: String): JsonArray? = parse(text) as? JsonArray
}

fun JsonObject.str(key: String): String {
    val e = this[key] ?: return ""
    if (e is JsonNull) return ""
    return (e as? JsonPrimitive)?.contentOrNull ?: ""
}

fun JsonObject.int(key: String): Int? {
    val e = this[key] ?: return null
    if (e is JsonNull) return null
    val p = e as? JsonPrimitive ?: return null
    return p.contentOrNull?.toIntOrNull()
}

fun JsonObject.bool(key: String): Boolean {
    val e = this[key] ?: return false
    val p = e as? JsonPrimitive ?: return false
    return p.contentOrNull?.toBooleanStrictOrNull() ?: false
}
