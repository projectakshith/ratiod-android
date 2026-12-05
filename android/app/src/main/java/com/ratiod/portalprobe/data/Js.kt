package com.ratiod.portalprobe.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Helpers that read loosely-typed JSON with JavaScript semantics, so the
 * ported logic behaves like the TypeScript it came from (`a || b`, parseFloat,
 * String(x) and friends).
 */
val JsonFmt = Json { ignoreUnknownKeys = true; isLenient = true; encodeDefaults = true }

operator fun JsonElement?.get(key: String): JsonElement? = (this as? JsonObject)?.get(key)?.takeIf { it !is JsonNull }

val JsonElement?.obj: JsonObject? get() = this as? JsonObject
val JsonElement?.arr: JsonArray? get() = this as? JsonArray
val JsonElement?.list: List<JsonElement> get() = (this as? JsonArray) ?: emptyList()

/** JS truthiness. */
val JsonElement?.truthy: Boolean
    get() = when (this) {
        null, JsonNull -> false
        is JsonPrimitive -> when {
            isString -> content.isNotEmpty()
            booleanOrNull != null -> booleanOrNull!!
            doubleOrNull != null -> doubleOrNull!!.let { it != 0.0 && !it.isNaN() }
            else -> true
        }
        else -> true
    }

/** String(x) for primitives; null for null/undefined. Objects are "[object Object]" in JS but never needed. */
val JsonElement?.str: String?
    get() = when (this) {
        null, JsonNull -> null
        is JsonPrimitive -> if (isString) content else jsNumberToString(content)
        else -> toString()
    }

/** `x || ""` style: the string value if truthy, else null. */
val JsonElement?.strOrNull: String? get() = if (truthy) str else null

fun jsNumberToString(raw: String): String {
    val d = raw.toDoubleOrNull() ?: return raw
    return jsNum(d)
}

fun jsNum(d: Double): String = when {
    d.isNaN() -> "NaN"
    d == Math.floor(d) && !d.isInfinite() && Math.abs(d) < 1e21 -> d.toLong().toString()
    else -> d.toString()
}

/** parseFloat(String(x)) */
fun parseFloatJs(s: String?): Double {
    if (s == null) return Double.NaN
    val m = Regex("""^\s*[+-]?(\d+\.?\d*|\.\d+)([eE][+-]?\d+)?""").find(s) ?: return when {
        s.trim().startsWith("Infinity") -> Double.POSITIVE_INFINITY
        else -> Double.NaN
    }
    return m.value.trim().toDouble()
}

/** parseInt(String(x)) */
fun parseIntJs(s: String?): Int? {
    if (s == null) return null
    val m = Regex("""^\s*[+-]?\d+""").find(s) ?: return null
    return m.value.trim().toBigInteger().toInt()
}

val JsonElement?.num: Double
    get() = when (this) {
        is JsonPrimitive -> if (isString) parseFloatJs(content) else (doubleOrNull ?: booleanOrNull?.let { if (it) 1.0 else 0.0 } ?: Double.NaN)
        else -> Double.NaN
    }

/** Number(x) || 0 */
val JsonElement?.numOr0: Double get() = num.let { if (it.isNaN()) 0.0 else it }

fun JsonObject.with(vararg pairs: Pair<String, JsonElement?>): JsonObject {
    val m = this.toMutableMap()
    for ((k, v) in pairs) if (v == null) m.remove(k) else m[k] = v
    return JsonObject(m)
}

fun jsonOf(vararg pairs: Pair<String, Any?>): JsonObject = JsonObject(pairs.associate { (k, v) -> k to toJson(v) })

fun toJson(v: Any?): JsonElement = when (v) {
    null -> JsonNull
    is JsonElement -> v
    is String -> JsonPrimitive(v)
    is Number -> JsonPrimitive(v)
    is Boolean -> JsonPrimitive(v)
    is Map<*, *> -> JsonObject(v.entries.associate { (k, x) -> k.toString() to toJson(x) })
    is Iterable<*> -> JsonArray(v.map { toJson(it) })
    else -> JsonPrimitive(v.toString())
}

fun parseJsonOrNull(s: String?): JsonElement? = try {
    if (s == null) null else JsonFmt.parseToJsonElement(s)
} catch (_: Exception) { null }

val JsonObject.isEmptyObj: Boolean get() = isEmpty()
fun JsonElement?.keyCount(): Int = (this as? JsonObject)?.size ?: 0
fun JsonElement?.arrLen(): Int = (this as? JsonArray)?.size ?: 0
val JsonElement?.bool: Boolean get() = (this as? JsonPrimitive)?.booleanOrNull ?: truthy
@Suppress("unused") private val keep = JsonPrimitive("").jsonPrimitive
