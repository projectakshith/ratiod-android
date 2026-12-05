package com.ratiod.portalprobe.logic

import com.ratiod.portalprobe.data.get
import com.ratiod.portalprobe.data.list
import com.ratiod.portalprobe.data.num
import com.ratiod.portalprobe.data.obj
import com.ratiod.portalprobe.data.str
import com.ratiod.portalprobe.data.strOrNull
import com.ratiod.portalprobe.data.truthy
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import java.time.LocalDate

/** Port of utils/attendance/attendanceLogic.ts. */

enum class PredictAction(val id: String) { Leave("leave"), Attend("attend"), Od("od") }

data class AttendanceSubject(
    val id: String,
    val title: String,
    val code: String,
    val percentage: String,
    val conducted: Int,
    val present: Int,
    val badge: String,
    val tagline: String,
    val slot: String,
    val isPractical: Boolean,
    val isPortal: Boolean,
    val type: String,
) {
    val pctValue: Double get() = parseFloatOr0(percentage)
}

data class AttStatus(val value: Int?, val label: String, val safe: Boolean)

data class Prediction(val pct: Double, val status: AttStatus, val sessionsAffected: Boolean)

data class ProcessedSubject(
    val subject: AttendanceSubject,
    val predConducted: Int,
    val predPresent: Int,
    val pred: Prediction,
)

private fun norm(s: String?) = (s ?: "").lowercase().replace(Regex("[^a-z0-9]"), "").trim()
fun parseFloatOr0(s: String?): Double = com.ratiod.portalprobe.data.parseFloatJs(s).let { if (it.isNaN()) 0.0 else it }
private fun parseIntOr0(e: JsonElement?): Int {
    val s = e.str ?: "0"
    return com.ratiod.portalprobe.data.parseIntJs(s.ifEmpty { "0" }) ?: 0
}

/** attendanceLogic getAcronym (simple first-letter acronym). */
fun attendanceAcronym(name: String?): String {
    if (name.isNullOrEmpty()) return ""
    val skip = setOf("and", "of", "to", "in", "for", "with", "a", "an", "the")
    return name.lowercase().split(Regex("""\s+""")).filter { it.isNotEmpty() && it !in skip }.joinToString("") { it[0].toString() }
}

fun getEffectiveSchedule(data: JsonElement?, schedule: JsonElement?): JsonElement? =
    schedule ?: data["timetable"] ?: data["schedule"] ?: data["time_table"] ?: JsonObject(emptyMap())

fun getBaseAttendance(raw: JsonElement?, isPortalData: Boolean = false): List<AttendanceSubject> {
    val list = raw as? kotlinx.serialization.json.JsonArray ?: return emptyList()
    return list.mapIndexed { index, subject ->
        val pct = parseFloatOr0(subject["percent"].strOrNull ?: "0")
        val category = if (pct < 75) "cooked" else if (pct >= 85) "safe" else "danger"
        val title = subject["title"].strOrNull ?: subject["courseTitle"].strOrNull ?: "Unknown Subject"
        val slot = (subject["slot"].strOrNull ?: "").uppercase()
        val code = (subject["code"].strOrNull ?: "").trim()
        val isPortal = subject["isPortal"].truthy || isPortalData
        val cat = if (isPortal) "Theory" else (subject["category"].strOrNull ?: "").trim().ifEmpty {
            if (slot.startsWith("P") || slot.startsWith("L")) "Practical" else "Theory"
        }
        val conducted = parseIntOr0(subject["conducted"])
        AttendanceSubject(
            id = "${norm(code)}_${norm(cat)}_$index",
            title = title,
            code = code,
            percentage = subject["percent"].strOrNull ?: "0",
            conducted = conducted,
            present = conducted - parseIntOr0(subject["absent"]),
            badge = category,
            tagline = FlavorText.pick(FlavorText.header[category] ?: FlavorText.header.getValue("danger")).lowercase(),
            slot = if (isPortal) "" else slot,
            isPractical = !isPortal && cat.lowercase() == "practical",
            isPortal = isPortal,
            type = cat,
        )
    }.sortedBy { it.pctValue }
}

data class OverallStats(val pct: Double, val badge: String, val tagline: String)

fun getOverallStats(subjects: List<ProcessedSubject>): OverallStats {
    if (subjects.isEmpty()) return OverallStats(0.0, "safe", "all good")
    var cond = 0
    var pres = 0
    subjects.forEach { cond += it.predConducted; pres += it.predPresent }
    val pct = if (cond == 0) subjects.sumOf { it.pred.pct } / subjects.size else pres.toDouble() / cond * 100
    val cat = if (pct < 75) "cooked" else if (pct >= 85) "safe" else "danger"
    val tagline = when (cat) { "cooked" -> "academic comeback needed"; "danger" -> "treading on thin ice"; else -> "you're doing great" }
    return OverallStats(pct, cat, tagline)
}

fun getStatus(pct: Double, conducted: Int, present: Int): AttStatus {
    if (conducted == 0) return AttStatus(null, "margin", pct >= 75)
    if (pct >= 75) {
        val margin = Math.floor((present - 0.75 * conducted) / 0.75).toInt()
        return AttStatus(maxOf(0, margin), "margin", true)
    }
    var needed = 0
    while (conducted + needed > 0 && (present + needed).toDouble() / (conducted + needed) * 100 < 75) needed++
    return AttStatus(needed, "recover", false)
}

private fun calculateSessions(range: String?): Int {
    if (range.isNullOrEmpty() || !range.contains("-")) return 1
    val parts = range.split("-").map { it.trim() }
    val diff = parseTimeValues(parts[0]) - parseTimeValues(parts.getOrNull(1))
    if (-diff <= 0) return 1
    return maxOf(1, Math.round(-diff / 50.0).toInt())
}

private fun codeMatch(aCode: String, clsCode: String) =
    aCode == clsCode || (aCode.isNotEmpty() && clsCode.isNotEmpty() && (aCode.contains(clsCode) || clsCode.contains(aCode)))

fun matchAttendance(target: JsonElement?, list: List<AttendanceSubject>): AttendanceSubject? {
    if (target == null || list.isEmpty()) return null
    val clsCode = (target["courseCode"].strOrNull ?: target["code"].strOrNull ?: "").trim().lowercase()
    val clsType = (target["type"].strOrNull ?: "Theory").trim().lowercase()
    val clsName = (target["name"].strOrNull ?: "").trim().lowercase().replace(Regex("[^a-z0-9]"), "")
    fun nm(a: AttendanceSubject): Boolean {
        val t = a.title.trim().lowercase().replace(Regex("[^a-z0-9]"), "")
        return t == clsName || (t.isNotEmpty() && clsName.isNotEmpty() && (t.contains(clsName) || clsName.contains(t)))
    }
    list.firstOrNull { a ->
        (codeMatch(a.code.trim().lowercase(), clsCode) || nm(a)) && a.type.trim().lowercase() == clsType
    }?.let { return it }
    return list.firstOrNull { a -> codeMatch(a.code.trim().lowercase(), clsCode) || nm(a) }
}

data class Impact(var conducted: Int = 0, var present: Int = 0, var pastOdCredit: Int = 0)

private fun dayClassesFor(schedule: JsonElement?, order: Int): JsonObject? = daySchedule(schedule, order)

private fun orderOf(ev: CalEvent): Int? {
    val raw = ev.order
    if (raw.isEmpty() || raw == "-") return null
    return parseIntPrefix(raw)
}

fun getImpactMap(
    selected: Map<String, PredictAction>,
    calendar: List<CalEvent>,
    schedule: JsonElement?,
    base: List<AttendanceSubject>,
    cancellations: CancellationMap = emptyMap(),
): Map<String, Impact> {
    val impact = HashMap<String, Impact>()
    if (calendar.isEmpty() || (schedule as? JsonObject).isNullOrEmpty()) return impact
    if (selected.isEmpty()) return impact
    val todayObj = today()
    val toSimulate = LinkedHashSet(selected.keys)
    val leaves = selected.filterValues { it == PredictAction.Leave }.keys.sorted()
    if (leaves.isNotEmpty()) {
        val end = parseCalendarDate(leaves.last())
        var d = todayObj
        while (end != null && !d.isAfter(end)) { toSimulate += d.key(); d = d.plusDays(1) }
    }
    val byKey = calendar.associateBy { it.date.key() }
    for (dateStr in toSimulate) {
        val info = byKey[dateStr] ?: continue
        val orderNum = orderOf(info) ?: continue
        val dayClasses = dayClassesFor(schedule, orderNum) ?: continue
        val action = selected[dateStr]
        val dObj = parseCalendarDate(dateStr) ?: continue
        val isPast = dObj.isBefore(todayObj)
        for ((range, cls) in dayClasses) {
            if (cls !is JsonObject) continue
            if (isClassCancelled(cancellations, cls, orderNum, dObj, range)) continue
            val subj = matchAttendance(cls, base) ?: continue
            val w = calculateSessions(range)
            val imp = impact.getOrPut(subj.id) { Impact() }
            if (action == PredictAction.Od && isPast) imp.pastOdCredit += w
            else {
                imp.conducted += w
                if (action == PredictAction.Od || action == PredictAction.Attend || action == null) imp.present += w
            }
        }
    }
    return impact
}

fun getRecoveryDate(
    subject: AttendanceSubject?,
    calendar: List<CalEvent>,
    schedule: JsonElement?,
    selected: Map<String, PredictAction> = emptyMap(),
    cancellations: CancellationMap = emptyMap(),
): LocalDate? {
    if (subject == null) return null
    var present = subject.present
    var conducted = subject.conducted
    val todayD = today()
    val byKey = calendar.associateBy { it.date.key() }
    for ((dateStr, type) in selected) {
        if (type != PredictAction.Od) continue
        val dObj = parseCalendarDate(dateStr) ?: continue
        if (!dObj.isBefore(todayD)) continue
        val info = byKey[dateStr] ?: continue
        val order = orderOf(info) ?: continue
        val dayClasses = dayClassesFor(schedule, order) ?: continue
        for ((range, cls) in dayClasses) {
            if (cls !is JsonObject) continue
            if (isClassCancelled(cancellations, cls, order, dObj, range)) continue
            if (matchAttendance(cls, listOf(subject)) != null || cls["id"].str == subject.id) present += calculateSessions(range)
        }
    }
    val sorted = calendar.filter { !it.date.isBefore(todayD) }.sortedBy { it.date }
    sorted.forEachIndexed { idx, day ->
        val order = orderOf(day)
        if (order != null) {
            val dayClasses = dayClassesFor(schedule, order)
            if (dayClasses != null) {
                val action = selected[day.date.key()]
                for ((range, cls) in dayClasses) {
                    if (cls !is JsonObject) continue
                    if (isClassCancelled(cancellations, cls, order, day.date, range)) continue
                    if (matchAttendance(cls, listOf(subject)) != null || cls["id"].str == subject.id) {
                        val w = calculateSessions(range)
                        conducted += w
                        if (action == PredictAction.Attend || action == PredictAction.Od || action == null) present += w
                    }
                }
            }
        }
        if (conducted > 0 && present.toDouble() / conducted * 100 >= 75) return day.date
        if (idx > 150) return null
    }
    return null
}

fun getProcessedList(base: List<AttendanceSubject>, impact: Map<String, Impact>, predictMode: Boolean): List<ProcessedSubject> {
    val list = base.map { s ->
        val imp = impact[s.id] ?: Impact()
        val maxAbsent = maxOf(0, s.conducted - s.present)
        val odCredit = minOf(imp.pastOdCredit, maxAbsent)
        val curPresent = s.present + odCredit
        val newConducted = s.conducted + imp.conducted
        val newPresent = minOf(curPresent + imp.present, newConducted)
        val newPct = if (newConducted == 0) s.pctValue else newPresent.toDouble() / newConducted * 100
        ProcessedSubject(s, newConducted, newPresent, Prediction(newPct, getStatus(newPct, newConducted, newPresent), imp.conducted > 0 || imp.present > 0 || odCredit > 0))
    }
    return if (predictMode) {
        list.sortedByDescending { p -> if (!p.pred.status.safe) (p.pred.status.value ?: 0) + 1000 else -(p.pred.status.value ?: 0) }
    } else {
        list.sortedWith(compareBy<ProcessedSubject> { it.subject.pctValue }.thenBy { it.subject.conducted })
    }
}

// ---- academiaLogic overall / critical ----

fun calculateOverallAttendance(att: JsonElement?): Int {
    val list = att.list
    if (list.isEmpty()) return 0
    val cond = list.sumOf { it["conducted"].num.let { n -> if (n.isNaN()) 0.0 else n } }
    val abs = list.sumOf { it["absent"].num.let { n -> if (n.isNaN()) 0.0 else n } }
    return if (cond == 0.0) Math.round(list.sumOf { parseFloatOr0(it["percent"].strOrNull ?: "0") } / list.size).toInt()
    else Math.round((cond - abs) / cond * 100).toInt()
}

/** academiaLogic.getCriticalAttendance — subjects under 75%, in input order. */
fun getCriticalAttendance(att: JsonElement?): List<JsonObject> = att.list.mapNotNull { s ->
    val o = s.obj ?: return@mapNotNull null
    val conducted = o["conducted"].num
    val present = conducted - o["absent"].num
    val pct = if (conducted == 0.0) 0.0 else present / conducted * 100
    if (pct < 75) o else null
}
