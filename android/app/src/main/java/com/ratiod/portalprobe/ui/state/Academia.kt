package com.ratiod.portalprobe.ui.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.ratiod.portalprobe.data.AppState
import com.ratiod.portalprobe.data.Storage
import com.ratiod.portalprobe.data.get
import com.ratiod.portalprobe.data.str
import com.ratiod.portalprobe.logic.CalEvent
import com.ratiod.portalprobe.logic.CustomClasses
import com.ratiod.portalprobe.logic.buildCourseMap
import com.ratiod.portalprobe.logic.calculateOverallAttendance
import com.ratiod.portalprobe.logic.getDashboardDisplayedDate
import com.ratiod.portalprobe.logic.nowMinutes
import com.ratiod.portalprobe.logic.parseTimeValues
import com.ratiod.portalprobe.logic.processAndSortMarks
import com.ratiod.portalprobe.logic.today
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import java.time.LocalDate

/** Recomposes whenever one of the named window events fires (window.addEventListener). */
@Composable
fun rememberEventTick(vararg events: String): Int {
    var tick by remember { mutableIntStateOf(0) }
    val key = events.joinToString(",")
    LaunchedEffect(key) {
        Storage.changes.filter { it in events || it == "*" }.collect { tick++ }
    }
    return tick
}

/** A clock that ticks every [periodMs] (the web's setInterval re-renders). */
@Composable
fun rememberMinuteTick(periodMs: Long = 60_000): Int {
    val s by produceState(0) { while (true) { delay(periodMs); value++ } }
    return s
}

/** hooks/useAcademiaData.ts */
class Academia(
    val effectiveSchedule: JsonObject,
    val effectiveDayOrder: String,
    val calendar: List<CalEvent>,
    val overallAttendance: Int,
    val overallMarks: Int,
    val courseMap: Map<String, String>,
)

@Composable
fun rememberAcademia(data: JsonObject?): Academia {
    val tick = rememberEventTick(CustomClasses.EVENT)
    val calendar = AppState.calendar
    return remember(data, tick, calendar) {
        val merged = CustomClasses.merge(data["schedule"] ?: JsonObject(emptyMap()))
        val now = today()
        val todayEntry = calendar.firstOrNull { it.date == now }
        val order = if (todayEntry != null && todayEntry.order.isNotEmpty() && todayEntry.order != "-") todayEntry.order
            else data["dayOrder"].str?.takeIf { it.isNotEmpty() } ?: "1"
        val courseMap = buildCourseMap(data)
        val valid = processAndSortMarks(data["marks"], courseMap).filter { !it.isNA }
        val overallMarks = if (valid.isEmpty()) 0 else Math.round(valid.sumOf { it.percentage } / valid.size).toInt()
        Academia(merged, order, calendar, calculateOverallAttendance(data["attendance"]), overallMarks, courseMap)
    }
}

/** hooks/useDashboardCalendar.ts */
class DashboardCalendar(
    val currentDayOrder: Int,
    val isHoliday: Boolean,
    val nextWorkingDayOrder: Int?,
    val isTomorrowHoliday: Boolean,
    selected: State<Int>,
    private val setSelected: (Int) -> Unit,
) {
    val selectedDay by selected
    fun switchDay(prev: Boolean) {
        val p = selectedDay
        setSelected(if (prev) (if (p > 1) p - 1 else 5) else (if (p < 5) p + 1 else 1))
    }
    fun selectedDayDate(calendar: List<CalEvent>): LocalDate? =
        getDashboardDisplayedDate(calendar, selectedDay, currentDayOrder, isHoliday)
}

private fun jsParseInt(s: String?): Int? = s?.trim()?.let { Regex("""^[+-]?\d+""").find(it)?.value?.toIntOrNull() }

@Composable
fun rememberDashboardCalendar(academia: Academia, data: JsonObject?): DashboardCalendar {
    val calendar = academia.calendar
    val now = today()
    // the web matched on date+month only
    val todayEntry = calendar.firstOrNull { it.date.dayOfMonth == now.dayOfMonth && it.date.monthValue == now.monthValue }
    val currentStr = todayEntry?.order?.takeIf { it.isNotEmpty() } ?: data["dayOrder"].str?.takeIf { it.isNotEmpty() } ?: "-"
    val currentDayOrder = jsParseInt(currentStr) ?: 0
    val isHoliday = currentStr.isEmpty() || currentStr == "-" || currentStr == "0" || currentDayOrder == 0

    val nextWorking = remember(calendar) {
        calendar.filter { it.date.isAfter(now) }.sortedBy { it.date }
            .firstNotNullOfOrNull { ev -> jsParseInt(ev.order)?.takeIf { it in 1..5 } }
    }

    val schedule: JsonElement = academia.effectiveSchedule
    fun lastEndToday(byKey: Boolean): Int {
        val today = schedule["Day $currentDayOrder"] as? JsonObject ?: return 0
        var last = 0
        if (byKey) today.keys.forEach { r -> r.split(" - ").getOrNull(1)?.let { last = maxOf(last, parseTimeValues(it)) } }
        else today.values.forEach { item -> (item["time"].str ?: "").split("-").getOrNull(1)?.let { last = maxOf(last, parseTimeValues(it)) } }
        return last
    }

    val isTodayFinished = isHoliday || (schedule["Day $currentDayOrder"] == null) || nowMinutes() >= lastEndToday(true)
    val isTomorrowHoliday = if (!isTodayFinished) false else {
        val tomorrow = now.plusDays(1)
        val e = calendar.firstOrNull { it.date == tomorrow }
        e == null || e.order == "-" || e.order == "0" || e.description.lowercase().contains("holiday")
    }

    val selected = remember {
        val initial = if (isHoliday) nextWorking ?: 1 else {
            val lastEnd = lastEndToday(false)
            if (lastEnd > 0 && nowMinutes() >= lastEnd) nextWorking ?: (if (currentDayOrder < 5) currentDayOrder + 1 else 1)
            else currentDayOrder
        }
        mutableStateOf(initial)
    }
    return DashboardCalendar(currentDayOrder, isHoliday, nextWorking, isTomorrowHoliday, selected) { selected.value = it }
}

/** hooks/useDashboardAlerts.ts */
data class DashAlert(val id: String, val title: String, val desc: String, val type: String, val date: String)

fun dashboardAlerts(calendar: List<CalEvent>, isTargetAudience: Boolean): Pair<List<DashAlert>, List<DashAlert>> {
    val now = today()
    fun enIN(d: LocalDate) = "${d.dayOfMonth}/${d.monthValue}/${d.year}"
    val exams = calendar.filter { !it.date.isBefore(now) && it.type == "exam" && isTargetAudience }.sortedBy { it.date }.take(2)
        .mapIndexed { i, ev -> DashAlert("exam-$i", "Assessment", ev.description, "exam", enIN(ev.date)) }
    val breaks = calendar.filter { it.date.isAfter(now) && it.description.lowercase().contains("holiday") }.sortedBy { it.date }.take(2)
        .mapIndexed { i, ev -> DashAlert("holiday-$i", "Upcoming Break", ev.description, "holiday", enIN(ev.date)) }
    return exams to breaks
}
