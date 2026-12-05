package com.ratiod.portalprobe.logic

import com.ratiod.portalprobe.data.get
import com.ratiod.portalprobe.data.list
import com.ratiod.portalprobe.data.num
import com.ratiod.portalprobe.data.parseFloatJs
import com.ratiod.portalprobe.data.str
import com.ratiod.portalprobe.data.strOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Port of utils/shared/diffUtils.ts. */
data class AttendanceChange(
    val course: String, val oldPercent: Double, val newPercent: Double, val diff: Double,
    val oldMargin: Int, val newMargin: Int, val isSafe: Boolean, val isPractical: Boolean,
)

data class NewMark(val course: String, val test: String, val score: Double, val max: Double, val isPractical: Boolean)

data class DataDiff(val attendanceChanges: List<AttendanceChange>, val newMarks: List<NewMark>) {
    fun toJson(): JsonObject = JsonObject(mapOf(
        "attendanceChanges" to JsonArray(attendanceChanges.map {
            JsonObject(mapOf("course" to JsonPrimitive(it.course), "oldPercent" to JsonPrimitive(it.oldPercent), "newPercent" to JsonPrimitive(it.newPercent),
                "diff" to JsonPrimitive(it.diff), "oldMargin" to JsonPrimitive(it.oldMargin), "newMargin" to JsonPrimitive(it.newMargin),
                "isSafe" to JsonPrimitive(it.isSafe), "isPractical" to JsonPrimitive(it.isPractical)))
        }),
        "newMarks" to JsonArray(newMarks.map {
            JsonObject(mapOf("course" to JsonPrimitive(it.course), "test" to JsonPrimitive(it.test), "score" to JsonPrimitive(it.score),
                "max" to JsonPrimitive(it.max), "isPractical" to JsonPrimitive(it.isPractical)))
        }),
    ))

    companion object {
        fun fromJson(e: JsonElement?): DataDiff = DataDiff(
            e["attendanceChanges"].list.map {
                AttendanceChange(it["course"].str ?: "", it["oldPercent"].num, it["newPercent"].num, it["diff"].num,
                    it["oldMargin"].num.toInt(), it["newMargin"].num.toInt(), it["isSafe"].str == "true", it["isPractical"].str == "true")
            },
            e["newMarks"].list.map {
                NewMark(it["course"].str ?: "", it["test"].str ?: "", it["score"].num, it["max"].num, it["isPractical"].str == "true")
            },
        )
    }
}

private fun nz(e: JsonElement?): Double = e.num.let { if (it.isNaN()) 0.0 else it }

private fun calculateMargin(present: Double, conducted: Double): Int {
    if (conducted == 0.0) return 0
    val pct = present / conducted * 100
    return if (pct >= 75) Math.floor(present / 0.75 - conducted).toInt() else Math.ceil((0.75 * conducted - present) / 0.25).toInt()
}

private fun norm(s: String?) = (s ?: "").lowercase().replace(Regex("[^a-z0-9]"), "").trim()

private fun prac(e: JsonElement?) = isPracticalLogic(e["type"].strOrNull, e["code"].strOrNull ?: e["courseCode"].strOrNull, e["slot"].strOrNull,
    e["title"].strOrNull ?: e["course"].strOrNull ?: e["courseTitle"].strOrNull, includeProject = false)

private fun firstDefined(e: JsonElement?, vararg keys: String): JsonElement? {
    for (k in keys) { val v = e[k]; if (v != null && v !is JsonNull) return v }
    return null
}

fun compareData(oldData: JsonElement?, newData: JsonElement?): DataDiff? {
    val att = ArrayList<AttendanceChange>()
    val marks = ArrayList<NewMark>()
    if (oldData["attendance"] != null && newData["attendance"] != null) {
        newData["attendance"].list.forEach { n ->
            val code = norm(n["code"].strOrNull)
            val isPrac = prac(n)
            val o = oldData["attendance"].list.firstOrNull { norm(it["code"].strOrNull) == code && prac(it) == isPrac } ?: return@forEach
            val op = parseFloatJs(o["percent"].strOrNull ?: "0")
            val np = parseFloatJs(n["percent"].strOrNull ?: "0")
            if (Math.abs(np - op) > 0.01) {
                att += AttendanceChange(
                    n["title"].strOrNull ?: n["course"].strOrNull ?: n["code"].str ?: "", op, np, np - op,
                    calculateMargin(nz(o["conducted"]) - nz(o["absent"]), nz(o["conducted"])),
                    calculateMargin(nz(n["conducted"]) - nz(n["absent"]), nz(n["conducted"])),
                    np >= 75, isPrac,
                )
            }
        }
    }
    if (oldData["marks"] != null && newData["marks"] != null) {
        newData["marks"].list.forEach { n ->
            val code = norm(n["courseCode"].strOrNull)
            val isPrac = prac(n)
            val o = oldData["marks"].list.firstOrNull { norm(it["courseCode"].strOrNull) == code && prac(it) == isPrac } ?: return@forEach
            val oldAss = o["assessments"].list
            n["assessments"].list.forEach { t ->
                val title = norm(t["title"].strOrNull ?: t["testName"].strOrNull)
                val match = oldAss.firstOrNull { norm(it["title"].strOrNull ?: it["testName"].strOrNull) == title }
                val ns = parseFloatJs(firstDefined(t, "mark", "marks", "obtained").str ?: "0")
                val os = if (match != null) parseFloatJs(firstDefined(match, "mark", "marks", "obtained").str ?: "0") else -1.0
                if (!ns.isNaN() && (os == -1.0 || Math.abs(ns - os) > 0.01)) {
                    marks += NewMark(n["courseTitle"].strOrNull ?: n["title"].strOrNull ?: n["courseCode"].str ?: "",
                        t["title"].strOrNull ?: t["testName"].strOrNull ?: "Test", ns,
                        parseFloatJs(firstDefined(t, "maxMark", "max", "total").str ?: "0"), isPrac)
                }
            }
        }
    }
    return if (att.isEmpty() && marks.isEmpty()) null else DataDiff(att, marks)
}

// ---- utils/academia/profile.ts ----

private fun normProfile(v: String?) = (v ?: "").trim().lowercase().replace(Regex("[^a-z0-9]"), "")

fun isMeaningfulAcademiaName(name: String?, regNo: String? = null, username: String? = null): Boolean {
    val n = normProfile(name)
    if (n.isEmpty() || n in setOf("student", "unknown", "na", "none")) return false
    return listOf(regNo, username).map { normProfile(it) }.filter { it.isNotEmpty() }.none { it == n }
}
