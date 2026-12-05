package com.ratiod.portalprobe.ui.brutal

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.ratiod.portalprobe.data.AppState
import com.ratiod.portalprobe.data.get
import com.ratiod.portalprobe.data.list
import com.ratiod.portalprobe.data.str
import com.ratiod.portalprobe.logic.BreakEntry
import com.ratiod.portalprobe.logic.ClassCancellations
import com.ratiod.portalprobe.logic.ClassEntry
import com.ratiod.portalprobe.logic.CustomClasses
import com.ratiod.portalprobe.logic.FlavorText
import com.ratiod.portalprobe.logic.cancellationKey
import com.ratiod.portalprobe.logic.getCancellationRule
import com.ratiod.portalprobe.logic.isClassCancelled
import com.ratiod.portalprobe.logic.processSchedule
import com.ratiod.portalprobe.logic.today
import com.ratiod.portalprobe.ui.LocalOverlayOpen
import com.ratiod.portalprobe.ui.avatar.UserAvatar
import com.ratiod.portalprobe.ui.common.Haptics
import com.ratiod.portalprobe.ui.common.pressTap
import com.ratiod.portalprobe.ui.common.tap
import com.ratiod.portalprobe.ui.icons.Lucide
import com.ratiod.portalprobe.ui.icons.LucideIcon
import com.ratiod.portalprobe.ui.minimal.ClassCancellationDialog
import com.ratiod.portalprobe.ui.minimal.CustomClassSheet
import com.ratiod.portalprobe.ui.minimal.jsInt
import com.ratiod.portalprobe.ui.shared.TimetableExport
import com.ratiod.portalprobe.ui.state.rememberAcademia
import com.ratiod.portalprobe.ui.state.rememberEventTick
import com.ratiod.portalprobe.ui.state.rememberMinuteTick
import com.ratiod.portalprobe.ui.theme.Case
import com.ratiod.portalprobe.ui.theme.FontRole
import com.ratiod.portalprobe.ui.theme.Txt
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonObject
import java.time.format.TextStyle
import java.util.Locale

private val Blue50 = Color(0xFFEFF6FF)
private val Blue100 = Color(0xFFDBEAFE)
private val Blue500 = Color(0xFF3B82F6)
private val Blue600 = Color(0xFF2563EB)
private val Gray50 = Color(0xFFF9FAFB)
private val Gray400 = Color(0xFF9CA3AF)
private val Red500 = Color(0xFFEF4444)

/** Brutalist course map: a practical entry's title wins over the theory one for the same code. */
private fun brutalCourseMap(data: JsonObject?): Map<String, String> {
    val map = HashMap<String, String>()
    data["attendance"].list.forEach { sub ->
        val code = sub["code"].str?.takeIf { it.isNotEmpty() } ?: return@forEach
        val title = sub["title"].str?.takeIf { it.isNotEmpty() } ?: return@forEach
        val c = code.trim()
        val isPrac = (sub["category"].str ?: "").lowercase().contains("practical") || (sub["slot"].str ?: "").uppercase().startsWith("P")
        if (map[c] == null || isPrac) map[c] = title
    }
    return map
}

/** components/themes/brutalist/timetable/Timetable.tsx */
@Composable
fun BrutalTimetable(data: JsonObject?) {
    val seed by AppState.profileSeed.collectAsState()
    val academia = rememberAcademia(data)
    val schedule = academia.effectiveSchedule
    val dayOrder = jsInt(academia.effectiveDayOrder)
    val setOverlay = LocalOverlayOpen.current
    rememberMinuteTick()

    val now = today()
    val nextWorkingDayOrder = remember(academia.calendar) {
        academia.calendar.filter { it.date.isAfter(now) }.sortedBy { it.date }.firstNotNullOfOrNull { ev -> jsInt(ev.order)?.takeIf { it in 1..5 } } ?: 1
    }
    var activeDay by remember { mutableStateOf(1) }
    LaunchedEffect(dayOrder, nextWorkingDayOrder) { activeDay = if (dayOrder != null && dayOrder in 1..5) dayOrder else nextWorkingDayOrder }

    var expanded by remember { mutableStateOf(false) }
    var intro by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) { delay(800); intro = false }
    var isAddingClass by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ClassEntry?>(null) }
    LaunchedEffect(isAddingClass, editing) { setOverlay(isAddingClass || editing != null) }

    var newSub by remember { mutableStateOf("") }
    var newRoom by remember { mutableStateOf("") }
    var startTime by remember { mutableStateOf("08:00") }
    var endTime by remember { mutableStateOf("08:50") }
    var newType by remember { mutableStateOf("theory") }
    var classDay by remember { mutableStateOf(1) }

    val roast = remember { FlavorText.timetable.random() }
    val courseMap = remember(data) { brutalCourseMap(data) }
    val cTick = rememberEventTick(ClassCancellations.EVENT)
    val cancelled = remember(cTick) { ClassCancellations.load() }
    val current = processSchedule(schedule, activeDay, dayOrder?.takeIf { it != 0 } ?: 1, courseMap)
    val isToday = dayOrder == activeDay

    BoxWithConstraints(Modifier.fillMaxSize().background(Ink)) {
        val h = maxHeight
        // header: weekday, giant date, month and year
        Column(Modifier.fillMaxWidth().padding(top = 64.dp, start = 32.dp, end = 32.dp)) {
            Txt(now.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.US), 14f, Neon, Modifier.padding(start = 4.dp, bottom = 8.dp),
                weight = FontWeight.Black, role = FontRole.Aonic, tracking = 0.2f, case = Case.Upper)
            Row {
                Txt(now.dayOfMonth.toString(), 130f, Color.White, Modifier.alignByBaseline(), weight = FontWeight.Medium, role = FontRole.Urbanosta, tracking = -0.05f, leading = 0.8f)
                Column(Modifier.alignByBaseline().padding(start = 16.dp, bottom = 12.dp)) {
                    Txt(now.month.getDisplayName(TextStyle.SHORT, Locale.US), 36f, Color.White.copy(alpha = 0.3f), weight = FontWeight.Black, role = FontRole.Aonic, leading = 1.1f, case = Case.Upper)
                    Txt(now.year.toString(), 12f, Color.White.copy(alpha = 0.2f), Modifier.padding(top = 4.dp), weight = FontWeight.Bold, role = FontRole.Mono, tracking = 0.1f)
                }
            }
        }

        // the sheet: 38% from the top, or the whole page when expanded
        val f by animateFloatAsState(if (expanded) 1f else 0f, spring(dampingRatio = 30f / (2f * kotlin.math.sqrt(200f)), stiffness = 200f), label = "expand")
        val slide by animateFloatAsState(if (intro) 0.6f else 0f, tween(700, easing = FastOutSlowInEasing), label = "intro")
        val top = h * 0.38f * (1f - f)
        val shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
        Column(
            Modifier.fillMaxWidth().offset(y = top).height(h - top)
                .graphicsLayer { translationY = size.height * slide }
                .shadow(80.dp, shape, ambientColor = Color.Black.copy(alpha = 0.9f), spotColor = Color.Black.copy(alpha = 0.9f))
                .clip(shape).background(Paper),
        ) {
            Column(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp)) {
                Box(Modifier.fillMaxWidth().padding(bottom = 24.dp).tap { expanded = !expanded }, contentAlignment = Alignment.Center) {
                    Box(Modifier.width(48.dp).height(6.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.1f)))
                }
                Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp)) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Txt("Day Order", 10f, Color.Black.copy(alpha = 0.4f), Modifier.weight(1f), weight = FontWeight.Black, role = FontRole.Sans, tracking = 0.1f, case = Case.Upper)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (isToday) Txt("Today", 9f, Color.Black, Modifier.clip(RoundedCornerShape(2.dp)).background(Neon).padding(horizontal = 8.dp, vertical = 2.dp),
                                weight = FontWeight.Bold, role = FontRole.Sans, tracking = 0.1f, case = Case.Upper)
                            SmallIconButton(Lucide.Plus) { Haptics.selection(); classDay = activeDay; isAddingClass = true }
                            SmallIconButton(Lucide.Download) { TimetableExport.open.value = true }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (1..5).forEach { n ->
                            val on = activeDay == n
                            val sc by animateFloatAsState(if (on) 1.05f else 1f, tween(150), label = "sc")
                            val bg by animateColorAsState(if (on) Color.Black else Color.White, tween(150), label = "bg")
                            val fg by animateColorAsState(if (on) Neon else Color.Black.copy(alpha = 0.4f), tween(150), label = "fg")
                            val s = RoundedCornerShape(12.dp)
                            Box(
                                Modifier.weight(1f).height(44.dp).scale(sc)
                                    .then(if (on) Modifier.shadow(10.dp, s) else Modifier)
                                    .clip(s).background(bg)
                                    .then(if (on) Modifier else Modifier.border(1.dp, Color.Black.copy(alpha = 0.05f), s))
                                    .tap { Haptics.selection(); activeDay = n },
                                contentAlignment = Alignment.Center,
                            ) { Txt(n.toString(), 18f, fg, weight = FontWeight.Bold, role = FontRole.Sans) }
                        }
                    }
                }
            }

            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (current.isEmpty()) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 80.dp).alpha(0.3f), horizontalAlignment = Alignment.CenterHorizontally) {
                        LucideIcon(Lucide.Clock, Paper, size = 48.dp, modifier = Modifier.padding(bottom = 16.dp))
                        Txt("free day", 20f, Paper, weight = FontWeight.Bold, role = FontRole.Sans, case = Case.Lower)
                        Txt("No classes scheduled", 10f, Paper, role = FontRole.Sans, tracking = 0.2f, case = Case.Upper)
                    }
                }
                current.forEachIndexed { index, item ->
                    val a = remember(activeDay, item.id) { Animatable(0f) }
                    LaunchedEffect(activeDay, item.id) { delay(index * 50L); a.animateTo(1f, tween(300)) }
                    val enter = Modifier.graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 20f * density }
                    when (item) {
                        is BreakEntry -> Box(enter.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                            Txt(item.title, 10f, Color.Black.copy(alpha = 0.3f), weight = FontWeight.Bold, role = FontRole.Sans, tracking = 0.1f, case = Case.Upper)
                        }
                        is ClassEntry -> {
                            val isCancelled = isClassCancelled(cancelled, item.raw, activeDay, if (isToday) today() else null)
                            ClassCard(item, isCancelled, enter, onCancel = { editing = item }) {
                                Haptics.selection(); CustomClasses.delete(activeDay, item.time)
                            }
                        }
                    }
                }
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
                    Txt("timetable", 60f, Neon, Modifier.padding(bottom = 8.dp), weight = FontWeight.Black, role = FontRole.Aonic, tracking = -0.05f, case = Case.Lower)
                    Row(Modifier.fillMaxWidth(0.8f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        UserAvatar(seed, Modifier.size(24.dp))
                        Txt(roast, 20f, Color.White.copy(alpha = 0.8f), weight = FontWeight.Bold, role = FontRole.Aonic, leading = 1.25f, case = Case.Lower)
                    }
                }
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
            newSub = ""; newRoom = ""; isAddingClass = false
        }
    }

    editing?.let { slot ->
        val key = cancellationKey(slot.raw)
        val allowed = remember(slot, schedule) {
            (1..5).filter { order -> processSchedule(schedule, order, 0, courseMap).any { it is ClassEntry && cancellationKey(it.raw) == key } }
        }
        ClassCancellationDialog(slot, activeDay, allowed, getCancellationRule(cancelled, slot.raw), onClose = { editing = null }) { rule ->
            ClassCancellations.save(slot.raw, rule)
            editing = null
        }
    }
}

@Composable
private fun SmallIconButton(icon: com.ratiod.portalprobe.ui.icons.LucideIconData, onClick: () -> Unit) {
    Box(Modifier.pressTap(0.95f, onClick = onClick).clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.05f)).padding(6.dp)) {
        LucideIcon(icon, Color.Black, size = 14.dp, strokeWidth = 3f)
    }
}

@Composable
private fun ClassCard(item: ClassEntry, cancelled: Boolean, modifier: Modifier, onCancel: () -> Unit, onDeleteCustom: () -> Unit) {
    val live = item.isCurrent && !cancelled
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier.fillMaxWidth()
            .then(if (live) Modifier.border(2.dp, Blue100, shape).padding(1.dp).shadow(20.dp, shape) else Modifier)
            .graphicsLayer {
                if (cancelled) {
                    alpha = 0.5f
                    if (android.os.Build.VERSION.SDK_INT >= 31) renderEffect = android.graphics.RenderEffect
                        .createColorFilterEffect(android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply { setSaturation(0f) }))
                        .asComposeRenderEffect()
                }
            }
            .clip(shape).background(Color.White).border(1.dp, if (live) Blue500 else Color(0xFFF0F0F0), shape)
            .padding(20.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), verticalAlignment = Alignment.Top) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.clip(RoundedCornerShape(8.dp)).background(if (item.isCurrent) Blue50 else Gray50).padding(8.dp)) {
                    LucideIcon(Lucide.Clock, if (item.isCurrent) Blue600 else Gray400, size = 16.dp)
                }
                Column {
                    Txt(item.start, 18f, Color.Black, weight = FontWeight.Bold, role = FontRole.Sans, leading = 1f)
                    Txt("to ${item.end}", 10f, Color.Black.copy(alpha = 0.4f), Modifier.padding(top = 4.dp), weight = FontWeight.Medium, role = FontRole.Sans, case = Case.Upper)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (cancelled) Txt("cancelled", 9f, Color.Black.copy(alpha = 0.4f), weight = FontWeight.Bold, role = FontRole.Sans, case = Case.Upper)
                Txt(item.slot?.takeIf { it.isNotEmpty() } ?: if (item.type == "lab") "PRAC" else "THRY", 9f, Color.Black.copy(alpha = 0.4f),
                    Modifier.clip(RoundedCornerShape(4.dp)).background(Color.Black.copy(alpha = 0.05f)).padding(horizontal = 8.dp, vertical = 4.dp),
                    weight = FontWeight.Bold, role = FontRole.Sans, tracking = 0.1f, case = Case.Upper, softWrap = false)
                Box(Modifier.size(32.dp).clip(CircleShape).tap { onCancel() }, contentAlignment = Alignment.Center) {
                    LucideIcon(Lucide.X, Color.Black.copy(alpha = 0.4f), size = 15.dp, strokeWidth = 2.5f)
                }
                if (item.isCustom) Box(Modifier.clip(RoundedCornerShape(4.dp)).tap { onDeleteCustom() }.padding(4.dp)) {
                    LucideIcon(Lucide.Trash2, Red500, size = 13.dp)
                }
            }
        }
        Column(Modifier.padding(bottom = 16.dp)) {
            Txt(item.name, 18f, Color.Black, Modifier.padding(bottom = 8.dp), weight = FontWeight.Bold, role = FontRole.Aonic, leading = 1.25f, case = Case.Lower,
                decoration = if (cancelled) TextDecoration.LineThrough else null)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LucideIcon(Lucide.User, Color.Black.copy(alpha = 0.3f), size = 12.dp)
                Txt(item.faculty.split("(")[0].ifEmpty { "Faculty N/A" }, 10f, Color.Black.copy(alpha = 0.5f), weight = FontWeight.Bold, role = FontRole.Sans, tracking = 0.025f, case = Case.Upper)
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Gray50))
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LucideIcon(Lucide.MapPin, if (item.isCurrent) Blue500 else Color.Black.copy(alpha = 0.2f), size = 14.dp)
                Txt(item.room, 12f, Color.Black, weight = FontWeight.Black, role = FontRole.Sans, case = Case.Upper)
            }
            if (live) {
                val pulse = rememberInfiniteTransition(label = "pulse")
                val pa by pulse.animateFloat(1f, 0.5f, infiniteRepeatable(tween(1000), RepeatMode.Reverse), label = "pa")
                Row(
                    Modifier.alpha(pa).clip(CircleShape).background(Blue50).padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(Blue600))
                    Txt("In Progress", 9f, Blue600, weight = FontWeight.Black, role = FontRole.Sans, tracking = -0.05f, case = Case.Upper)
                }
            }
        }
    }
}
