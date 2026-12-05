package com.ratiod.portalprobe.logic

import com.ratiod.portalprobe.data.Storage
import com.ratiod.portalprobe.data.get
import com.ratiod.portalprobe.data.obj
import com.ratiod.portalprobe.data.str
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** utils/timetable/timetableLogic.ts handleAdd/DeleteCustomLogic + useAcademiaData mergeSchedule. */
object CustomClasses {
    const val KEY = "ratio_custom_classes"
    const val EVENT = "custom_classes_updated"

    fun load(): JsonObject = Storage.getJson(KEY).obj ?: JsonObject(emptyMap())

    fun add(newSub: String, newRoom: String, startTime: String, endTime: String, newType: String, activeDay: Int): Boolean {
        if (newSub.isBlank() || newRoom.isBlank() || startTime.isEmpty() || endTime.isEmpty()) return false
        val current = load()
        val item = JsonObject(mapOf(
            "id" to JsonPrimitive("custom-${System.currentTimeMillis()}"),
            "code" to JsonPrimitive(newSub),
            "courseTitle" to JsonPrimitive(newSub),
            "course" to JsonPrimitive(newSub),
            "time" to JsonPrimitive("$startTime - $endTime"),
            "room" to JsonPrimitive(newRoom),
            "faculty" to JsonPrimitive("user added"),
            "slot" to JsonPrimitive(if (newType == "lab") "P1" else "A1"),
            "type" to JsonPrimitive(newType),
            "isCustom" to JsonPrimitive(true),
        ))
        val existing = (current["$activeDay"] as? JsonArray) ?: JsonArray(emptyList())
        val updated = JsonObject(current + ("$activeDay" to JsonArray(existing + item)))
        Storage.setJson(KEY, updated)
        Storage.emit(EVENT)
        return true
    }

    fun delete(day: Int, timeStr: String): Boolean {
        val current = load()
        val list = current["$day"] as? JsonArray ?: return false
        val updated = JsonObject(current + ("$day" to JsonArray(list.filter { it["time"].str != timeStr })))
        Storage.setJson(KEY, updated)
        Storage.emit(EVENT)
        return true
    }

    /** Overlay custom classes on the fetched timetable (Day N → time → slot). */
    fun merge(schedule: JsonElement?): JsonObject {
        val merged = LinkedHashMap<String, JsonElement>((schedule as? JsonObject) ?: emptyMap())
        for ((dayNum, classes) in load()) {
            val dayKey = "Day $dayNum"
            val day = LinkedHashMap<String, JsonElement>(merged[dayKey].obj ?: emptyMap())
            (classes as? JsonArray)?.forEach { cls ->
                val t = cls["time"].str
                if (t != null) day[t] = cls
            }
            merged[dayKey] = JsonObject(day)
        }
        return JsonObject(merged)
    }
}
