package com.ratiod.portalprobe.logic

import com.ratiod.portalprobe.data.get
import com.ratiod.portalprobe.data.obj
import com.ratiod.portalprobe.data.str
import com.ratiod.portalprobe.data.strOrNull
import com.ratiod.portalprobe.data.truthy
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

// ---- utils/dashboard/timetableLogic.ts ----

fun parseTimetableTime(str: String?): Int {
    if (str.isNullOrEmpty()) return 0
    val parts = str.split(":")
    val h = parts.getOrNull(0)?.trim()?.let { numberJs(it) } ?: Double.NaN
    val m = parts.getOrNull(1)?.trim()?.let { numberJs(it) } ?: Double.NaN
    if (h.isNaN() || m.isNaN()) return 0
    return ((if (h < 7) h + 12 else h) * 60 + m).toInt()
}

/** Number(s): whole string must be numeric (after trim), "" → 0. */
fun numberJs(s: String): Double {
    val t = s.trim()
    if (t.isEmpty()) return 0.0
    return t.toDoubleOrNull() ?: Double.NaN
}

private val SKIP = setOf("and", "of", "to", "in", "for", "with", "a", "an", "the")

/** dashboard/timetableLogic getAcronym (used for schedule cards). */
fun scheduleAcronym(name: String?): String {
    if (name.isNullOrEmpty()) return ""
    val lower = name.lowercase().trim()
    if (lower.contains("database")) return "dbms"
    if (lower.contains("object oriented") || lower.contains("oops")) return "oops"
    if (lower.contains("data structure") || lower.contains("dsa") || lower.contains("daa")) return "dsa"
    if (lower.contains("machine learning")) return "ml"
    if (lower.contains("operating system")) return "os"
    if (lower.contains("artificial intelligence")) return "ai"
    if (lower.contains("internet of things")) return "iot"
    if (lower.contains("design thinking")) return "dtm"
    if (lower.contains("probability") && lower.contains("statistics")) return "p&s"
    if (lower.contains("discrete") && lower.contains("mathematics")) return "dm"
    if (lower.length <= 4) return lower
    val parts = lower.split(Regex("""\s+""")).filter { it !in SKIP }
    if (parts.size == 1) return if (parts[0].length <= 5) parts[0] else parts[0].substring(0, 4)
    val acronym = parts.joinToString("") { if (it.isEmpty()) "" else it[0].toString() }
    return if (acronym.length <= 5) acronym else acronym.substring(0, 5)
}

fun buildCourseMap(data: JsonElement?): Map<String, String> {
    val map = LinkedHashMap<String, String>()
    data["attendance"]?.let { att ->
        (att as? kotlinx.serialization.json.JsonArray)?.forEach { sub ->
            val code = sub["code"].strOrNull
            val title = sub["title"].strOrNull
            if (code != null && title != null) map[code.trim()] = title
        }
    }
    return map
}

fun isPracticalScheduleItem(details: JsonElement?): Boolean {
    val type = (details["type"].strOrNull ?: "").trim().lowercase()
    if (type == "lab" || type == "practical") return true
    if (type == "theory" || type == "lecture") return false
    return (details["slot"].strOrNull ?: "").split(Regex("""[,/\s]+""")).any { Regex("""^P\d*$""", RegexOption.IGNORE_CASE).matches(it) }
}

sealed interface ScheduleEntry { val id: String; val time: String }

data class BreakEntry(override val id: String, val title: String, override val time: String) : ScheduleEntry

data class ClassEntry(
    override val id: String,
    val code: String,
    val courseCode: String,
    val name: String,
    override val time: String,
    val start: String,
    val end: String,
    val minutesStart: Int,
    val minutesEnd: Int,
    val room: String,
    val faculty: String,
    val type: String,
    val slot: String?,
    val isCustom: Boolean,
    val isCurrent: Boolean = false,
    val raw: JsonObject,
) : ScheduleEntry {
    val isPractical get() = type == "lab" || type == "practical"
}

fun daySchedule(schedule: JsonElement?, day: Int): JsonObject? =
    (schedule["Day $day"] ?: schedule["day $day"] ?: schedule["$day"]).obj

fun processSchedule(schedule: JsonElement?, activeDay: Int, dayOrder: Int, courseMap: Map<String, String>): List<ScheduleEntry> {
    val dayClasses = schedule["Day $activeDay"].obj?.values?.toList() ?: emptyList()
    val combined = dayClasses.filter { it is JsonObject && it["time"].truthy }
    val raw = combined.mapIndexed { idx, details ->
        val timeStr = details["time"].str ?: ""
        val (startStr, endStr) = if (timeStr.contains(" - ")) timeStr.split(" - ").let { it[0] to (it.getOrNull(1) ?: "") } else timeStr to timeStr
        val code = details["courseCode"].strOrNull ?: details["course"].strOrNull ?: details["code"].strOrNull ?: "N/A"
        val cleanCode = code.split("-")[0].trim()
        val fullName = courseMap[cleanCode]?.takeIf { it.isNotEmpty() } ?: details["courseTitle"].strOrNull ?: details["name"].strOrNull
            ?: details["course"].strOrNull ?: "Unknown Subject"
        val isLab = isPracticalScheduleItem(details)
        ClassEntry(
            id = details["id"].strOrNull ?: "sch-$activeDay-$idx-$cleanCode",
            code = scheduleAcronym(fullName).ifEmpty { cleanCode },
            courseCode = cleanCode,
            name = fullName.lowercase(),
            time = timeStr,
            start = startStr,
            end = endStr,
            minutesStart = parseTimetableTime(startStr),
            minutesEnd = parseTimetableTime(endStr),
            room = details["room"].strOrNull ?: "TBA",
            faculty = details["faculty"].strOrNull ?: "TBA",
            type = if (isLab) "lab" else "theory",
            slot = details["slot"].str,
            isCustom = details["isCustom"].truthy,
            raw = details as JsonObject,
        )
    }.sortedBy { it.minutesStart }

    val nowM = nowMinutes()
    val isToday = dayOrder == activeDay
    val out = ArrayList<ScheduleEntry>()
    for (i in raw.indices) {
        val c = raw[i]
        out += c.copy(isCurrent = isToday && nowM >= c.minutesStart && nowM < c.minutesEnd)
        if (i < raw.size - 1) {
            val next = raw[i + 1]
            if (next.minutesStart > c.minutesEnd) {
                val gap = next.minutesStart - c.minutesEnd
                out += BreakEntry("break-$activeDay-${c.end}-${next.start}", if (gap >= 40) "lunch break" else "short break", "${c.end} - ${next.start}")
            }
        }
    }
    return out
}

data class DayOverview(val start: String, val end: String, val count: Int)

fun getDayOverview(dayClasses: List<ScheduleEntry>): DayOverview {
    val regular = dayClasses.filterIsInstance<ClassEntry>()
    if (regular.isEmpty()) return DayOverview("--", "--", 0)
    return DayOverview(regular.first().start, regular.last().end, regular.size)
}

// ---- utils/academia/academiaLogic.ts ----

fun parseTimeValues(timeStr: String?): Int {
    if (timeStr.isNullOrEmpty()) return 0
    val clean = timeStr.replace(Regex("""[^\d:]"""), "")
    val parts = clean.split(":")
    var h = parts.getOrNull(0)?.let { numberJs(it) } ?: Double.NaN
    val m = parts.getOrNull(1)?.let { numberJs(it) } ?: Double.NaN
    if (h.isNaN() || m.isNaN()) return 0
    if (h < 7) h += 12
    return (h * 60 + m).toInt()
}

data class SlotStatus(val time: String, val startMinutes: Int, val endMinutes: Int, val raw: JsonObject) {
    val course get() = raw["course"].strOrNull
    val room get() = raw["room"].strOrNull
}

data class ScheduleStatus(val status: String, val nextClass: SlotStatus?, val currentClass: SlotStatus?)

fun getScheduleStatus(schedule: JsonElement?, activeDayOrder: String?): ScheduleStatus {
    val target = if (!activeDayOrder.isNullOrEmpty() && activeDayOrder != "-") activeDayOrder else "1"
    val today = schedule["Day $target"].obj ?: return ScheduleStatus("free", null, null)
    val now = nowMinutes()
    val sorted = today.entries.map { (range, details) ->
        val parts = range.split(" - ")
        SlotStatus(range, parseTimeValues(parts[0]), parseTimeValues(parts.getOrNull(1)), (details as? JsonObject) ?: JsonObject(emptyMap()))
    }.sortedBy { it.startMinutes }
    var current: SlotStatus? = null
    var next: SlotStatus? = null
    for (s in sorted) {
        if (now >= s.startMinutes && now < s.endMinutes) current = s
        else if (now < s.startMinutes && next == null) next = s
    }
    return ScheduleStatus(if (current != null) "busy" else "free", next, current)
}

// ---- utils/timetable/timetableLogic.ts ----

fun getInitialActiveDay(schedule: JsonElement?, isHoliday: Boolean, dayOrder: Int, nextWorkingDayOrder: Int?): Int {
    if (isHoliday) return nextWorkingDayOrder ?: 1
    if (dayOrder in 1..5) {
        val todayData = schedule["Day $dayOrder"].obj ?: JsonObject(emptyMap())
        var lastEnd = 0
        todayData.keys.forEach { time ->
            time.split("-").getOrNull(1)?.let { endStr ->
                val e = parseTimetableTime(endStr)
                if (e > lastEnd) lastEnd = e
            }
        }
        return if (lastEnd > 0 && nowMinutes() >= lastEnd) nextWorkingDayOrder ?: (if (dayOrder < 5) dayOrder + 1 else 1) else dayOrder
    }
    return 1
}

/** The JS object the web passed around for a processed class (getDashboardSchedule's mappedCls). */
fun ClassEntry.toJs(): JsonObject = JsonObject(buildMap {
    put("id", JsonPrimitive(id)); put("code", JsonPrimitive(code)); put("courseCode", JsonPrimitive(courseCode))
    put("name", JsonPrimitive(name)); put("time", JsonPrimitive(time)); put("start", JsonPrimitive(start)); put("end", JsonPrimitive(end))
    put("minutesStart", JsonPrimitive(minutesStart)); put("minutesEnd", JsonPrimitive(minutesEnd))
    put("room", JsonPrimitive(room)); put("faculty", JsonPrimitive(faculty)); put("type", JsonPrimitive(type))
    slot?.let { put("slot", JsonPrimitive(it)) }
    put("isCustom", JsonPrimitive(isCustom)); put("isCurrent", JsonPrimitive(isCurrent)); put("sub", JsonPrimitive(code))
})
