package com.ratiod.portalprobe.ui.minimal

import com.ratiod.portalprobe.ui.brutal.Neon

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ratiod.portalprobe.data.get
import com.ratiod.portalprobe.data.str
import com.ratiod.portalprobe.logic.CalEvent
import com.ratiod.portalprobe.logic.CalendarScheduleItem
import com.ratiod.portalprobe.logic.CalendarSlot
import com.ratiod.portalprobe.logic.ClassCancellations
import com.ratiod.portalprobe.logic.getCalendarDisplay
import com.ratiod.portalprobe.logic.getCalendarGrid
import com.ratiod.portalprobe.logic.getCalendarScheduleItems
import com.ratiod.portalprobe.logic.jsDay
import com.ratiod.portalprobe.logic.today
import com.ratiod.portalprobe.ui.LocalBottomChrome
import com.ratiod.portalprobe.ui.common.Bezier
import com.ratiod.portalprobe.ui.common.Haptics
import com.ratiod.portalprobe.ui.common.entrance
import com.ratiod.portalprobe.ui.common.glass
import com.ratiod.portalprobe.ui.common.pressTap
import com.ratiod.portalprobe.ui.common.tap
import com.ratiod.portalprobe.ui.icons.Lucide
import com.ratiod.portalprobe.ui.icons.LucideIcon
import com.ratiod.portalprobe.ui.state.rememberAcademia
import com.ratiod.portalprobe.ui.state.rememberEventTick
import com.ratiod.portalprobe.ui.theme.Case
import com.ratiod.portalprobe.ui.theme.FontRole
import com.ratiod.portalprobe.ui.theme.R8
import com.ratiod.portalprobe.ui.theme.Txt
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.serialization.json.JsonObject
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

private val HolidayDot = Color(0xFFFF4D4D)

private fun calItem(i: Int) = Modifier.entrance(10 + 20 * i, yFrom = -20f, yDurationMs = 400, opacityDurationMs = 400, opacityEasing = Bezier)

/** themes/minimalist/calendar/Calendar.tsx + hooks/useCalendarData.ts */
@Composable
fun MinimalCalendar(data: JsonObject?, onOpenTimetable: () -> Unit) {
    val c = R8.colors
    val academia = rememberAcademia(data)
    val chrome = LocalBottomChrome.current
    val isTargetAudience = (data["profile"]["dept"].str ?: "").lowercase().contains("computer science and engineering") &&
        data["profile"]["semester"].str == "4"

    var viewMonth by remember { mutableStateOf(YearMonth.now()) }
    var selected by remember { mutableStateOf(today()) }
    var lastTap by remember { mutableStateOf<LocalDate?>(null) }
    var showCard by remember { mutableStateOf(false) }

    val events = remember(academia.calendar, isTargetAudience) {
        academia.calendar.associate { ev -> ev.date to if (ev.type == "exam" && !isTargetAudience) ev.copy(type = "regular") else ev }
    }
    val current: CalEvent? = events[selected]
    val hasOrder = current != null && current.order.isNotEmpty() && current.order != "-"
    val isExam = current?.type == "exam"
    val weekend = selected.jsDay == 0 || selected.jsDay == 6
    val isHoliday = current?.description?.lowercase()?.contains("holiday") == true || (weekend && !hasOrder)
    val display = getCalendarDisplay(selected, isExam, hasOrder, isHoliday, current)
    val grid = getCalendarGrid(viewMonth.year, viewMonth.monthValue, events, selected, today())
    val monthTitle = viewMonth.month.getDisplayName(TextStyle.FULL, Locale.US) + " " + viewMonth.year

    val cTick = rememberEventTick(ClassCancellations.EVENT)
    val cancellations = remember(cTick) { ClassCancellations.load() }
    val scheduleItems = remember(academia.effectiveSchedule, current, cancellations, selected) {
        getCalendarScheduleItems(academia.effectiveSchedule, current?.order, cancellations, selected)
    }

    fun resetTap() { lastTap = null; showCard = false }
    fun onDate(d: LocalDate) {
        if (lastTap == d && selected == d) showCard = true else { lastTap = d; showCard = false }
        selected = d
        Haptics.selection()
    }

    // getCalendarTheme
    val headerBg = when { isExam -> c.accent; isHoliday -> c.secondary; else -> c.surface }
    val headerFg = if (isExam || isHoliday) c.bg else c.text
    val headerBorder = if (isExam || isHoliday) Color.Transparent else c.subtle
    val pillBg = if (!isExam && !isHoliday && hasOrder) c.primary else c.bgAlpha
    val bg by animateColorAsState(headerBg, tween(500), label = "hbg")
    val fg by animateColorAsState(headerFg, tween(500), label = "hfg")
    val border by animateColorAsState(headerBorder, tween(500), label = "hbd")

    val haze = rememberHazeState()
    Box(Modifier.fillMaxSize().background(c.bg)) {
        Column(
            Modifier.fillMaxSize().hazeSource(haze).verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 32.dp, bottom = chrome + 100.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            // header card
            val hs = RoundedCornerShape(32.dp)
            Column(calItem(0).fillMaxWidth().shadow(1.dp, hs).clip(hs).background(bg).border(1.5.dp, border, hs).padding(24.dp)) {
                Row(Modifier.clip(CircleShape).background(pillBg).padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LucideIcon(Lucide.Calendar, fg, size = 16.dp)
                    Txt(display.pill, 14f, fg, weight = FontWeight.Bold, tracking = 0.1f, case = Case.Upper)
                }
                Row(Modifier.fillMaxWidth().padding(top = 32.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    Column {
                        Txt(display.label, 13f, fg, Modifier.padding(start = 4.dp, bottom = 8.dp).alpha(0.7f), weight = FontWeight.Bold, tracking = 0.2f, case = Case.Upper, softWrap = false)
                        Txt(display.bigText, 112f, fg, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, leading = 0.75f, softWrap = false)
                    }
                    Column(Modifier.weight(1f).padding(start = 8.dp, bottom = 6.dp)) {
                        Txt(display.infoMain, 32f, fg, Modifier.padding(bottom = 12.dp), weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.1f, leading = 1f, case = Case.Upper)
                        val multi = display.infoSub.contains("/")
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            display.infoSub.split(" / ").forEach { s ->
                                Row(Modifier.alpha(0.9f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (multi) Box(Modifier.padding(top = 8.dp).size(4.dp).clip(CircleShape).background(fg.copy(alpha = 0.5f)))
                                    Txt(s.trim(), 16f, fg, weight = FontWeight.Bold, tracking = 0.025f, leading = 1.375f, case = Case.Lower)
                                }
                            }
                        }
                    }
                }
            }

            // month grid card
            val gs = RoundedCornerShape(32.dp)
            Column(calItem(1).fillMaxWidth().shadow(1.dp, gs).clip(gs).background(c.surface).border(1.5.dp, c.subtle, gs).padding(20.dp)) {
                Row(Modifier.fillMaxWidth().padding(bottom = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                    Txt(monthTitle, 20f, c.text, Modifier.weight(1f).padding(start = 8.dp), weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.1f, case = Case.Upper,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MonthButton(Lucide.ChevronLeft, c.card, c.text, 20) { resetTap(); Haptics.light(); viewMonth = viewMonth.minusMonths(1) }
                        MonthButton(Lucide.Target, Color.Transparent, c.bg, 18) { resetTap(); Haptics.light(); viewMonth = YearMonth.now(); selected = today() }
                        MonthButton(Lucide.ChevronRight, c.card, c.text, 20) { resetTap(); Haptics.light(); viewMonth = viewMonth.plusMonths(1) }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("s", "m", "t", "w", "t", "f", "s").forEach { d ->
                        Txt(d, 12f, c.muted, Modifier.weight(1f), weight = FontWeight.Bold, tracking = 0.1f, case = Case.Upper, align = TextAlign.Center)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    grid.chunked(7).forEach { week ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            week.forEach { slot ->
                                Box(Modifier.weight(1f).aspectRatio(1f)) { if (!slot.isPadding) CalendarDay(slot, ::onDate) }
                            }
                            repeat(7 - week.size) { Box(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }

        PageWord("calendar", chrome)

        AnimatedVisibility(
            showCard && scheduleItems.isNotEmpty(),
            Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = chrome + 12.dp),
            enter = fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 6 } + scaleIn(tween(220), 0.98f),
            exit = fadeOut(tween(220)) + slideOutVertically(tween(220)) { it / 6 } + scaleOut(tween(220), 0.98f),
        ) {
            ScheduleCard(haze, selected, current?.order?.takeIf { it.isNotEmpty() } ?: "-", scheduleItems, { showCard = false }) { showCard = false; onOpenTimetable() }
        }
    }
}

@Composable
private fun MonthButton(icon: com.ratiod.portalprobe.ui.icons.LucideIconData, bg: Color, fg: Color, size: Int, onClick: () -> Unit) {
    Box(Modifier.size(40.dp).clip(CircleShape).background(bg).pressTap(0.95f, onClick = onClick), contentAlignment = Alignment.Center) {
        LucideIcon(icon, fg, size = size.dp, strokeWidth = 2.5f)
    }
}

/**
 * What CalendarDay actually renders on the web: the `/20`, `/40`, `/60` colour classes are
 * undefined, the non-today branches replace the 1.5px border class with a colour only (so no
 * border), the glow shadow is a dynamic class Tailwind never generated, and framer's inline
 * opacity/transform cancels `opacity-40` and `scale-105`.
 */
@Composable
private fun CalendarDay(item: CalendarSlot, onClick: (LocalDate) -> Unit) {
    val c = R8.colors
    var bg = Color.Transparent
    var border: Color? = null
    var dateColor = c.text
    var orderColor = c.text
    when {
        item.isSelected -> {
            bg = if (item.isDayExam) c.accent else if (item.isDayHoliday) c.secondary else c.highlight
            dateColor = c.bg
            orderColor = c.bg.copy(alpha = 0.7f)
        }
        item.isDayExam -> dateColor = c.accent
        item.isToday -> { border = c.highlight; orderColor = c.muted }
        item.isDayHoliday -> dateColor = c.secondary
        else -> { orderColor = c.muted; if (item.dayOrder != null) bg = c.surface }
    }
    val shape = RoundedCornerShape(14.dp)
    val animBg by animateColorAsState(bg, tween(150), label = "dbg")
    Box(
        Modifier.fillMaxSize().pressTap(0.9f) { item.date?.let(onClick) }
            .clip(shape).background(animBg).let { m -> border?.let { m.border(2.dp, it, shape) } ?: m },
    ) {
        Box(Modifier.align(Alignment.TopStart).padding(6.dp)) {
            when {
                item.dayOrder != null -> Txt(item.dayOrder, 10f, orderColor, weight = FontWeight.Bold, role = FontRole.Heading, tracking = 0.1f, leading = 1f, case = Case.Upper)
                item.isDayHoliday -> Box(Modifier.size(6.dp).clip(CircleShape).background(if (item.isSelected) c.bg else HolidayDot))
            }
        }
        Txt(item.day.toString(), 20f, dateColor, Modifier.align(Alignment.Center).padding(top = 10.dp), weight = FontWeight.Black, role = FontRole.Heading, softWrap = false)
    }
}

/** shared/CalendarScheduleCard.tsx: the minimalist variant on glass, or the brutalist one on white with a neon button. */
@Composable
internal fun ScheduleCard(haze: HazeState, date: LocalDate, dayOrder: String, classes: List<CalendarScheduleItem>, onClose: () -> Unit, brutalist: Boolean = false, onOpenTimetable: () -> Unit) {
    val c = R8.colors
    val shape = RoundedCornerShape(if (brutalist) 16.dp else 24.dp)
    val text = if (brutalist) Color.Black else c.text
    val muted = if (brutalist) Color.Black.copy(alpha = 0.45f) else c.muted
    val time = if (brutalist) Color.Black.copy(alpha = 0.55f) else c.muted
    val rule = if (brutalist) Color.Black.copy(alpha = 0.1f) else c.border
    val dow = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.US)
    val mon = date.month.getDisplayName(TextStyle.SHORT, Locale.US)
    Column(
        Modifier.widthIn(max = 512.dp).fillMaxWidth()
            .let { if (brutalist) it.shadow(24.dp, shape).clip(shape).background(Color.White.copy(alpha = 0.95f)).border(1.dp, rule, shape) else it.glass(haze, shape, 24.dp) }
            .tap {}.padding(16.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Txt("day order ${dayOrder.padStart(2, '0')} · $dow, ${date.dayOfMonth} $mon", 10f, muted, weight = FontWeight.Black, tracking = 0.2f, case = Case.Upper)
                Txt("class schedule", 18f, text, Modifier.padding(top = 4.dp), weight = FontWeight.Black, case = Case.Lower)
            }
            Box(Modifier.clip(CircleShape).tap(onClick = onClose).padding(8.dp)) { LucideIcon(Lucide.X, text, size = 16.dp) }
        }
        Column(Modifier.heightIn(max = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.3f).dp).verticalScroll(rememberScrollState())) {
            classes.forEach { item ->
                Column(Modifier.fillMaxWidth()) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(rule))
                    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Txt(item.time, 11f, time, Modifier.width(88.dp).padding(top = 2.dp), weight = FontWeight.Black)
                        Column(Modifier.weight(1f)) {
                            Txt(item.name, 14f, text, Modifier.alpha(if (item.cancelled) 0.6f else 1f), weight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                decoration = if (item.cancelled) TextDecoration.LineThrough else null)
                            if (item.cancelled) Txt("cancelled", 10f, text, Modifier.alpha(0.6f), weight = FontWeight.Bold, case = Case.Upper)
                            Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                LucideIcon(Lucide.MapPin, muted, size = 10.dp)
                                Txt(item.room + if (item.slot.isNotEmpty()) " · ${item.slot}" else "", 10f, muted, weight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
        Row(
            Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (brutalist) Neon else c.emphasis).pressTap(0.98f, onClick = onOpenTimetable)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Txt("timetable", 12f, if (brutalist) Color.Black else c.bg, Modifier.weight(1f), weight = FontWeight.Black, tracking = 0.1f, case = Case.Upper)
            LucideIcon(Lucide.ArrowRight, if (brutalist) Color.Black else c.bg, size = 15.dp)
        }
    }
}
