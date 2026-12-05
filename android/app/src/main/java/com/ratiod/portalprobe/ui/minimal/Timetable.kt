package com.ratiod.portalprobe.ui.minimal

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ratiod.portalprobe.data.get
import com.ratiod.portalprobe.data.str
import com.ratiod.portalprobe.logic.BreakEntry
import com.ratiod.portalprobe.logic.CancellationRule
import com.ratiod.portalprobe.logic.ClassCancellations
import com.ratiod.portalprobe.logic.ClassEntry
import com.ratiod.portalprobe.logic.CustomClasses
import com.ratiod.portalprobe.logic.cancellationKey
import com.ratiod.portalprobe.logic.getCancellationRule
import com.ratiod.portalprobe.logic.getDayOverview
import com.ratiod.portalprobe.logic.getInitialActiveDay
import com.ratiod.portalprobe.logic.isClassCancelled
import com.ratiod.portalprobe.logic.processSchedule
import com.ratiod.portalprobe.logic.today
import com.ratiod.portalprobe.ui.LocalBottomChrome
import com.ratiod.portalprobe.ui.LocalOverlayOpen
import com.ratiod.portalprobe.ui.common.Bezier
import com.ratiod.portalprobe.ui.common.FullSheet
import com.ratiod.portalprobe.ui.common.Haptics
import com.ratiod.portalprobe.ui.common.entrance
import com.ratiod.portalprobe.ui.common.framerSpring
import com.ratiod.portalprobe.ui.common.pressTap
import com.ratiod.portalprobe.ui.common.safePadding
import com.ratiod.portalprobe.ui.common.tap
import com.ratiod.portalprobe.ui.icons.Lucide
import com.ratiod.portalprobe.ui.icons.LucideIcon
import com.ratiod.portalprobe.ui.state.rememberAcademia
import com.ratiod.portalprobe.ui.state.rememberEventTick
import com.ratiod.portalprobe.ui.state.rememberMinuteTick
import com.ratiod.portalprobe.ui.theme.Case
import com.ratiod.portalprobe.ui.theme.FontRole
import com.ratiod.portalprobe.ui.theme.Fonts
import com.ratiod.portalprobe.ui.theme.R8
import com.ratiod.portalprobe.ui.theme.Txt
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Sky = Color(0xFF0EA5E9)

/** JS parseInt: leading integer or null (NaN). */
internal fun jsInt(s: String?): Int? = s?.trim()?.let { Regex("""^[+-]?\d+""").find(it)?.value?.toIntOrNull() }

/** themes/minimalist/timetable/Timetable.tsx */
@Composable
fun MinimalTimetable(data: JsonObject?) {
    val c = R8.colors
    val academia = rememberAcademia(data)
    val schedule = academia.effectiveSchedule
    val calendar = academia.calendar
    val setOverlay = LocalOverlayOpen.current
    val chrome = LocalBottomChrome.current
    rememberMinuteTick() // re-evaluates the live class

    val now = today()
    val todayEntry = calendar.firstOrNull { it.date == now }
    val dayOrderStr = todayEntry?.order?.takeIf { it.isNotEmpty() } ?: data["dayOrder"].str?.takeIf { it.isNotEmpty() } ?: "0"
    val dayOrder = jsInt(dayOrderStr) ?: 0
    val isHoliday = dayOrder == 0
    val nextWorkingDayOrder = remember(calendar) {
        calendar.filter { it.date.isAfter(now) }.sortedBy { it.date }.firstNotNullOfOrNull { ev -> jsInt(ev.order)?.takeIf { it in 1..5 } } ?: 1
    }

    var activeDayState by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(schedule, isHoliday, dayOrder, nextWorkingDayOrder) {
        if (activeDayState == null && (schedule.isNotEmpty() || isHoliday))
            activeDayState = getInitialActiveDay(schedule, isHoliday, dayOrder, nextWorkingDayOrder)
    }
    val activeDay = activeDayState ?: 1

    var isAddingClass by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ClassEntry?>(null) }
    LaunchedEffect(isAddingClass, editing) { setOverlay(isAddingClass || editing != null) }

    var newSub by remember { mutableStateOf("") }
    var newRoom by remember { mutableStateOf("") }
    var startTime by remember { mutableStateOf("08:00") }
    var endTime by remember { mutableStateOf("08:50") }
    var newType by remember { mutableStateOf("theory") }
    var classDay by remember { mutableStateOf(1) }
    LaunchedEffect(isAddingClass, activeDay) { if (isAddingClass) classDay = activeDay }

    val cTick = rememberEventTick(ClassCancellations.EVENT)
    val cancelled = remember(cTick) { ClassCancellations.load() }

    val courseMap = academia.courseMap
    val currentSchedule = processSchedule(schedule, activeDay, dayOrder, courseMap)
    val overview = getDayOverview(currentSchedule)

    val isViewingToday = activeDay == dayOrder && !isHoliday
    val nextScheduledDay = if (isHoliday) nextWorkingDayOrder else if (dayOrder < 5) dayOrder + 1 else 1
    val isViewingNext = activeDay == nextScheduledDay && (isHoliday || !isViewingToday)

    val scroll = rememberScrollState()
    var activeY by remember { mutableFloatStateOf(-1f) }
    var listY by remember { mutableFloatStateOf(0f) }
    var viewportH by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(activeDay, isViewingToday) {
        if (!isViewingToday) return@LaunchedEffect
        delay(400)
        if (activeY >= 0f) scroll.animateScrollTo((listY + activeY - viewportH / 2f).toInt().coerceAtLeast(0))
    }

    val haze = rememberHazeState()
    var item = 0
    fun stagger(key: Any? = Unit): Modifier = Modifier.entrance(20 + 50 * (item++), yFrom = -20f, yDurationMs = 500, opacityDurationMs = 500,
        opacityEasing = Bezier, scaleFrom = 0.98f, scaleDurationMs = 500, key = key)

    Box(Modifier.fillMaxSize().background(c.bg).onGloballyPositioned { viewportH = it.size.height.toFloat() }) {
        Column(
            Modifier.fillMaxSize().hazeSource(haze).verticalScroll(scroll)
                .padding(start = 24.dp, end = 24.dp, top = 40.dp, bottom = chrome + 250.dp),
        ) {
            if (isHoliday) Row(
                stagger().fillMaxWidth().padding(bottom = 24.dp).clip(RoundedCornerShape(16.dp)).background(c.statusBg(c.highlight))
                    .border(1.5.dp, c.statusBorder(c.highlight), RoundedCornerShape(16.dp)).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
            ) {
                Txt("🌴", 20f, c.text)
                Txt("holiday today! viewing upcoming track.", 13f, c.statusTextSafe, weight = FontWeight.Bold, tracking = 0.025f, case = Case.Lower)
            }

            // day order header
            Box(stagger().fillMaxWidth().padding(top = 8.dp, bottom = 32.dp)) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    val label = if (isViewingToday) "current day order" else if (isViewingNext) "upcoming day order" else "selected day order"
                    val labelColor by animateColorAsState(if (!isViewingToday && isViewingNext) c.highlight else c.muted, tween(150), label = "lbl")
                    Txt(label, 12f, labelColor, Modifier.padding(bottom = 12.dp), weight = FontWeight.Bold, role = FontRole.Heading, tracking = 0.3f, case = Case.Lower)
                    Txt(activeDay.toString().padStart(2, '0'), 120f, c.text, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, leading = 0.8f)
                }
                // download → TimetablePreviewModal
                Box(Modifier.align(Alignment.TopEnd)) {
                    Box(Modifier.matchParentSize().offset(2.dp, 2.dp).clip(RoundedCornerShape(16.dp)).background(c.text))
                    Box(Modifier.clip(RoundedCornerShape(16.dp)).background(c.surface).border(1.5.dp, c.border, RoundedCornerShape(16.dp))
                        .pressTap(0.95f) { Haptics.selection(); com.ratiod.portalprobe.ui.shared.TimetableExport.open.value = true }.padding(12.dp)) {
                        LucideIcon(Lucide.Download, c.text, size = 20.dp, strokeWidth = 2.5f)
                    }
                }
            }

            Box(stagger().fillMaxWidth().padding(bottom = 32.dp)) {
                CalcButton("custom class", "add to your schedule", Lucide.Plus) { Haptics.selection(); isAddingClass = true }
            }

            val listKey = "$activeDay-${currentSchedule.size}"
            // day overview
            Row(
                stagger(listKey).fillMaxWidth().padding(bottom = 32.dp).clip(RoundedCornerShape(24.dp)).background(c.statusBg(c.highlight))
                    .border(1.5.dp, c.statusBorder(c.highlight), RoundedCornerShape(24.dp)).padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Txt("day overview", 10f, c.highlight, Modifier.padding(bottom = 4.dp).alpha(0.6f), weight = FontWeight.Bold, tracking = 0.2f, case = Case.Lower)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Txt(overview.start, 24f, c.highlight, Modifier.alignByBaseline(), weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f)
                        Txt("to", 14f, c.highlight, Modifier.alignByBaseline().alpha(0.4f), weight = FontWeight.Bold, role = FontRole.Heading)
                        Txt(overview.end, 24f, c.highlight, Modifier.alignByBaseline(), weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f)
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Txt(overview.count.toString(), 32f, c.highlight, weight = FontWeight.Black, role = FontRole.Heading, leading = 0.8f)
                    Txt("classes", 10f, c.highlight, Modifier.padding(top = 6.dp).alpha(0.6f), weight = FontWeight.Bold, tracking = 0.1f, case = Case.Upper)
                }
            }

            // timeline
            Box(Modifier.fillMaxWidth().onGloballyPositioned { listY = it.positionInParent().y }) {
                if (currentSchedule.isNotEmpty())
                    Box(Modifier.matchParentSize().padding(start = 23.dp, top = 24.dp, bottom = 24.dp).width(2.dp)) {
                        Box(Modifier.width(2.dp).fillMaxHeight().clip(CircleShape).background(c.text5))
                    }
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    currentSchedule.forEach { entry ->
                        when (entry) {
                            is BreakEntry -> Row(stagger(listKey).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                Box(Modifier.width(48.dp), contentAlignment = Alignment.Center) {
                                    Box(Modifier.size(18.dp).clip(CircleShape).background(c.bg), contentAlignment = Alignment.Center) {
                                        Box(Modifier.size(10.dp).clip(CircleShape).background(c.text10))
                                    }
                                }
                                Row(Modifier.weight(1f).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Txt(entry.title, 14f, c.faint, Modifier.weight(1f), weight = FontWeight.Bold, tracking = 0.1f, case = Case.Lower)
                                    Txt(entry.time, 11f, c.faint, weight = FontWeight.Bold, role = FontRole.Heading, tracking = 0.1f)
                                }
                            }
                            is ClassEntry -> {
                                val isCancelled = isClassCancelled(cancelled, entry.raw, activeDay, if (isViewingToday) today() else null)
                                val live = entry.isCurrent && isViewingToday && !isCancelled
                                ClassCard(entry, live, isCancelled, stagger(listKey).let {
                                    if (live) it.onGloballyPositioned { p -> activeY = p.positionInParent().y + p.size.height / 2f } else it
                                }, onCancel = { Haptics.selection(); editing = entry }) {
                                    Haptics.medium(); CustomClasses.delete(activeDay, entry.time)
                                }
                            }
                        }
                    }
                }
            }
        }

        PageWord("timetable", chrome, plainFade = true)

        // floating DO selector — the web's bg-theme-accent/30, divider fill and text-theme-text/40 are
        // undefined classes, so it is only the backdrop blur and shadow with white numbers
        val pillStyle = remember(c.bg) { HazeBlurStyle { blurRadius(24.dp); backgroundColor(c.bg) } }
        Row(
            Modifier.align(Alignment.BottomCenter).padding(bottom = chrome + 83.dp)
                .shadow(32.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.3f), spotColor = Color.Black.copy(alpha = 0.3f))
                .clip(CircleShape).hazeBlur(HazeInput.Sources(haze), pillStyle)
                .padding(start = 6.dp, top = 6.dp, bottom = 6.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Txt("DO", 11f, c.accent, Modifier.padding(start = 12.dp, end = 4.dp), weight = FontWeight.Bold, role = FontRole.Heading, tracking = 0.1f)
            Box(Modifier.padding(horizontal = 4.dp).width(1.5.dp).height(20.dp))
            (1..5).forEach { d ->
                val on = activeDay == d
                val bg by animateColorAsState(if (on) c.emphasis else Color.Transparent, tween(300), label = "do")
                val fg by animateColorAsState(if (on) c.bg else c.text, tween(300), label = "dofg")
                val sc by animateFloatAsState(if (on) 1.05f else 1f, tween(300), label = "dosc")
                Box(
                    Modifier.size(40.dp).scale(sc)
                        .let { if (on) it.shadow(12.dp, CircleShape, ambientColor = c.text, spotColor = c.text) else it }
                        .clip(CircleShape).background(bg).tap { Haptics.selection(); activeDayState = d },
                    contentAlignment = Alignment.Center,
                ) { Txt(d.toString(), 16f, fg, weight = FontWeight.Black, role = FontRole.Heading) }
            }
        }
    }

    CustomClassSheet(
        open = isAddingClass, onClose = { isAddingClass = false },
        sub = newSub, onSub = { newSub = it }, room = newRoom, onRoom = { newRoom = it },
        start = startTime, onStart = { startTime = it }, end = endTime, onEnd = { endTime = it },
        type = newType, onType = { newType = it }, day = classDay, onDay = { classDay = it },
    ) {
        if (CustomClasses.add(newSub, newRoom, startTime, endTime, newType, classDay)) {
            newSub = ""; newRoom = ""; startTime = "08:00"; endTime = "08:50"; isAddingClass = false
        }
    }

    editing?.let { slot ->
        val key = cancellationKey(slot.raw)
        val allowed = remember(slot, schedule) {
            (1..5).filter { order ->
                processSchedule(schedule, order, dayOrder, courseMap).any { it is ClassEntry && cancellationKey(it.raw) == key }
            }
        }
        ClassCancellationDialog(slot, activeDay, allowed, getCancellationRule(cancelled, slot.raw), onClose = { editing = null }) { rule ->
            ClassCancellations.save(slot.raw, rule)
            editing = null
        }
    }
}

@Composable
private fun ClassCard(item: ClassEntry, live: Boolean, cancelled: Boolean, modifier: Modifier, onCancel: () -> Unit, onDeleteCustom: () -> Unit) {
    val c = R8.colors
    val isLab = item.isPractical
    val pulse = rememberInfiniteTransition(label = "live")
    val pulseA by pulse.animateFloat(1f, 0.5f, infiniteRepeatable(tween(1000), RepeatMode.Reverse), label = "pulse")
    val ping by pulse.animateFloat(0f, 1f, infiniteRepeatable(tween(1000)), label = "ping")

    val shape = RoundedCornerShape(24.dp)
    val (fill, border) = when {
        live -> c.statusBoxBg(c.highlight) to c.statusBorder(c.highlight)
        isLab -> Color.Transparent to Sky.copy(alpha = 0.2f)
        else -> c.surface to c.border
    }
    val main = if (live) c.statusTextSafe else c.text
    val sub = if (live) c.statusTextSafe else c.muted
    val deco = if (cancelled) TextDecoration.LineThrough else null

    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.width(48.dp).padding(top = 24.dp), contentAlignment = Alignment.TopCenter) {
            if (live) Box(Modifier.size(14.dp).graphicsLayer { scaleX = 1f + ping; scaleY = 1f + ping; alpha = 0.5f * (1f - ping) }.clip(CircleShape).background(c.highlight))
            Box(Modifier.offset(y = (-4).dp).size(22.dp).clip(CircleShape).background(c.bg), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(14.dp)
                        .let { if (live) it.alpha(pulseA).shadow(12.dp, CircleShape, ambientColor = c.highlight, spotColor = c.highlight) else it }
                        .clip(CircleShape).background(if (live) c.highlight else if (isLab) Sky else c.text20),
                )
            }
        }
        val gray = remember { ColorMatrix().apply { setToSaturation(0f) } }
        Box(
            Modifier.weight(1f).let { if (live) it.scale(1.02f).shadow(6.dp, shape) else if (fill.alpha < 1f) it else it.shadow(1.dp, shape) }
                .clip(shape).background(fill).border(1.5.dp, border, shape)
                .graphicsLayer { if (cancelled) alpha = 0.6f }
                .let { if (cancelled) it.grayscale(gray) else it },
        ) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                Row(Modifier.fillMaxWidth().padding(end = 40.dp, bottom = 16.dp), verticalAlignment = Alignment.Top) {
                    Row(
                        Modifier.weight(1f, fill = false).clip(RoundedCornerShape(10.dp))
                            .background(if (live) c.statusBg(c.highlight) else Color.Transparent)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        LucideIcon(Lucide.Clock, sub, size = 12.dp)
                        Txt(item.time, 12f, main, weight = FontWeight.Bold, role = FontRole.Heading, tracking = 0.1f)
                    }
                    Row(Modifier.padding(start = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                        if (cancelled) Txt("cancelled", 9f, c.muted, Modifier.clip(RoundedCornerShape(6.dp)).border(1.dp, c.border, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 4.dp),
                            weight = FontWeight.Bold, tracking = 0.1f, case = Case.Upper, softWrap = false)
                        if (isLab && !live) Txt("practical", 9f, Sky, Modifier.clip(RoundedCornerShape(6.dp)).background(Sky.copy(alpha = 0.1f)).padding(horizontal = 8.dp, vertical = 4.dp),
                            weight = FontWeight.Bold, tracking = 0.25f, case = Case.Upper, softWrap = false)
                        if (live) Txt("live", 9f, c.highlight, Modifier.clip(RoundedCornerShape(6.dp)).background(c.statusBg(c.highlight)).padding(horizontal = 8.dp, vertical = 4.dp),
                            weight = FontWeight.Bold, tracking = 0.25f, case = Case.Upper, softWrap = false)
                    }
                }
                Txt(item.code, 24f, main, Modifier.padding(bottom = 4.dp), weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.1f, leading = 1f, case = Case.Upper, decoration = deco)
                Txt(item.name, 14f, sub, Modifier.padding(bottom = 20.dp), weight = if (live) FontWeight.Bold else FontWeight.Medium, tracking = 0.025f, case = Case.Lower, decoration = deco)
                Box(Modifier.fillMaxWidth().height(1.dp).background(if (live) c.statusBorder(c.highlight) else if (isLab) Sky.copy(alpha = 0.2f) else c.border))
                Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LucideIcon(Lucide.MapPin, sub, size = 12.dp)
                        Txt(item.room, 11f, main, weight = FontWeight.Bold, role = FontRole.Heading, tracking = 0.05f, case = Case.Upper)
                    }
                    Box(Modifier.size(4.dp).clip(CircleShape).background(if (live) c.statusBg(c.highlight) else if (isLab) Sky.copy(alpha = 0.3f) else c.border))
                    Row(Modifier.weight(1f, fill = false), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LucideIcon(Lucide.User, sub, size = 12.dp)
                        Txt(item.faculty, 11f, sub, weight = FontWeight.Bold, tracking = 0.05f, case = Case.Lower, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Box(Modifier.align(Alignment.TopEnd).padding(12.dp).size(32.dp).clip(CircleShape).background(c.surface).pressTap(0.95f, onClick = onCancel),
                contentAlignment = Alignment.Center) { LucideIcon(Lucide.X, c.muted, size = 16.dp, strokeWidth = 2.5f) }
            if (item.isCustom)
                Box(Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 64.dp).size(32.dp).clip(CircleShape)
                    .pressTap(0.95f, onClick = onDeleteCustom), contentAlignment = Alignment.Center) {
                    LucideIcon(Lucide.X, c.secondary, size = 16.dp, strokeWidth = 2.5f)
                }
        }
    }
}

/** CSS `grayscale` filter. */
private fun Modifier.grayscale(m: ColorMatrix): Modifier = this.drawWithContent {
    val paint = androidx.compose.ui.graphics.Paint().apply { colorFilter = androidx.compose.ui.graphics.ColorFilter.colorMatrix(m) }
    drawContext.canvas.saveLayer(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height), paint)
    drawContent()
    drawContext.canvas.restore()
}

// ---------------------------------------------------------------- CustomClass.tsx

private val TimeFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("hh:mm a", Locale.US)

@Composable
internal fun CustomClassSheet(
    open: Boolean, onClose: () -> Unit,
    sub: String, onSub: (String) -> Unit, room: String, onRoom: (String) -> Unit,
    start: String, onStart: (String) -> Unit, end: String, onEnd: (String) -> Unit,
    type: String, onType: (String) -> Unit, day: Int, onDay: (Int) -> Unit,
    onAdd: () -> Unit,
) {
    val c = R8.colors
    FullSheet(open, onClose, c.bg, enterSpec = framerSpring(25f, 200f), closeDistance = 150f, elastic = 0.6f) {
        Column(Modifier.fillMaxSize().safePadding(top = 24.dp, bottom = 24.dp).padding(horizontal = 24.dp)) {
            SheetHandle()
            Row(Modifier.fillMaxWidth().padding(bottom = 40.dp), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Txt("custom class", 32f, c.text, weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.15f, leading = 1f, case = Case.Upper)
                    Txt("custom schedule mapping", 10f, c.highlight, Modifier.padding(top = 6.dp), weight = FontWeight.Bold, tracking = 0.2f, case = Case.Lower)
                }
                RoundIconSmall { Haptics.selection(); onClose() }
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                Field("subject code") { Input(sub, onSub, "e.g. DTM") }
                Field("room / hall") { Input(room, onRoom, "e.g. UB304") }
                Field("day order", Modifier.padding(top = 4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (1..5).forEach { d ->
                            val on = day == d
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(if (on) c.emphasis else c.surface)
                                    .let { if (on) it else it.border(1.dp, c.subtle, RoundedCornerShape(16.dp)) }
                                    .tap { Haptics.selection(); onDay(d) }.padding(vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                val fg = if (on) c.bg else c.muted
                                Txt(d.toString(), 15f, fg, weight = FontWeight.Black, role = FontRole.Heading)
                                Txt("day", 8f, fg, Modifier.alpha(0.6f), weight = FontWeight.Bold, role = FontRole.Heading, tracking = 0.05f, case = Case.Upper)
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Field("start time", Modifier.weight(1f)) { TimeInput(start, onStart) }
                    Field("end time", Modifier.weight(1f)) { TimeInput(end, onEnd) }
                }
                Field("class type", Modifier.padding(top = 8.dp), gap = 12.dp) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf("theory" to "theory", "lab" to "practical").forEach { (v, label) ->
                            val on = type == v
                            val fill = if (on) (if (v == "lab") Sky else c.emphasis) else c.surface
                            Box(
                                Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(fill)
                                    .let { if (on) it else it.border(1.dp, c.subtle, RoundedCornerShape(16.dp)) }
                                    .tap { Haptics.selection(); onType(v) }.padding(vertical = 16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Txt(label, 13f, if (on) (if (v == "lab") Color.White else c.bg) else c.muted, weight = FontWeight.Bold, role = FontRole.Heading, tracking = 0.1f, case = Case.Upper)
                            }
                        }
                    }
                }
            }
            Box(
                Modifier.fillMaxWidth().shadow(20.dp, RoundedCornerShape(20.dp), ambientColor = c.highlight.copy(alpha = 0.35f), spotColor = c.highlight.copy(alpha = 0.35f))
                    .clip(RoundedCornerShape(20.dp)).background(c.highlight).pressTap(0.98f) { Haptics.medium(); onAdd() }.padding(vertical = 20.dp),
                contentAlignment = Alignment.Center,
            ) { Txt("add to schedule", 15f, c.bg, weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.2f, case = Case.Upper) }
        }
    }
}

@Composable
private fun RoundIconSmall(onClick: () -> Unit) {
    val c = R8.colors
    Box(Modifier.size(40.dp).clip(CircleShape).background(c.surface).pressTap(0.95f, onClick = onClick), contentAlignment = Alignment.Center) {
        LucideIcon(Lucide.X, c.text, size = 20.dp, strokeWidth = 2.5f)
    }
}

@Composable
private fun Field(label: String, modifier: Modifier = Modifier, gap: androidx.compose.ui.unit.Dp = 8.dp, content: @Composable () -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(gap)) {
        Txt(label, 11f, R8.colors.muted, Modifier.padding(start = 4.dp), weight = FontWeight.Bold, tracking = 0.1f, case = Case.Upper)
        content()
    }
}

@Composable
private fun Input(value: String, onValue: (String) -> Unit, placeholder: String) {
    val c = R8.colors
    val shape = RoundedCornerShape(16.dp)
    var focused by remember { mutableStateOf(false) }
    val borderColor by animateColorAsState(if (focused) c.highlight else c.subtle, tween(150), label = "in")
    BasicTextField(
        value, onValue,
        Modifier.fillMaxWidth().clip(shape).background(c.surface).border(1.dp, borderColor, shape)
            .onFocusChanged { focused = it.isFocused }.padding(horizontal = 16.dp, vertical = 16.dp),
        textStyle = TextStyle(color = c.text, fontSize = 16.sp, fontFamily = com.ratiod.portalprobe.ui.theme.resolveFamily(com.ratiod.portalprobe.ui.theme.FontRole.Heading), fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp),
        cursorBrush = SolidColor(c.text), singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
        visualTransformation = { t -> androidx.compose.ui.text.input.TransformedText(androidx.compose.ui.text.AnnotatedString(t.text.uppercase()), androidx.compose.ui.text.input.OffsetMapping.Identity) },
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Txt(placeholder, 16f, c.faint, weight = FontWeight.Bold, role = FontRole.Heading, tracking = 0.1f, case = Case.Upper)
                inner()
            }
        },
    )
}

@Composable
private fun TimeInput(value: String, onValue: (String) -> Unit) {
    val c = R8.colors
    val ctx = LocalContext.current
    val shape = RoundedCornerShape(16.dp)
    val t = runCatching { LocalTime.parse(value) }.getOrNull()
    Box(
        Modifier.fillMaxWidth().clip(shape).background(c.surface).border(1.dp, c.subtle, shape)
            .tap {
                TimePickerDialog(ctx, { _, h, m -> onValue("%02d:%02d".format(h, m)) }, t?.hour ?: 8, t?.minute ?: 0, false).show()
            }.padding(16.dp),
    ) { Txt(t?.format(TimeFmt) ?: value, 16f, c.text, weight = FontWeight.Bold, role = FontRole.Heading, softWrap = false) }
}

// ---------------------------------------------------------------- ClassCancellationDialog.tsx

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ClassCancellationDialog(
    slot: ClassEntry, dayOrder: Int, allowed: List<Int>, cancellation: CancellationRule,
    onClose: () -> Unit, onSave: (CancellationRule) -> Unit,
) {
    val c = R8.colors
    val ctx = LocalContext.current
    val valid = cancellation.dayOrders.filter { it in allowed }
    val shouldRepeat = dayOrder in allowed && (dayOrder in valid || (valid.isEmpty() && cancellation.dates.isEmpty()))
    var repeat by remember(slot.id, dayOrder) { mutableStateOf(shouldRepeat) }
    val dates = remember(slot.id, dayOrder) { mutableStateListOf<String>().apply { addAll(cancellation.dates) } }
    var newDate by remember(slot.id) { mutableStateOf("") }

    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().tap(onClick = onClose).padding(16.dp), contentAlignment = Alignment.BottomCenter) {
            val shape = RoundedCornerShape(24.dp)
            Column(
                Modifier.widthIn(max = 384.dp).fillMaxWidth().shadow(24.dp, shape).clip(shape).background(c.bg).border(1.dp, c.border, shape)
                    .tap {}.padding(24.dp),
            ) {
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Txt("class cancellation", 18f, c.text, weight = FontWeight.Black, tracking = 0.025f, case = Case.Upper)
                        Txt("${slot.name.ifEmpty { slot.code }} · ${slot.time}", 14f, c.muted, Modifier.padding(top = 4.dp))
                    }
                    Box(Modifier.clip(CircleShape).tap(onClick = onClose).padding(8.dp)) { LucideIcon(Lucide.X, c.muted, size = 18.dp) }
                }
                Txt("Only day orders that contain this class can be saved. To cancel it on another order, mark its slot there. Add calendar dates for one-off cancellations.",
                    12f, c.muted, Modifier.padding(bottom = 16.dp))
                val rs = RoundedCornerShape(12.dp)
                Txt("Day order $dayOrder · ${if (repeat) "Repeats on this order" else "Date only"}", 12f, if (repeat) c.bg else c.muted,
                    Modifier.padding(bottom = 24.dp).fillMaxWidth().clip(rs).background(if (repeat) c.emphasis else c.surface)
                        .border(1.dp, if (repeat) c.emphasis else c.border, rs).tap { repeat = !repeat }.padding(horizontal = 16.dp, vertical = 12.dp),
                    weight = FontWeight.Bold)
                Txt("Optional calendar date", 12f, c.text, Modifier.padding(bottom = 8.dp), weight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        Modifier.weight(1f).clip(rs).background(c.surface).border(1.dp, c.border, rs).tap {
                            val d = runCatching { LocalDate.parse(newDate) }.getOrNull() ?: today()
                            DatePickerDialog(ctx, { _, y, m, dd -> newDate = LocalDate.of(y, m + 1, dd).toString() }, d.year, d.monthValue - 1, d.dayOfMonth).show()
                        }.padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Txt(if (newDate.isEmpty()) "dd/mm/yyyy" else LocalDate.parse(newDate).format(DateTimeFormatter.ofPattern("dd/MM/yyyy")), 14f,
                            if (newDate.isEmpty()) c.muted else c.text)
                    }
                    Box(
                        Modifier.fillMaxHeight().clip(rs).border(1.dp, c.border, rs).alpha(if (newDate.isEmpty()) 0.4f else 1f)
                            .tap(enabled = newDate.isNotEmpty()) {
                                if (newDate !in dates) { dates.add(newDate); dates.sort() }
                                newDate = ""
                            }.padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) { Txt("Add date", 12f, c.text, weight = FontWeight.Bold) }
                }
                if (dates.isNotEmpty()) FlowRow(Modifier.padding(bottom = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    dates.toList().forEach { d ->
                        Row(Modifier.clip(CircleShape).background(c.surface).tap { dates.remove(d) }.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Txt(d, 12f, c.text, weight = FontWeight.Bold)
                            LucideIcon(Lucide.X, c.text, size = 12.dp)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.weight(1f).clip(rs).border(1.dp, c.border, rs).tap(onClick = onClose).padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                        Txt("Close", 14f, c.muted, weight = FontWeight.Bold)
                    }
                    Box(Modifier.weight(1f).clip(rs).background(c.emphasis).tap {
                        val orders = cancellation.dayOrders.filter { it in allowed && it != dayOrder }.toMutableList()
                        if (repeat && dayOrder in allowed) orders += dayOrder
                        onSave(CancellationRule(orders.distinct().sorted(), dates.toList()))
                    }.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                        Txt("Save", 14f, c.bg, weight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
