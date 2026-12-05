package com.ratiod.portalprobe.logic

import com.ratiod.portalprobe.data.Storage
import com.ratiod.portalprobe.data.get
import com.ratiod.portalprobe.data.str
import com.ratiod.portalprobe.data.strOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import java.time.LocalDate

/** Port of utils/timetable/classCancellations.ts + hooks/useClassCancellations.ts. */
data class CancellationRule(val dayOrders: List<Int> = emptyList(), val dates: List<String> = emptyList())

typealias CancellationMap = Map<String, CancellationRule>

private fun courseOf(slot: JsonElement?): String =
    (slot["courseCode"].strOrNull ?: slot["code"].strOrNull ?: slot["course"].strOrNull ?: slot["name"].strOrNull
        ?: slot["id"].strOrNull ?: "unknown").split("-")[0].trim().lowercase()

private fun slotOf(slot: JsonElement?): String = (slot["slot"].strOrNull ?: "").trim().uppercase().replace(Regex("""\s+"""), "")

fun cancellationKey(slot: JsonElement?, timeRange: String? = null): String {
    val classSlot = slotOf(slot)
    val occurrence = classSlot.ifEmpty { (timeRange?.takeIf { it.isNotEmpty() } ?: slot["time"].strOrNull ?: slot["id"].strOrNull ?: "unknown").trim() }
    return "${courseOf(slot)}|$occurrence"
}

fun previousCancellationKey(slot: JsonElement?): String {
    val classSlot = slotOf(slot)
    return "${courseOf(slot)}|${classSlot.ifEmpty { (slot["time"].strOrNull ?: slot["id"].strOrNull ?: "unknown").trim() }}"
}

fun legacyCancellationKeys(slot: JsonElement?, timeRange: String? = null): List<String> {
    val time = (timeRange?.takeIf { it.isNotEmpty() } ?: slot["time"].strOrNull ?: slot["id"].strOrNull ?: "unknown").trim()
    val titleAcronyms = listOf("courseTitle", "title", "name", "course")
        .mapNotNull { (slot[it] as? JsonPrimitive)?.takeIf { p -> p.isString && p.content.isNotBlank() }?.content }
        .map { scheduleAcronym(it) }
    val candidates = listOf("code", "courseCode", "course", "name", "id").map { slot[it].str } + titleAcronyms
    return candidates.filterNotNull().filter { it.trim().isNotEmpty() }.map { "${it.trim()}|$time" }.distinct()
}

private fun uniqueDayOrders(v: JsonElement?): List<Int> =
    (v as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.let { p -> p.doubleOrNull ?: p.content.toDoubleOrNull() } }
        ?.filter { it == Math.floor(it) && it in 1.0..5.0 }?.map { it.toInt() }?.distinct()?.sorted() ?: emptyList()

private val DATE_RE = Regex("""^\d{4}-\d{2}-\d{2}$""")

private fun uniqueDates(v: JsonElement?): List<String> =
    (v as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content }
        ?.filter { DATE_RE.matches(it) }?.distinct()?.sorted() ?: emptyList()

fun normalizeRule(v: JsonElement?): CancellationRule =
    if (v is JsonArray) CancellationRule(uniqueDayOrders(v)) else CancellationRule(uniqueDayOrders(v["dayOrders"]), uniqueDates(v["dates"]))

fun normalizeCancellationMap(v: JsonElement?): CancellationMap =
    (v as? JsonObject)?.mapValues { (_, rule) -> normalizeRule(rule) } ?: emptyMap()

fun getCancellationRule(map: CancellationMap, slot: JsonElement?, timeRange: String? = null): CancellationRule =
    map[cancellationKey(slot, timeRange)] ?: legacyCancellationKeys(slot, timeRange).firstNotNullOfOrNull { map[it] } ?: CancellationRule()

fun hasCancellationRule(map: CancellationMap, slot: JsonElement?, timeRange: String? = null): Boolean =
    map.containsKey(cancellationKey(slot, timeRange)) || legacyCancellationKeys(slot, timeRange).any { map.containsKey(it) }

fun isClassCancelled(map: CancellationMap, slot: JsonElement?, dayOrder: Int?, date: LocalDate?, timeRange: String? = null): Boolean {
    val rule = getCancellationRule(map, slot, timeRange)
    return (dayOrder != null && dayOrder in rule.dayOrders) || (date != null && date.key() in rule.dates)
}

object ClassCancellations {
    const val KEY = "ratio_cancelled_classes"
    const val EVENT = "class_cancellations_updated"

    fun load(): CancellationMap = normalizeCancellationMap(Storage.getJson(KEY))

    fun save(slot: JsonElement?, rule: CancellationRule) {
        val next = load().toMutableMap()
        val key = cancellationKey(slot)
        legacyCancellationKeys(slot).forEach { next.remove(it) }
        next.remove(previousCancellationKey(slot))
        val dayOrders = rule.dayOrders.filter { it in 1..5 }.distinct().sorted()
        val dates = rule.dates.filter { DATE_RE.matches(it) }.distinct().sorted()
        if (dayOrders.isNotEmpty() || dates.isNotEmpty()) next[key] = CancellationRule(dayOrders, dates) else next.remove(key)
        val json = JsonObject(next.mapValues { (_, r) ->
            JsonObject(mapOf("dayOrders" to JsonArray(r.dayOrders.map { JsonPrimitive(it) }), "dates" to JsonArray(r.dates.map { JsonPrimitive(it) })))
        })
        Storage.setJson(KEY, json)
        Storage.emit(EVENT)
    }
}

// ---- utils/timetable/calendarSchedule.ts ----

data class CalendarScheduleItem(val id: String, val name: String, val room: String, val slot: String, val type: String, val time: String, val cancelled: Boolean)

private fun timeToMinutes(v: String): Int? {
    val m = Regex("""(\d{1,2}):(\d{2})""").find(v) ?: return null
    var h = m.groupValues[1].toInt()
    if (h < 7) h += 12
    return h * 60 + m.groupValues[2].toInt()
}

fun getCalendarScheduleItems(schedule: JsonElement?, rawDayOrder: String?, cancellations: CancellationMap, date: LocalDate?): List<CalendarScheduleItem> {
    val dayOrder = parseIntPrefix(rawDayOrder ?: "") ?: return emptyList()
    if (dayOrder !in 1..5) return emptyList()
    val day = daySchedule(schedule, dayOrder) ?: JsonObject(emptyMap())
    data class Row(val key: String, val start: String, val end: String, val sm: Int?, val em: Int?, val name: String, val room: String, val slot: String, val type: String, val cancelled: Boolean)
    val rows = day.entries.filter { (_, s) -> s is JsonObject && s["type"].str != "break" }.map { (range, s) ->
        val time = s["time"].strOrNull ?: range
        val parts = time.split(Regex("""\s+-\s+"""))
        val start = parts.getOrNull(0) ?: time
        val end = parts.getOrNull(1) ?: time
        Row(
            key = (s["courseCode"].strOrNull ?: s["code"].strOrNull ?: s["course"].strOrNull ?: s["name"].strOrNull ?: "class").trim().lowercase(),
            start = start, end = end, sm = timeToMinutes(start), em = timeToMinutes(end),
            name = s["courseTitle"].strOrNull ?: s["name"].strOrNull ?: s["course"].strOrNull ?: s["code"].strOrNull ?: "Class",
            room = s["room"].strOrNull ?: "TBA", slot = s["slot"].strOrNull ?: "", type = s["type"].strOrNull ?: "theory",
            cancelled = isClassCancelled(cancellations, s, dayOrder, date, range),
        )
    }.sortedBy { it.sm ?: 0 }

    data class Acc(var item: CalendarScheduleItem, val key: String, var endMinutes: Int?)
    val items = ArrayList<Acc>()
    for (r in rows) {
        val prev = items.lastOrNull()
        if (prev != null && prev.key == r.key && prev.item.room == r.room && prev.item.slot == r.slot && prev.item.cancelled == r.cancelled &&
            prev.endMinutes != null && prev.endMinutes == r.sm) {
            prev.item = prev.item.copy(time = "${prev.item.time.split(" - ")[0]} - ${r.end}")
            prev.endMinutes = r.em
            continue
        }
        items += Acc(CalendarScheduleItem("${r.key}-${r.start}", r.name, r.room, r.slot, r.type, "${r.start} - ${r.end}", r.cancelled), r.key, r.em)
    }
    return items.map { it.item }
}

fun parseIntPrefix(s: String): Int? = Regex("""^\s*[+-]?\d+""").find(s)?.value?.trim()?.toIntOrNull()
