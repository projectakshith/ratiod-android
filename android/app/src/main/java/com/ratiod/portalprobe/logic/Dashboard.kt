package com.ratiod.portalprobe.logic

import kotlinx.serialization.json.JsonElement
import java.time.LocalDate

// ---- utils/dashboard/dashboardLogic.ts ----

data class GridCell(val id: String, val active: Boolean, val cls: ClassEntry? = null)

data class DashboardSchedule(val standardGrid: List<GridCell>, val extraGrid: List<GridCell>)

private val TARGET_STARTS = intArrayOf(480, 530, 580, 635, 690, 745, 800, 855, 905, 955)

fun getDashboardSchedule(schedule: JsonElement?, selectedDay: Int, currentDayOrder: Int, courseMap: Map<String, String>): DashboardSchedule {
    val processed = processSchedule(schedule, selectedDay, currentDayOrder, courseMap)
    val std = MutableList(10) { GridCell("std-empty-$it", false) }
    val ext = ArrayList<GridCell>()
    processed.forEachIndexed { i, e ->
        val cls = e as? ClassEntry ?: return@forEachIndexed
        var closest = -1
        var minDiff = 9999
        for (j in 0 until 10) {
            val diff = Math.abs(cls.minutesStart - TARGET_STARTS[j])
            if (diff <= 35 && diff < minDiff) { closest = j; minDiff = diff }
        }
        if (closest != -1 && !std[closest].active) std[closest] = GridCell("std-active-$closest", true, cls)
        else ext += GridCell("ext-${cls.time}-$i", true, cls)
    }
    return DashboardSchedule(std, ext)
}

data class StatusLogic(val currentClass: ClassEntry?, val nextClass: ClassEntry?, val isLastClass: Boolean, val realDayToTrack: Int)

fun getStatusLogic(schedule: JsonElement?, todayOrder: Int, currentDayOrder: Int, courseMap: Map<String, String>, isHoliday: Boolean, calendar: List<CalEvent>): StatusLogic {
    val isFutureTrack = isHoliday || todayOrder != currentDayOrder
    val processedToday = processSchedule(schedule, todayOrder, currentDayOrder, courseMap)
    val nowM = if (isFutureTrack) 0 else nowMinutes()
    val active = processedToday.filterIsInstance<ClassEntry>()
    var curr: ClassEntry? = null
    var nxt: ClassEntry? = null
    for (c in active) {
        if (!isFutureTrack && nowM >= c.minutesStart && nowM < c.minutesEnd) curr = c
        else if (c.minutesStart > nowM && nxt == null) nxt = c
    }
    var tracked = todayOrder
    if (nxt == null && !isHoliday) {
        val todayDate = today()
        val future = calendar.filter { ev -> ev.date.isAfter(todayDate) && (ev.orderNum ?: 0) in 1..5 }.sortedBy { it.date }
        if (future.isNotEmpty()) {
            val nextDay = future[0].orderNum!!
            val activeNext = processSchedule(schedule, nextDay, currentDayOrder, courseMap).filterIsInstance<ClassEntry>()
            if (activeNext.isNotEmpty()) {
                nxt = activeNext[0]
                tracked = nextDay
            }
        }
    }
    return StatusLogic(curr, nxt, curr != null && nxt == null, tracked)
}

// ---- utils/dashboard/dashboardDisplayedDate.ts ----

fun getDashboardDisplayedDate(calendar: List<CalEvent>, selectedDay: Int, currentDayOrder: Int, isHoliday: Boolean, todayValue: LocalDate = today()): LocalDate? {
    if (!isHoliday && selectedDay == currentDayOrder) return todayValue
    return calendar.filter { !it.date.isBefore(todayValue) && (it.order.trim().toDoubleOrNull()?.toInt() ?: -1) == selectedDay && it.order.trim().toDoubleOrNull() != null }
        .minByOrNull { it.date }?.date
}

// ---- utils/dashboard/calendarLogic.ts ----

data class CalendarSlot(
    val isPadding: Boolean,
    val key: String,
    val day: Int = 0,
    val date: LocalDate? = null,
    val isSelected: Boolean = false,
    val isToday: Boolean = false,
    val isPast: Boolean = false,
    val isDayHoliday: Boolean = false,
    val dayOrder: String? = null,
    val isDayExam: Boolean = false,
)

fun getCalendarGrid(year: Int, month: Int, events: Map<LocalDate, CalEvent>, selected: LocalDate, todayZero: LocalDate): List<CalendarSlot> {
    val first = LocalDate.of(year, month, 1)
    val slots = ArrayList<CalendarSlot>()
    repeat(first.jsDay) { slots += CalendarSlot(true, "prev-$it") }
    for (d in 1..first.lengthOfMonth()) {
        val date = LocalDate.of(year, month, d)
        val ev = events[date]
        val dayOrder = ev?.order?.takeIf { it.isNotEmpty() && it != "-" }
        val weekend = date.jsDay == 0 || date.jsDay == 6
        slots += CalendarSlot(
            isPadding = false, key = "day-$d", day = d, date = date,
            isSelected = date == selected, isToday = date == today(), isPast = date.isBefore(todayZero),
            isDayHoliday = (ev?.description?.lowercase()?.contains("holiday") == true) || (weekend && dayOrder == null),
            dayOrder = dayOrder, isDayExam = ev?.type == "exam",
        )
    }
    return slots
}

data class CalendarDisplay(val pill: String, val bigText: String, val label: String, val infoMain: String, val infoSub: String)

fun getCalendarDisplay(selected: LocalDate, isExam: Boolean, hasOrder: Boolean, isHoliday: Boolean, ev: CalEvent?): CalendarDisplay {
    val dayNum = selected.dayOfMonth.toString().padStart(2, '0')
    val weekday = selected.weekdayLong().lowercase()
    val month = selected.monthShort().lowercase()
    return when {
        isExam -> {
            val parts = (ev?.description?.takeIf { it.isNotEmpty() } ?: "Test Scheduled").split(":")
            CalendarDisplay(
                weekday,
                ev?.order?.takeIf { it.isNotEmpty() }?.padStart(2, '0') ?: dayNum,
                "day order",
                parts.getOrNull(0)?.trim()?.takeIf { it.isNotEmpty() } ?: "Test",
                parts.drop(1).joinToString(":").trim().ifEmpty { ev?.description?.takeIf { it.isNotEmpty() } ?: "Exam Day" },
            )
        }
        hasOrder -> CalendarDisplay(weekday, ev?.order?.padStart(2, '0') ?: "", "day order", "$month $dayNum", "Regular Classes")
        isHoliday -> CalendarDisplay(weekday, dayNum, "holiday", "$month $dayNum", ev?.description?.takeIf { it.isNotEmpty() } ?: "Take a break")
        else -> CalendarDisplay(weekday, dayNum, "date", "$month $dayNum", "No schedule")
    }
}
