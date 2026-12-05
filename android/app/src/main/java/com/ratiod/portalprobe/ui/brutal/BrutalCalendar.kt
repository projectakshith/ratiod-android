package com.ratiod.portalprobe.ui.brutal

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ratiod.portalprobe.data.get
import com.ratiod.portalprobe.data.str
import com.ratiod.portalprobe.logic.CalEvent
import com.ratiod.portalprobe.logic.CalendarSlot
import com.ratiod.portalprobe.logic.ClassCancellations
import com.ratiod.portalprobe.logic.getCalendarDisplay
import com.ratiod.portalprobe.logic.getCalendarGrid
import com.ratiod.portalprobe.logic.getCalendarScheduleItems
import com.ratiod.portalprobe.logic.jsDay
import com.ratiod.portalprobe.logic.today
import com.ratiod.portalprobe.ui.common.Haptics
import com.ratiod.portalprobe.ui.common.pressTap
import com.ratiod.portalprobe.ui.icons.Lucide
import com.ratiod.portalprobe.ui.icons.LucideIcon
import com.ratiod.portalprobe.ui.minimal.ScheduleCard
import com.ratiod.portalprobe.ui.state.rememberAcademia
import com.ratiod.portalprobe.ui.state.rememberEventTick
import com.ratiod.portalprobe.ui.theme.Case
import com.ratiod.portalprobe.ui.theme.FontRole
import com.ratiod.portalprobe.ui.theme.Txt
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonObject
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

private val Purple = Color(0xFF8B5CF6)

/** components/themes/brutalist/calendar/Calendar.tsx */
@Composable
fun BrutalCalendar(data: JsonObject?, onOpenTimetable: () -> Unit) {
    val academia = rememberAcademia(data)
    val isTargetAudience = (data["profile"]["dept"].str ?: "").lowercase().contains("computer science and engineering") &&
        data["profile"]["semester"].str == "4"

    var intro by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) { delay(800); intro = false }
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
    }

    // brutalistTheme
    val examy = display.label == "day order" && (display.infoSub.lowercase().contains("exam") || display.infoMain.lowercase().contains("exam"))
    val headBg = when { examy -> Purple; display.label == "day order" -> Neon; display.label == "holiday" -> Hot; else -> Ink }
    val fg = if (!examy && display.label == "day order") Ink else Color.White
    val pillBg = if (fg == Ink) Color.Black.copy(alpha = 0.1f) else Color.White.copy(alpha = 0.2f)
    val pillBorder = if (fg == Ink) Color.Black.copy(alpha = 0.1f) else Color.White.copy(alpha = 0.3f)
    val bg by animateColorAsState(headBg, tween(300), label = "head")

    val haze = rememberHazeState()
    BoxWithConstraints(Modifier.fillMaxSize().background(Mist)) {
        val h = maxHeight
        Column(Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxWidth().height(h * 0.28f).shadow(20.dp).background(bg)
                    .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 4.dp),
            ) {
                Row(
                    Modifier.padding(top = 8.dp).shadow(1.dp, CircleShape).clip(CircleShape).background(pillBg).border(1.dp, pillBorder, CircleShape)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LucideIcon(Lucide.Calendar, fg, size = 12.dp)
                    Txt(display.pill, 11f, fg, weight = FontWeight.Bold, role = FontRole.Aonic, tracking = 0.025f, case = Case.Lower)
                }
                Spacer(Modifier.weight(1f))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column {
                        Txt(display.label, 13f, fg, Modifier.padding(start = 4.dp, bottom = 12.dp).alpha(0.5f), weight = FontWeight.Bold, role = FontRole.Aonic, tracking = 0.025f, case = Case.Lower, softWrap = false)
                        Txt(display.bigText, 112f, fg, weight = FontWeight.Black, role = FontRole.Urbanosta, tracking = -0.05f, leading = 0.8f, softWrap = false)
                    }
                    Column(Modifier.weight(1f).padding(start = 12.dp, bottom = 16.dp)) {
                        Txt(display.infoMain, 24f, fg, Modifier.padding(bottom = 4.dp), weight = FontWeight.Bold, role = FontRole.Aonic, leading = 1f, case = Case.Lower)
                        Txt(display.infoSub, 18f, fg.copy(alpha = 0.9f), weight = FontWeight.Bold, role = FontRole.Aonic, leading = 20f / 18f, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            Column(Modifier.weight(1f).fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 24.dp)) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 4.dp).padding(bottom = 24.dp), contentAlignment = Alignment.Center) {
                    Txt(monthTitle, 20f, Ink, weight = FontWeight.Black, role = FontRole.Aonic, tracking = -0.025f, softWrap = false)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        NavButton(Lucide.ChevronLeft, 24) { resetTap(); viewMonth = viewMonth.minusMonths(1) }
                        Spacer(Modifier.weight(1f))
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            NavButton(Lucide.ChevronRight, 24) { resetTap(); viewMonth = viewMonth.plusMonths(1) }
                            NavButton(Lucide.Target, 20, Modifier.alpha(0.6f)) { resetTap(); viewMonth = YearMonth.now(); selected = today() }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                    listOf("s", "m", "t", "w", "t", "f", "s").forEach { d ->
                        Txt(d, 10f, Color.Black.copy(alpha = 0.3f), Modifier.weight(1f), weight = FontWeight.Black, role = FontRole.Mono, tracking = 0.1f, case = Case.Upper, align = TextAlign.Center)
                    }
                }
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 160.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    grid.chunked(7).forEach { week ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            week.forEach { slot ->
                                Box(Modifier.weight(1f).aspectRatio(1f)) { if (!slot.isPadding) Day(slot, ::onDate) }
                            }
                            repeat(7 - week.size) { Box(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            showCard && scheduleItems.isNotEmpty(),
            Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = 92.dp),
            enter = fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 6 } + scaleIn(tween(220), 0.98f),
            exit = fadeOut(tween(220)) + slideOutVertically(tween(220)) { it / 6 } + scaleOut(tween(220), 0.98f),
        ) {
            ScheduleCard(haze, selected, current?.order?.takeIf { it.isNotEmpty() } ?: "-", scheduleItems, { showCard = false }, brutalist = true) {
                showCard = false; onOpenTimetable()
            }
        }

        AnimatedVisibility(intro, enter = fadeIn(tween(1)), exit = fadeOut(tween(400))) {
            BoxWithConstraints(Modifier.fillMaxSize().background(Ink)) {
                val a = remember { Animatable(0f) }
                LaunchedEffect(Unit) { delay(150); a.animateTo(1f, tween(400)) }
                Column(
                    Modifier.align(Alignment.BottomStart).padding(start = 32.dp, end = 32.dp, bottom = maxWidth * 0.6f)
                        .graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 10f * density },
                ) {
                    Txt("calendar", 60f, Color.White, Modifier.padding(bottom = 8.dp), weight = FontWeight.Black, role = FontRole.Aonic, tracking = -0.05f, case = Case.Lower)
                    Txt("schedule & orders", 20f, Color.White.copy(alpha = 0.8f), Modifier.fillMaxWidth(0.8f), weight = FontWeight.Bold, role = FontRole.Aonic, leading = 1.25f, case = Case.Lower)
                }
            }
        }
    }
}

@Composable
private fun NavButton(icon: com.ratiod.portalprobe.ui.icons.LucideIconData, size: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.clip(CircleShape).pressTap(0.95f, onClick = onClick).padding(8.dp)) { LucideIcon(icon, Ink, size = size.dp) }
}

/**
 * CalendarDay: framer's inline opacity and transform override the `opacity-40` and `scale-105`
 * classes, so past days are not faded and the selected day is not scaled; its shadow still shows.
 */
@Composable
private fun Day(item: CalendarSlot, onClick: (LocalDate) -> Unit) {
    var bg = Color.Transparent
    var border: Color? = null
    var dateColor = Color.Black.copy(alpha = 0.3f)
    var orderColor = Color.Black.copy(alpha = 0.2f)
    when {
        item.isSelected -> { bg = if (item.isDayExam) Purple else Ink; dateColor = Color.White; orderColor = Color.White.copy(alpha = 0.6f) }
        item.isDayExam -> { bg = Purple.copy(alpha = 0.2f); dateColor = Purple; orderColor = Purple }
        item.isToday -> bg = Neon.copy(alpha = 0.2f)
        item.isDayHoliday -> { bg = Hot.copy(alpha = 0.05f); dateColor = Hot; orderColor = Hot.copy(alpha = 0.3f) }
        item.dayOrder != null -> { bg = Color.White; border = Color.Black.copy(alpha = 0.05f) }
    }
    val shape = RoundedCornerShape(12.dp)
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { a.animateTo(1f, tween(300)) }
    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 10f * density }
            .pressTap(0.9f) { item.date?.let(onClick); Haptics.selection() }
            .then(if (item.isSelected) Modifier.shadow(10.dp, shape) else Modifier)
            .clip(shape).background(bg).let { m -> border?.let { m.border(1.dp, it, shape) } ?: m },
    ) {
        if (item.dayOrder != null) Txt(item.dayOrder, 10f, orderColor, Modifier.align(Alignment.TopStart).padding(start = 8.dp, top = 6.dp),
            weight = FontWeight.Bold, role = FontRole.Aonic, leading = 1f)
        Txt(item.day.toString(), 20f, dateColor, Modifier.align(Alignment.Center).padding(top = 16.dp), weight = FontWeight.Black, role = FontRole.Aonic, softWrap = false)
    }
}
