package com.ratiod.portalprobe.logic

import android.content.Context
import com.ratiod.portalprobe.data.JsonFmt
import com.ratiod.portalprobe.data.get
import com.ratiod.portalprobe.data.list
import com.ratiod.portalprobe.data.str
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** One row of assets/calendar_data.json. */
data class CalEvent(
    val date: LocalDate,
    val rawDate: String,
    val day: String,
    val order: String,
    val description: String,
    val type: String?,
) {
    /** `ev.dayOrder || ev.day_order || ev.order` — the json only ever has `order`. */
    val dayOrder: String get() = order
    /** AppContext marks these; the json never uses "Holiday"/"Sunday" as an order. */
    val isHoliday: Boolean get() = order == "Holiday" || order == "Sunday"
    val orderNum: Int? get() = order.trim().toIntOrNull() ?: Regex("""^\d+""").find(order.trim())?.value?.toIntOrNull()
}

object AcademicCalendar {
    @Volatile private var cached: List<CalEvent>? = null

    fun load(context: Context): List<CalEvent> {
        cached?.let { return it }
        val text = context.assets.open("calendar_data.json").bufferedReader().use { it.readText() }
        val parsed = JsonFmt.parseToJsonElement(text).list.mapNotNull { e ->
            val raw = e["date"].str ?: return@mapNotNull null
            val date = parseCalendarDate(raw) ?: return@mapNotNull null
            CalEvent(date, raw, e["day"].str ?: "", e["order"].str ?: "", e["description"].str ?: "", e["type"].str)
        }
        cached = parsed
        return parsed
    }

    val events: List<CalEvent> get() = cached ?: emptyList()
}

private val MONTHS = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")

/** Parses "01 Dec 2026" (what new Date() does with the json dates) and "2026-12-01". */
fun parseCalendarDate(raw: String): LocalDate? {
    val s = raw.trim()
    Regex("""^(\d{1,2})\s+([A-Za-z]{3})[A-Za-z]*\s+(\d{4})$""").find(s)?.let { m ->
        val month = MONTHS.indexOf(m.groupValues[2].lowercase())
        if (month < 0) return null
        return runCatching { LocalDate.of(m.groupValues[3].toInt(), month + 1, m.groupValues[1].toInt()) }.getOrNull()
    }
    Regex("""^(\d{4})-(\d{2})-(\d{2})""").find(s)?.let { m ->
        return runCatching { LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt()) }.getOrNull()
    }
    return null
}

fun today(): LocalDate = LocalDate.now()
fun nowMinutes(): Int = LocalTime.now().let { it.hour * 60 + it.minute }
fun now(): LocalDateTime = LocalDateTime.now()

/** `${y}-${mm}-${dd}` */
fun LocalDate.key(): String = format(DateTimeFormatter.ISO_LOCAL_DATE)

fun LocalDate.weekdayLong(): String = dayOfWeek.getDisplayName(TextStyle.FULL, Locale.US)
fun LocalDate.weekdayShort(): String = dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.US)
fun LocalDate.monthShort(): String = month.getDisplayName(TextStyle.SHORT, Locale.US)
fun LocalDate.monthLong(): String = month.getDisplayName(TextStyle.FULL, Locale.US)
/** JS Date.getDay(): 0 = Sunday. */
val LocalDate.jsDay: Int get() = dayOfWeek.value % 7
/** toLocaleDateString("en-IN") → d/m/yyyy */
fun LocalDate.enIN(): String = "${dayOfMonth}/${monthValue}/${year}"
