package com.ratiod.portalprobe.logic

import com.ratiod.portalprobe.data.get
import com.ratiod.portalprobe.data.list
import com.ratiod.portalprobe.data.parseFloatJs
import com.ratiod.portalprobe.data.parseIntJs
import com.ratiod.portalprobe.data.str
import com.ratiod.portalprobe.data.strOrNull
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

/** Port of utils/marks/marksLogic.ts. */

val gradePoints = mapOf("O" to 10, "A+" to 9, "A" to 8, "B+" to 7, "B" to 6, "C" to 5, "F" to 0, "U" to 0, "W" to 0, "I" to 0)

data class Grade(val label: String, val min: Int)

val GRADES = listOf(Grade("O", 91), Grade("A+", 81), Grade("A", 71), Grade("B+", 61), Grade("B", 56), Grade("C", 50))

fun getGrade(score: Double): String = when {
    score >= 91 -> "O"; score >= 81 -> "A+"; score >= 71 -> "A"; score >= 61 -> "B+"; score >= 56 -> "B"; score >= 50 -> "C"; else -> "F"
}

fun marksAcronym(name: String?): String {
    if (name.isNullOrEmpty()) return ""
    val lower = name.lowercase().trim()
    if (lower.contains("internet of things")) return "iot"
    if (lower.contains("design thinking")) return "dtm"
    val skip = setOf("and", "of", "to", "in", "for", "with", "a", "an", "the")
    val parts = lower.split(Regex("""\s+""")).filter { it !in skip }
    if (parts.size == 1 && parts[0].length <= 5) return parts[0]
    return parts.joinToString("") { if (it.isEmpty()) "" else it[0].toString() }
}

private fun normalize(s: String?) = (s ?: "").lowercase().replace(Regex("[^a-z0-9]"), "").trim()

fun isPracticalLogic(type: String?, code: String?, slot: String?, title: String?, includeProject: Boolean = true): Boolean {
    val t = normalize(type); val c = normalize(code); val s = normalize(slot); val ti = normalize(title)
    return t.contains("practical") || t.contains("lab") || (includeProject && t.contains("project")) ||
        c.contains("-p") || s.contains("p") || ti.contains("lab") || ti.contains("practical") ||
        (includeProject && ti.contains("project")) || (s.isNotEmpty() && s.uppercase().contains("LAB"))
}

data class Assessment(val title: String, val got: Double, val max: Double)

data class MarkSubject(
    val id: String,
    val title: String,
    val code: String,
    val shortName: String,
    val type: String,
    val totalGot: Double,
    val totalMax: Double,
    val percentage: Double,
    val isNA: Boolean,
    val assessments: List<Assessment>,
    val testName: String,
    val displayScore: String,
    val status: String,
    val badge: String,
    val isPractical: Boolean,
    val credits: Int,
)

private fun first(e: JsonElement?, vararg keys: String): JsonElement? {
    for (k in keys) { val v = e?.let { it[k] }; if (v != null && v !is JsonNull) return v }
    return null
}

fun processAndSortMarks(rawMarks: JsonElement?, courseMap: Map<String, String>): List<MarkSubject> {
    return rawMarks.list.mapIndexed { index, subject ->
        val assessments = subject["assessments"].list.mapNotNull { ass ->
            val title = ass["title"].strOrNull ?: ass["testName"].strOrNull ?: ass["name"].strOrNull ?: "Test"
            if (title.lowercase().contains("total")) return@mapNotNull null
            val markStr = first(ass, "mark", "score", "obtained", "marks").str ?: "0"
            var got: Double
            var max = parseFloatJs(first(ass, "maxMark", "max", "total").str ?: "0").let { if (it.isNaN()) 0.0 else it }
            if (markStr.contains("/")) {
                val p = markStr.split("/")
                got = parseFloatJs(p[0]).let { if (it.isNaN()) 0.0 else it }
                max = parseFloatJs(p.getOrNull(1)).let { if (it.isNaN() || it == 0.0) max else it }
            } else got = parseFloatJs(markStr).let { if (it.isNaN()) 0.0 else it }
            if (max == 0.0 || max == 100.0) {
                val lt = title.lowercase()
                if (Regex("ct[- ]?1|ct[- ]?2|ct[- ]?3|cycle test").containsMatchIn(lt)) max = 15.0
                else if (lt.contains("quiz") || lt.contains("assign")) max = 5.0
            }
            Assessment(title, got, max)
        }
        val perf = subject["performance"].strOrNull ?: "N/A"
        val isNA = perf == "N/A" || perf == "." || perf == ""
        var got = 0.0
        var max = 0.0
        val aGot = assessments.sumOf { it.got }
        val aMax = assessments.sumOf { it.max }
        if (!isNA && perf.contains("/")) {
            val p = perf.split("/")
            got = parseFloatJs(p[0]).let { if (it.isNaN()) 0.0 else it }
            max = parseFloatJs(p.getOrNull(1)).let { if (it.isNaN()) 0.0 else it }
        } else if (!isNA) {
            got = parseFloatJs(perf).let { if (it.isNaN()) 0.0 else it }
            max = 100.0
        }
        if (aMax > 0 && (aMax > max || max == 100.0)) { got = aGot; max = aMax }
        val actualNA = (isNA || max == 0.0) && assessments.isEmpty()
        val pct = if (max > 0) got / max * 100 else 0.0
        val cleanCode = (subject["courseCode"].strOrNull ?: "").trim()
        val title = courseMap[cleanCode]?.takeIf { it.isNotEmpty() } ?: subject["courseTitle"].strOrNull ?: cleanCode.ifEmpty { null } ?: "Unknown Subject"
        var status = "neutral"
        var badge = "pending"
        if (!actualNA && max > 0) {
            status = getMarkLevel(pct)
            badge = when (status) { "safe" -> "safe"; "danger" -> "low"; else -> "critical" }
        }
        val type = subject["type"].strOrNull ?: "Theory"
        val practical = isPracticalLogic(subject["type"].str, subject["code"].str ?: subject["courseCode"].str ?: subject["id"].str,
            subject["slot"].str, subject["title"].str ?: subject["course"].str ?: subject["courseTitle"].str)
        val creditsRaw = listOf("credits", "credit", "course_credit", "cr", "courseCredit", "credit_points")
            .firstNotNullOfOrNull { subject[it].strOrNull } ?: "0"
        MarkSubject(
            id = "$cleanCode-$type-$index",
            title = title, code = cleanCode, shortName = marksAcronym(title),
            type = if (practical) "Practical" else "Theory",
            totalGot = got, totalMax = if (max == 0.0) 60.0 else max, percentage = pct, isNA = actualNA,
            assessments = assessments, testName = assessments.lastOrNull()?.title ?: "total",
            displayScore = if (actualNA) "N/A" else com.ratiod.portalprobe.data.jsNum(got),
            status = status, badge = badge, isPractical = practical, credits = parseIntJs(creditsRaw) ?: 0,
        )
    }.sortedWith { a, b ->
        when {
            a.isNA && !b.isNA -> 1
            !a.isNA && b.isNA -> -1
            else -> b.percentage.compareTo(a.percentage)
        }
    }
}

fun getMarkLevel(pct: Double): String = if (pct < 50) "cooked" else if (pct < 75) "danger" else "safe"

data class BestAchievable(val best: Grade, val maxPossibleTotal: Double, val isOImpossible: Boolean, val lostMarks: Double)

fun calculateBestAchievableGrade(current: Double, totalInternalMax: Double = 60.0): BestAchievable {
    val lost = maxOf(0.0, totalInternalMax - current)
    val maxTotal = 100 - lost
    return BestAchievable(GRADES.firstOrNull { maxTotal >= it.min } ?: Grade("F", 0), maxTotal, maxTotal < 91, lost)
}

fun getInitialTargetGrades(subjects: List<MarkSubject>): Map<String, Int> {
    val out = LinkedHashMap<String, Int>()
    subjects.forEach { s ->
        if (s.isNA) return@forEach
        val tm = s.totalMax
        val internalOnly = tm > 60
        val maxRemaining = if (internalOnly) maxOf(0.0, 100 - tm) else maxOf(0.0, 60 - tm)
        val maxTotal = s.totalGot + maxRemaining + (if (internalOnly) 0 else 40)
        out[s.id] = GRADES.firstOrNull { maxTotal >= it.min }?.min ?: 50
    }
    return out
}

data class SemNeeded(val semRequiredOutOfMax: Double, val maxExternal: Int, val isCooked: Boolean, val isInternalOnly: Boolean)

fun calculateSemMarksNeeded(target: Int, internals: Double, expected: Double, isPractical: Boolean, totalMax: Double = 0.0): SemNeeded {
    val internalOnly = totalMax > 60
    val needed = maxOf(0.0, target - (internals + expected))
    if (internalOnly) return SemNeeded(0.0, 0, needed > maxOf(0.0, 100 - totalMax), true)
    val maxExternal = if (isPractical) 40 else 75
    return SemNeeded(needed / 40 * maxExternal, maxExternal, needed > 40, false)
}

fun calculatePredictedGpa(subjects: List<MarkSubject>, targets: Map<String, Int>, ignored: Collection<String>): String {
    if (subjects.isEmpty()) return "0.00"
    var points = 0.0
    var credits = 0
    subjects.forEach { s ->
        if (s.id in ignored || s.isNA) return@forEach
        val c = s.credits
        val grade = targets[s.id]?.let { t -> GRADES.firstOrNull { it.min == t }?.label ?: "O" } ?: run {
            val maxTotal = s.totalGot + maxOf(0.0, 60 - s.totalMax) + 40
            val bestMin = GRADES.firstOrNull { maxTotal >= it.min }?.min ?: 50
            GRADES.firstOrNull { it.min == bestMin }?.label ?: "O"
        }
        points += c * (gradePoints[grade] ?: 0)
        credits += c
    }
    return if (credits == 0) "0.00" else String.format(java.util.Locale.US, "%.2f", points / credits)
}

fun getActiveSubject(sorted: List<MarkSubject>, selectedId: String?): MarkSubject? =
    if (selectedId == null) sorted.firstOrNull() else sorted.firstOrNull { it.id == selectedId } ?: sorted.firstOrNull()
