package com.ratiod.portalprobe.ui.brutal

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ratiod.portalprobe.data.AppState
import com.ratiod.portalprobe.data.get
import com.ratiod.portalprobe.data.num
import com.ratiod.portalprobe.data.str
import com.ratiod.portalprobe.data.strOrNull
import com.ratiod.portalprobe.data.truthy
import com.ratiod.portalprobe.logic.ClassCancellations
import com.ratiod.portalprobe.logic.MessMenu
import com.ratiod.portalprobe.logic.getCriticalAttendance
import com.ratiod.portalprobe.logic.getScheduleStatus
import com.ratiod.portalprobe.logic.isClassCancelled
import com.ratiod.portalprobe.logic.processAndSortMarks
import com.ratiod.portalprobe.logic.today
import com.ratiod.portalprobe.ui.avatar.UserAvatar
import com.ratiod.portalprobe.ui.common.Haptics
import com.ratiod.portalprobe.ui.common.LocalSkipEntrance
import com.ratiod.portalprobe.ui.common.pressTap
import com.ratiod.portalprobe.ui.common.rememberPullToRefresh
import com.ratiod.portalprobe.ui.common.rememberSpin
import com.ratiod.portalprobe.ui.common.tap
import com.ratiod.portalprobe.ui.icons.Lucide
import com.ratiod.portalprobe.ui.icons.LucideIcon
import com.ratiod.portalprobe.ui.minimal.MessModal
import com.ratiod.portalprobe.ui.minimal.currentMealAndDay
import com.ratiod.portalprobe.ui.state.dashboardAlerts
import com.ratiod.portalprobe.ui.state.rememberAcademia
import com.ratiod.portalprobe.ui.state.rememberDashboardCalendar
import com.ratiod.portalprobe.ui.state.rememberEventTick
import com.ratiod.portalprobe.ui.state.rememberMinuteTick
import com.ratiod.portalprobe.ui.theme.Case
import com.ratiod.portalprobe.ui.theme.FontRole
import com.ratiod.portalprobe.ui.theme.Txt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

private val Aonic = FontRole.Aonic
private val Akira = FontRole.Akira
private val Urbanosta = FontRole.Urbanosta
private val OutExpo = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private val CircOut = CubicBezierEasing(0f, 0.55f, 0.45f, 1f)
private fun bSpring(stiffness: Float, damping: Float) = spring<Float>(dampingRatio = damping / (2f * kotlin.math.sqrt(stiffness)), stiffness = stiffness)

/** `new Date("d/m/yyyy")` parses as m/d/yyyy: the web's weekday comes out of that. */
private fun jsWeekday(enIn: String): String {
    val p = enIn.split("/").mapNotNull { it.toIntOrNull() }
    if (p.size != 3) return "Invalid Date"
    return runCatching { java.time.LocalDate.of(p[2], p[0], p[1]).dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.US) }
        .getOrDefault("Invalid Date")
}

/** components/themes/brutalist/dashboard/Dashboard.tsx */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BrutalDashboard(data: JsonObject?, onProfileClick: () -> Unit, toTimetable: () -> Unit) {
    val academia = rememberAcademia(data)
    val cal = rememberDashboardCalendar(academia, data)
    val customName by AppState.customDisplayName.collectAsState()
    val seed by AppState.profileSeed.collectAsState()
    val isUpdating by AppState.isUpdating.collectAsState()
    val minute = rememberMinuteTick()
    val cancelTick = rememberEventTick(ClassCancellations.EVENT)
    val cancelled = remember(cancelTick) { ClassCancellations.load() }

    var alertOpen by rememberSaveable { mutableStateOf(false) }
    var metricOpen by rememberSaveable { mutableStateOf(false) }
    var messOpen by rememberSaveable { mutableStateOf(false) }
    var metricMode by rememberSaveable { mutableStateOf("attendance") }

    val profile = data["profile"]
    val status = remember(academia, minute) { getScheduleStatus(academia.effectiveSchedule, academia.effectiveDayOrder) }
    val next = status.nextClass
    val current = status.currentClass
    val isHoliday = cal.isHoliday
    val dayOrder = academia.effectiveDayOrder.toIntOrNull()

    val isTarget = (profile["dept"].str ?: "").lowercase().contains("computer science and engineering") && profile["semester"].str == "4"
    val alerts = remember(academia.calendar, isTarget) { dashboardAlerts(academia.calendar, isTarget).let { it.first + it.second } }
    var alertIdx by remember { mutableIntStateOf(0) }
    LaunchedEffect(alerts) {
        alertIdx = 0
        if (alerts.size <= 1) return@LaunchedEffect
        while (true) { delay(3000); alertIdx = (alertIdx + 1) % alerts.size }
    }
    val critical = remember(data) {
        getCriticalAttendance(data["attendance"]).map { o ->
            val conducted = o["conducted"].num; val present = conducted - o["absent"].num
            val req = kotlin.math.ceil(3 * conducted - 4 * present).toInt()
            Triple(o["title"].strOrNull ?: o["course"].strOrNull ?: "Subject", if (req > 0) req else 0, o["isPractical"].truthy)
        }
    }
    val recentMarks = remember(data, academia) { processAndSortMarks(data["marks"], academia.courseMap).filter { !it.isNA }.take(2) }
    val (mealDay, meal) = remember { currentMealAndDay() }

    val studentName = customName.ifEmpty { null } ?: profile["name"].strOrNull?.split(" ")?.firstOrNull() ?: "Student"
    val nextSubject = if (isHoliday) "holiday today" else next?.course ?: "no more classes"
    val nextCancelled = !isHoliday && next != null && isClassCancelled(cancelled, next.raw, dayOrder, today())
    val currentCancelled = !isHoliday && current != null && isClassCancelled(cancelled, current.raw, dayOrder, today())
    val words = nextSubject.split(" ")
    val (top, bottom) = if (words.size > 1) {
        val h = kotlin.math.ceil(words.size / 2.0).toInt()
        words.take(h).joinToString(" ") to words.drop(h).joinToString(" ")
    } else nextSubject to ""

    // usePullToRefresh, driven straight from the drag (the page itself doesn't scroll)
    val pull = rememberPullToRefresh { AppState.refreshAsync() }
    pull.enabled = !(alertOpen || metricOpen)
    val refreshing = pull.isRefreshing || isUpdating
    val pullY by animateFloatAsState(pull.pullY, bSpring(300f, 30f), label = "pull")

    val skip = LocalSkipEntrance.current
    val enter = remember { Animatable(if (skip) 1f else 0f) }
    val tiles = remember { Animatable(if (skip) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (skip) return@LaunchedEffect
        launch { delay(20); enter.animateTo(1f, tween(500, easing = OutExpo)) }
        tiles.animateTo(1f, bSpring(400f, 30f))
    }
    val vh = LocalConfiguration.current.screenHeightDp.dp

    Box(Modifier.fillMaxSize().background(Ink)) {
        // the refresh spinner behind the page
        Box(
            Modifier.fillMaxWidth().padding(top = 32.dp).graphicsLayer {
                alpha = (pullY / 60f).coerceIn(0f, 1f); translationY = pullY * 0.3f * density
            },
            contentAlignment = Alignment.TopCenter,
        ) {
            val spin by rememberSpin(running = refreshing)
            LucideIcon(Lucide.Loader, Color.Black.copy(alpha = 0.8f), Modifier.rotate(if (refreshing) spin else pullY * 2f), size = 24.dp)
        }

        Column(
            Modifier.fillMaxSize()
                .pointerInput(alertOpen, metricOpen) {
                    detectVerticalDragGestures(
                        onDragEnd = { pull.release() },
                        onDragCancel = { pull.release() },
                    ) { ch, dy ->
                        val c = pull.connection
                        val used = c.onPreScroll(Offset(0f, dy), androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput)
                        val rest = dy - used.y
                        if (rest != 0f) c.onPostScroll(Offset.Zero, Offset(0f, rest), androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput)
                        ch.consume()
                    }
                }
                .graphicsLayer { translationY = pullY * density },
        ) {
            // ---- the white header card
            val headerShape = RoundedCornerShape(bottomStart = 48.dp * enter.value, bottomEnd = 48.dp * enter.value)
            Column(
                Modifier.fillMaxWidth().weight(1f)
                    .graphicsLayer { translationY = -(1f - enter.value) * size.height }
                    .clip(headerShape)
                    .background(Paper)
                    .drawBehind { drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.05f)))) }
                    .padding(start = 32.dp, end = 32.dp, top = 32.dp, bottom = 40.dp),
            ) {
                Txt("ratio'd", 20f, Color.Black, weight = FontWeight.Black, role = Urbanosta, tracking = -0.025f, case = Case.Lower)
                Spacer(Modifier.weight(1f))
                Column(Modifier.padding(top = 32.dp)) {
                    Row(Modifier.padding(bottom = 32.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Txt(
                            androidx.compose.ui.text.buildAnnotatedString {
                                append("hello, ")
                                pushStyle(androidx.compose.ui.text.SpanStyle(color = Color.Black)); append(studentName.lowercase()); pop()
                            },
                            24f, Color.Black.copy(alpha = 0.2f), Modifier.weight(1f, fill = false), weight = FontWeight.Bold, role = Aonic, tracking = -0.025f, leading = 1f,
                        )
                        Box(
                            Modifier.size(36.dp).pressTap(0.9f) { Haptics.selection(); onProfileClick() }
                                .shadow(1.dp, CircleShape).clip(CircleShape).background(Color.White)
                                .border(2.dp, Color.Black.copy(alpha = 0.05f), CircleShape),
                        ) { UserAvatar(seed, Modifier.fillMaxSize()) }
                    }
                    AnimatedVisibility(!alertOpen && !metricOpen, enter = fadeIn(), exit = fadeOut(tween(100))) {
                        Column {
                            Column {
                                Txt(
                                    if (isHoliday) "enjoy the holiday" else if (next != null) "your next class is" else "you are all done",
                                    16f, Color.Black.copy(alpha = 0.4f), weight = FontWeight.Bold, role = Aonic, tracking = -0.025f, leading = 1f, case = Case.Lower,
                                )
                                Column(Modifier.padding(top = 8.dp).fillMaxWidth()) {
                                    val vw = LocalConfiguration.current.screenWidthDp / 100f
                                    Txt(top, 4.5f * vw, Volt, weight = FontWeight.Black, role = Akira, tracking = -0.025f, leading = 0.8f, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                                    Txt(bottom, 8f * vw, Color.Black, Modifier.offset(y = (-4).dp), weight = FontWeight.Black, role = Akira, tracking = -0.05f, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                                }
                            }
                            FlowRow(
                                Modifier.padding(top = 24.dp).fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                itemVerticalAlignment = Alignment.CenterVertically,
                            ) {
                                val curText = when {
                                    isHoliday -> "🌴 holiday today"
                                    current != null -> "⭐ current: ${current.course ?: ""}${if (current.raw["type"].str == "lab") " (P)" else ""}"
                                    else -> "☕ currently free"
                                }
                                Chip(Color.Black, Color.White) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        ChipText(curText, Color.White)
                                        if (currentCancelled && current != null) {
                                            ChipText(current.time, Color.White, Modifier.padding(top = 4.dp))
                                            ChipText("(cancelled)", Color.White, Modifier.padding(top = 4.dp))
                                        }
                                    }
                                }
                                if (!isHoliday && current != null) Chip(Color.Black.copy(alpha = 0.05f)) { ChipText("📍 ${current.room ?: ""}", Color.Black.copy(alpha = 0.6f)) }
                                if (!isHoliday && next != null) Chip(Color.Black.copy(alpha = 0.05f)) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        ChipText("⏰ ${next.time}${if (next.raw["type"].str == "lab") " (P)" else ""}", Color.Black.copy(alpha = 0.6f))
                                        if (nextCancelled) ChipText("(cancelled)", Color.Black.copy(alpha = 0.6f), Modifier.padding(top = 4.dp))
                                    }
                                }
                                if (cal.isTomorrowHoliday) Chip(Neon, border = null) { ChipText("✨ holiday tomorrow", Color.Black) }
                                Chip(Color.Black, Color.Black, Modifier.pressTap(0.95f) { Haptics.selection(); messOpen = true }.shadow(1.dp, RoundedCornerShape(12.dp))) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        ChipText("🍴", Color.White, weight = FontWeight.Black)
                                        ChipText("mess: $meal", Color.White, weight = FontWeight.Black)
                                    }
                                }
                                Spacer(Modifier.weight(1f))
                                Box(
                                    Modifier.size(40.dp).pressTap(0.9f) { Haptics.selection(); toTimetable() }
                                        .shadow(10.dp, CircleShape).clip(CircleShape).background(Color.Black),
                                    contentAlignment = Alignment.Center,
                                ) { LucideIcon(Lucide.ArrowUpRight, Color.White, size = 20.dp) }
                            }
                        }
                    }
                }
            }

            // ---- tiles
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 6.dp).padding(top = 6.dp)
                    .graphicsLayer { alpha = tiles.value; translationY = (1f - tiles.value) * 100f * density },
                verticalArrangement = Arrangement.spacedBy(40.dp),
            ) {
                AlertTile(alertOpen, alerts, alertIdx, academia.overallAttendance) {
                    Haptics.selection(); alertOpen = !alertOpen; if (metricOpen) metricOpen = false
                }
                MetricTile(
                    metricOpen, metricMode, { metricMode = it }, vh,
                    academia.overallAttendance, academia.overallMarks, critical, recentMarks,
                ) { Haptics.selection(); metricOpen = !metricOpen; if (alertOpen) alertOpen = false }
            }
        }
    }
    MessModal(messOpen) { messOpen = false }
}

@Composable
private fun Chip(bg: Color, fg: Color = Color.Black, modifier: Modifier = Modifier, border: Color? = Color.Black.copy(alpha = 0.05f), content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier.clip(shape).background(bg).then(if (border != null) Modifier.border(1.dp, border, shape) else Modifier)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) { content() }
}

@Composable
private fun ChipText(text: String, color: Color, modifier: Modifier = Modifier, weight: FontWeight = FontWeight.Bold) =
    Txt(text, 10f, color, modifier, weight = weight, role = Aonic, case = Case.Lower)

// ---------------------------------------------------------------- academic alerts

@Composable
private fun AlertTile(open: Boolean, alerts: List<com.ratiod.portalprobe.ui.state.DashAlert>, idx: Int, overall: Int, onTap: () -> Unit) {
    val shape = RoundedCornerShape(32.dp)
    val h by androidx.compose.animation.core.animateDpAsState(if (open) 250.dp else 75.dp, spring(dampingRatio = 30f / (2f * kotlin.math.sqrt(400f)), stiffness = 400f), label = "alertH")
    Column(
        Modifier.fillMaxWidth().height(h).shadow(1.dp, shape).clip(shape).background(Hot).tap(onClick = onTap)
            .padding(32.dp),
    ) {
        Row(Modifier.fillMaxWidth().offset(y = (-10).dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LucideIcon(Lucide.Bell, Color.White, Modifier.offset(y = (-2).dp), size = 20.dp)
                Column(Modifier.offset(y = (-4).dp)) {
                    Txt("academic alerts", 20f, Color.White, weight = FontWeight.Bold, role = Aonic, leading = 1.25f, case = Case.Lower)
                    if (!open) Box(Modifier.height(16.dp)) {
                        val line = alerts.getOrNull(idx)?.let { "${it.title.lowercase()}: ${it.desc.lowercase().split(" / ")[0]}" }
                            ?: if (overall < 75) "attendance low" else "all good"
                        AnimatedContent(line, transitionSpec = {
                            (fadeIn() + slideInVertically { it * 10 / 16 }) togetherWith (fadeOut() + slideOutVertically { -it * 10 / 16 })
                        }, label = "alert") { s ->
                            Txt(s, 11f, Color.White.copy(alpha = 0.4f), weight = FontWeight.Bold, role = Aonic, case = Case.Lower, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                        }
                    }
                }
            }
            val rot by animateFloatAsState(if (open) 90f else 0f, tween(500), label = "chev")
            Box(Modifier.offset(y = (-4).dp).size(32.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.1f)), contentAlignment = Alignment.Center) {
                LucideIcon(Lucide.ChevronRight, Color.White, Modifier.rotate(rot), size = 16.dp)
            }
        }
        AnimatedVisibility(open, enter = fadeIn(tween(300, 100)), exit = fadeOut(tween(150))) {
            Column(Modifier.padding(top = 24.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (alerts.isNotEmpty()) alerts.take(2).forEach { a ->
                    val shape2 = RoundedCornerShape(12.dp)
                    Column(
                        Modifier.fillMaxWidth().shadow(1.dp, shape2).clip(shape2).background(Color.White)
                            .border(1.dp, Color.Black.copy(alpha = 0.05f), shape2).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                            Txt(a.desc, 12f, Color.Black, Modifier.weight(1f, fill = false), weight = FontWeight.Bold, role = Aonic, leading = 1.25f, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (a.type == "exam") Txt("EXAM", 9f, Color.White,
                                Modifier.padding(start = 8.dp).clip(RoundedCornerShape(6.dp)).background(Hot).padding(horizontal = 6.dp, vertical = 2.dp),
                                weight = FontWeight.Black)
                        }
                        Txt("${a.date} • ${jsWeekday(a.date)}", 10f, Color.Black.copy(alpha = 0.4f), weight = FontWeight.Bold, role = Aonic, tracking = 0.025f, case = Case.Upper)
                    }
                } else Txt(
                    "no upcoming exams", 11f, Color.White,
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.Black.copy(alpha = 0.2f)).padding(16.dp),
                    weight = FontWeight.Bold, role = Aonic, case = Case.Lower,
                )
            }
        }
    }
}

// ---------------------------------------------------------------- attendance / marks metric

@Composable
private fun MetricTile(
    open: Boolean, mode: String, setMode: (String) -> Unit, vh: androidx.compose.ui.unit.Dp,
    overallAttendance: Int, overallMarks: Int,
    critical: List<Triple<String, Int, Boolean>>, recent: List<com.ratiod.portalprobe.logic.MarkSubject>,
    onTap: () -> Unit,
) {
    val shape = RoundedCornerShape(topStart = 48.dp, topEnd = 48.dp, bottomStart = 32.dp, bottomEnd = 32.dp)
    // relative -top-8, pb-[60vh] -mb-[40vh]: the tile runs past the bottom of the page and
    // only 20vh of its padding takes up room in the column
    Box(
        Modifier.fillMaxWidth()
            .layout { m, cons ->
                val extra = (vh * 0.4f).roundToPx()
                val p = m.measure(cons.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity))
                val flow = (p.height - extra).coerceAtLeast(0)
                layout(p.width, flow) { p.place(0, -32.dp.roundToPx()) }
            }
            .animateContentSize(spring(dampingRatio = 30f / (2f * kotlin.math.sqrt(400f)), stiffness = 400f))
            .clip(shape).background(Neon).tap(onClick = onTap)
            .padding(start = 20.dp, end = 20.dp, top = 32.dp, bottom = vh * 0.6f),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Box(Modifier.size(44.dp).shadow(20.dp, CircleShape).clip(CircleShape).background(Color.Black), contentAlignment = Alignment.Center) {
                    LucideIcon(if (mode == "attendance") Lucide.Zap else Lucide.GraduationCap, Neon, size = 20.dp, fill = Neon)
                }
                Spacer(Modifier.weight(1f))
                Row(Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.9f)).tap { }.padding(4.dp)) {
                    listOf("attendance", "marks").forEach { m ->
                        val on = m == mode
                        val bg by androidx.compose.animation.animateColorAsState(if (on) Neon else Color.Transparent, tween(150), label = "segBg")
                        val fg by androidx.compose.animation.animateColorAsState(if (on) Color.Black else Color.White.copy(alpha = 0.4f), tween(150), label = "segFg")
                        Txt(m, 9f, fg,
                            Modifier.clip(CircleShape).background(bg).tap { Haptics.selection(); setMode(m) }.padding(horizontal = 16.dp, vertical = 8.dp),
                            weight = FontWeight.Bold, role = Aonic, tracking = 0.1f, case = Case.Upper)
                    }
                }
            }
            // the collapsed summary hangs below a zero-height container (absolute -bottom-22)
            Box(Modifier.fillMaxWidth()) {
                if (open) MetricList(mode, critical, recent)
                else Box(Modifier.fillMaxWidth().layout { m, cons ->
                    val p = m.measure(cons)
                    layout(p.width, 0) { p.place(0, 88.dp.roundToPx() - p.height) }
                }) { MetricSummary(mode, if (mode == "attendance") overallAttendance else overallMarks) }
            }
        }
    }
}

@Composable
private fun MetricSummary(mode: String, value: Int) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { a.animateTo(1f, tween(300, 100)) }
    Row(Modifier.fillMaxWidth().graphicsLayer { alpha = a.value }, verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            Txt(if (mode == "attendance") "overall" else "average", 10f, Color.Black.copy(alpha = 0.3f), Modifier.padding(bottom = 4.dp),
                weight = FontWeight.Bold, role = Aonic, tracking = 0.1f, case = Case.Upper)
            Txt(if (mode == "attendance") "you are\ndoing well" else "academic\nperformance", 28f, Color.Black,
                weight = FontWeight.Bold, role = Aonic, leading = 0.95f, case = Case.Lower)
        }
        // ScoreCounter: counts from the last value over 0.8s, circOut
        val shown = remember { Animatable(0f) }
        LaunchedEffect(value) { shown.animateTo(value.toFloat(), tween(800, easing = CircOut)) }
        Txt(
            androidx.compose.ui.text.buildAnnotatedString {
                append(Math.round(shown.value).toString())
                pushStyle(androidx.compose.ui.text.SpanStyle(fontSize = androidx.compose.ui.unit.TextUnit(34f, androidx.compose.ui.unit.TextUnitType.Sp), color = Color.Black.copy(alpha = 0.2f), letterSpacing = androidx.compose.ui.unit.TextUnit(0f, androidx.compose.ui.unit.TextUnitType.Sp)))
                append("%"); pop()
            },
            80f, Color.Black, weight = FontWeight.Black, role = Urbanosta, tracking = -0.04f, leading = 0.7f,
        )
    }
}

@Composable
private fun MetricList(mode: String, critical: List<Triple<String, Int, Boolean>>, recent: List<com.ratiod.portalprobe.logic.MarkSubject>) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { a.animateTo(1f, tween(300, 100)) }
    Column(Modifier.padding(top = 24.dp).fillMaxWidth().graphicsLayer { alpha = a.value }, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Txt(if (mode == "attendance") "needs attention" else "academic status", 14f, Color.Black.copy(alpha = 0.4f), weight = FontWeight.Bold, role = Aonic, case = Case.Lower)
            Box(Modifier.padding(start = 16.dp).weight(1f).height(1.dp).background(Color.Black.copy(alpha = 0.1f)))
        }
        val card = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.Black.copy(alpha = 0.1f)).padding(16.dp)
        if (mode == "attendance") {
            if (critical.isNotEmpty()) critical.forEach { (name, req, practical) ->
                Row(card, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.fillMaxWidth(0.6f)) {
                        if (practical) Txt("practical", 8f, Volt, Modifier.padding(bottom = 4.dp), weight = FontWeight.Black, tracking = 0.1f, case = Case.Upper)
                        Txt(name, 13f, Color.Black, weight = FontWeight.Bold, role = Aonic, leading = 1.25f, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                    }
                    Spacer(Modifier.weight(1f))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        LucideIcon(Lucide.AlertTriangle, Hot, size = 14.dp)
                        Txt("$req required", 14f, Hot, weight = FontWeight.Black, role = Aonic, case = Case.Lower)
                    }
                }
            } else Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.Black.copy(alpha = 0.05f)).padding(16.dp), contentAlignment = Alignment.Center) {
                Txt("attendance is safe", 12f, Color.Black.copy(alpha = 0.6f), weight = FontWeight.Bold, role = Aonic)
            }
        } else {
            if (recent.isNotEmpty()) recent.forEach { m ->
                Row(card, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.fillMaxWidth(0.7f)) {
                        Txt(m.testName, 8f, Volt, Modifier.padding(bottom = 4.dp), weight = FontWeight.Black, tracking = 0.1f, case = Case.Upper)
                        Txt(m.title, 13f, Color.Black, weight = FontWeight.Bold, role = Aonic, leading = 1.25f, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                    }
                    Spacer(Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Txt(com.ratiod.portalprobe.data.jsNum(m.totalGot), 18f, Color.Black, Modifier.alignByBaseline(), weight = FontWeight.Black, role = Urbanosta)
                        Txt("/${com.ratiod.portalprobe.data.jsNum(m.totalMax)}", 10f, Color.Black.copy(alpha = 0.4f), Modifier.alignByBaseline(), weight = FontWeight.Bold)
                    }
                }
            } else Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.Black.copy(alpha = 0.05f)).padding(16.dp), contentAlignment = Alignment.Center) {
                Txt("no marks data available", 12f, Color.Black.copy(alpha = 0.6f), weight = FontWeight.Bold, role = Aonic)
            }
        }
    }
}
