package com.ratiod.portalprobe.ui.minimal

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.ratiod.portalprobe.data.AppState
import com.ratiod.portalprobe.data.Storage
import com.ratiod.portalprobe.data.get
import com.ratiod.portalprobe.data.str
import com.ratiod.portalprobe.data.strOrNull
import com.ratiod.portalprobe.logic.AttendanceSubject
import com.ratiod.portalprobe.logic.ClassEntry
import com.ratiod.portalprobe.logic.ClassCancellations
import com.ratiod.portalprobe.logic.MessMenu
import com.ratiod.portalprobe.logic.calculateOverallAttendance
import com.ratiod.portalprobe.logic.getBaseAttendance
import com.ratiod.portalprobe.logic.getCriticalAttendance
import com.ratiod.portalprobe.logic.getDashboardSchedule
import com.ratiod.portalprobe.logic.getStatus
import com.ratiod.portalprobe.logic.getStatusLogic
import com.ratiod.portalprobe.logic.matchAttendance
import com.ratiod.portalprobe.logic.processAndSortMarks
import com.ratiod.portalprobe.logic.scheduleAcronym
import com.ratiod.portalprobe.logic.toJs
import com.ratiod.portalprobe.ui.avatar.UserAvatar
import com.ratiod.portalprobe.ui.common.Bezier
import com.ratiod.portalprobe.ui.common.Haptics
import com.ratiod.portalprobe.ui.common.Rule
import com.ratiod.portalprobe.ui.common.entrance
import com.ratiod.portalprobe.ui.common.margin
import com.ratiod.portalprobe.ui.common.rememberPullToRefresh
import com.ratiod.portalprobe.ui.common.rememberPulse
import com.ratiod.portalprobe.ui.common.tap
import com.ratiod.portalprobe.ui.icons.Lucide
import com.ratiod.portalprobe.ui.icons.LucideIcon
import com.ratiod.portalprobe.ui.state.DashAlert
import com.ratiod.portalprobe.ui.state.dashboardAlerts
import com.ratiod.portalprobe.ui.state.rememberAcademia
import com.ratiod.portalprobe.ui.state.rememberDashboardCalendar
import com.ratiod.portalprobe.ui.state.rememberEventTick
import com.ratiod.portalprobe.ui.state.rememberMinuteTick
import com.ratiod.portalprobe.ui.theme.Case
import com.ratiod.portalprobe.ui.theme.FontRole
import com.ratiod.portalprobe.ui.theme.R8
import com.ratiod.portalprobe.ui.theme.Txt
import com.ratiod.portalprobe.ui.theme.Tw
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonObject
import java.time.LocalTime

private val Heading = FontRole.Heading
private val Body = FontRole.Body

/** components/desktop/mess/Mess.tsx getCurrentMealAndDay */
fun currentMealAndDay(): Pair<String, String> {
    val days = listOf("monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday")
    val now = java.time.LocalDateTime.now()
    val day = days[now.dayOfWeek.value - 1]
    val m = now.hour * 60 + now.minute
    val meal = when {
        m < 9 * 60 + 30 -> "breakfast"
        m < 14 * 60 -> "lunch"
        m < 18 * 60 -> "snacks"
        m < 21 * 60 + 30 -> "dinner"
        else -> "breakfast"
    }
    return day to meal
}

private data class AttAlert(val name: String, val pctNum: Double, val pct: String, val margin: String, val label: String)

@Composable
fun MinimalDashboard(
    data: JsonObject?,
    onOpenSettings: () -> Unit,
    onNavigate: (String) -> Unit,
    alertsOpen: Boolean,
    setAlertsOpen: (Boolean) -> Unit,
) {
    val c = R8.colors
    val theme = R8.theme
    val isIsrael = theme.isIsrael
    val academia = rememberAcademia(data)
    val cal = rememberDashboardCalendar(academia, data)
    val customName by AppState.customDisplayName.collectAsState()
    val profileSeed by AppState.profileSeed.collectAsState()
    val isUpdating by AppState.isUpdating.collectAsState()
    val minute = rememberMinuteTick()
    val cancelTick = rememberEventTick(ClassCancellations.EVENT)
    val cancelled = remember(cancelTick) { ClassCancellations.load() }

    var showExtra by rememberSaveable { mutableStateOf(false) }
    var messOpen by rememberSaveable { mutableStateOf(false) }

    val pull = rememberPullToRefresh { AppState.refreshAsync() }
    pull.enabled = !alertsOpen

    val (messMeal, messPreview) = remember {
        val (day, meal) = currentMealAndDay()
        meal to (MessMenu.weekly[day]?.get(meal) ?: emptyList()).take(3).joinToString(", ").lowercase()
    }

    val alias = Storage.get("app_alias_name")
    val userName = (customName.ifEmpty { null } ?: alias?.ifEmpty { null }
        ?: data["profile"]["name"].strOrNull?.split(" ")?.firstOrNull()?.ifEmpty { null } ?: "student").lowercase()

    val dept = (data["profile"]["dept"].strOrNull ?: "").lowercase()
    val isTargetAudience = dept.contains("computer science and engineering") && data["profile"]["semester"].str == "4"
    val (exams, breaks) = remember(academia.calendar, isTargetAudience) { dashboardAlerts(academia.calendar, isTargetAudience) }
    val allAlerts = exams + breaks
    var alertIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(allAlerts.size) {
        if (allAlerts.size <= 1) return@LaunchedEffect
        while (true) { delay(3000); alertIndex = (alertIndex + 1) % allAlerts.size }
    }

    val schedule = academia.effectiveSchedule
    val grid = remember(schedule, cal.selectedDay, cal.currentDayOrder, academia.courseMap, minute) {
        getDashboardSchedule(schedule, cal.selectedDay, cal.currentDayOrder, academia.courseMap)
    }
    val status = remember(schedule, cal.currentDayOrder, cal.isHoliday, cal.nextWorkingDayOrder, academia.courseMap, minute) {
        val todayOrder = if (cal.isHoliday) cal.nextWorkingDayOrder ?: 1 else cal.currentDayOrder
        getStatusLogic(schedule, todayOrder, cal.currentDayOrder, academia.courseMap, cal.isHoliday, academia.calendar)
    }
    val currentClass = status.currentClass
    val nextClass = status.nextClass
    val focusClass = nextClass
    val isShowingTomorrow = focusClass != null &&
        status.realDayToTrack != (if (cal.isHoliday) cal.nextWorkingDayOrder ?: 1 else cal.currentDayOrder)
    val focusLabel = if (focusClass != null) {
        if (isShowingTomorrow) (if (cal.isTomorrowHoliday) "next session" else "tomorrow's first") else "next up"
    } else "free time"
    val displayCourse = (focusClass?.name?.ifEmpty { null } ?: "free time").lowercase()
    val words = displayCourse.split(" ")
    val timing = focusClass?.time ?: "--:--"
    val statusClass: ClassEntry? = currentClass ?: nextClass

    val att = remember(data, nextClass, currentClass, cal.currentDayOrder, schedule) {
        val target = nextClass ?: currentClass
        val base = getBaseAttendance(data["attendance"])
        val critical = getCriticalAttendance(data["attendance"])
        var subject: AttendanceSubject? = if (base.isNotEmpty()) {
            base.firstOrNull { a ->
                val crit = critical.firstOrNull() ?: return@firstOrNull false
                a.code.trim().lowercase() == (crit["code"].strOrNull ?: crit["courseCode"].strOrNull ?: "").trim().lowercase()
            } ?: base[0]
        } else null
        if (target != null && base.isNotEmpty()) matchAttendance(target.toJs(), base)?.let { subject = it }
        val s = subject
        val conducted = s?.conducted ?: 0
        val present = s?.present ?: 0
        val pct = if (conducted > 0) present.toDouble() / conducted * 100 else 100.0
        val st = getStatus(pct, conducted, present)
        AttAlert(s?.title?.lowercase()?.ifEmpty { null } ?: "attendance", pct, String.format(java.util.Locale.US, "%.1f", pct),
            st.value?.toString() ?: "null", st.label)
    }
    val category = if (att.pctNum < 75) "cooked" else if (att.pctNum >= 85) "safe" else "danger"
    val sc = if (category == "cooked") c.secondary else c.highlight

    val overallPct = remember(data) { calculateOverallAttendance(data["attendance"]) }
    val latestMark = remember(data, academia.courseMap) { processAndSortMarks(data["marks"], academia.courseMap).firstOrNull() }

    val nextScheduledDay = cal.nextWorkingDayOrder ?: (if (cal.currentDayOrder < 5) cal.currentDayOrder + 1 else 1)
    val isViewingNext = cal.selectedDay == nextScheduledDay && cal.selectedDay != cal.currentDayOrder
    val displayGrid = if (showExtra) grid.standardGrid + grid.extraGrid else grid.standardGrid

    // delayedItemVariants: stagger 0.03s, delay 0.1s, y 0.4s bezier, opacity 0.3s easeOut
    var item = 0
    fun nextDelay() = 100 + 30 * (item++)

    Box(Modifier.fillMaxSize().background(c.bg)) {
        // pull indicator (fixed, behind the content)
        val spin = com.ratiod.portalprobe.ui.common.rememberSpin(1000, pull.isRefreshing || isUpdating && pull.pullY > 0f)
        Box(Modifier.fillMaxWidth().padding(top = 16.dp).graphicsLayer {
            alpha = (pull.pullY / 60f).coerceAtMost(1f)
            translationY = pull.pullY * 0.3f * density
        }, contentAlignment = Alignment.TopCenter) {
            LucideIcon(Lucide.Loader, c.muted, Modifier.rotate(if (pull.isRefreshing) spin.value else pull.pullY * 2f), size = 24.dp)
        }

        Column(
            Modifier.fillMaxSize()
                .nestedScroll(pull.connection)
                .graphicsLayer { translationY = pull.pullY * density }
                .verticalScroll(rememberScrollState())
                .background(c.bg)
                .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = com.ratiod.portalprobe.ui.LocalBottomChrome.current + 24.dp),
        ) {
            // header
            Row(Modifier.fillMaxWidth().padding(bottom = 24.dp).entrance(nextDelay()), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.padding(top = 12.dp).size(50.dp).clip(RoundedCornerShape(16.dp)).background(c.surface)
                        .tap { Haptics.selection(); onOpenSettings() },
                ) { UserAvatar(profileSeed, Modifier.fillMaxSize()) }
                Column(horizontalAlignment = Alignment.End) {
                    Txt(if (isIsrael) "shalom," else "sup!", 16f, c.muted, Modifier.margin(bottom = (-4).dp), FontWeight.SemiBold, Body, Tw.widest, case = Case.Lower)
                    Txt(userName, 25f, c.text, weight = FontWeight.Medium, role = Heading, tracking = Tw.tight, leading = Tw.none, case = Case.Lower)
                }
            }

            if (cal.isHoliday || cal.isTomorrowHoliday) {
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 16.dp).entrance(nextDelay())
                        .background(c.statusBg(c.highlight), RoundedCornerShape(16.dp))
                        .border(1.5.dp, c.statusBorder(c.highlight), RoundedCornerShape(16.dp)).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Txt(if (cal.isHoliday) "🌴" else "😉", Tw.xl, c.text, leadingPx = Tw.xlLh, role = FontRole.Sans)
                    Txt(if (cal.isHoliday) "holiday today! viewing upcoming classes." else "holiday tomorrow! enjoy the break.",
                        13f, c.highlight, weight = FontWeight.Bold, role = Body, tracking = Tw.wide, case = Case.Lower)
                }
            }

            // day order row
            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp, start = 4.dp, end = 4.dp).entrance(nextDelay()),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Txt("Day Order ${cal.selectedDay}", 11f, c.muted, weight = FontWeight.Bold, role = Heading, tracking = 0.2f, case = Case.Upper)
                        val today = cal.selectedDay == cal.currentDayOrder && !cal.isHoliday
                        val upcoming = (cal.isHoliday && cal.selectedDay == cal.nextWorkingDayOrder) || isViewingNext
                        when {
                            today -> Txt("• today", 11f, c.muted, weight = FontWeight.Bold, role = Heading, tracking = 0.2f, case = Case.Upper)
                            upcoming -> Txt("• upcoming", 11f, c.highlight, weight = FontWeight.Black, role = Heading, tracking = Tw.widest, case = Case.Upper)
                            else -> Txt("• selected", 11f, c.muted, weight = FontWeight.Bold, role = Heading, tracking = 0.2f, case = Case.Upper)
                        }
                    }
                    if (grid.extraGrid.isNotEmpty()) {
                        Box(Modifier.clip(CircleShape).background(c.surface).tap { Haptics.selection(); showExtra = !showExtra }
                            .padding(horizontal = 10.dp, vertical = 2.dp)) {
                            Txt(if (showExtra) "hide extra" else "+${grid.extraGrid.size} extra", 9f, c.muted, weight = FontWeight.Bold,
                                role = Body, tracking = Tw.widest, case = Case.Upper, control = true)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LucideIcon(Lucide.ChevronLeft, c.muted, Modifier.tap { Haptics.light(); cal.switchDay(prev = true) }, size = 18.dp)
                    LucideIcon(Lucide.ChevronRight, c.muted, Modifier.tap { Haptics.light(); cal.switchDay(prev = false) }, size = 18.dp)
                }
            }

            // schedule grid — re-keyed per day like <motion.div key={selectedDay}>
            Box(Modifier.entrance(0, yDurationMs = 300, opacityDurationMs = 300, opacityEasing = Bezier, key = cal.selectedDay)) {
                ScheduleGrid(
                    cells = displayGrid,
                    selectedDay = cal.selectedDay,
                    currentDayOrder = cal.currentDayOrder,
                    isHoliday = cal.isHoliday,
                    cancelled = cancelled,
                    cancellationDate = cal.selectedDayDate(academia.calendar),
                    animKey = cal.selectedDay,
                )
            }

            // focus
            Column(Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 32.dp).entrance(nextDelay())) {
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Txt(focusLabel, 14f, c.muted, weight = FontWeight.Bold, role = Heading, tracking = 0.25f, case = Case.Lower, softWrap = false)
                    if (isIsrael) StarOfDavid(c.highlight, Modifier.size(14.dp).rotate(9f).alpha(0.9f))
                    Rule(c.text10, modifier = Modifier.weight(1f))
                    Txt(focusClass?.room ?: "FREE", 13f, c.text, weight = FontWeight.Black, role = Body, tracking = 0.2f, case = Case.Upper, softWrap = false)
                }
                val big = @Composable { text: String, mod: Modifier ->
                    Txt(text, 56f, c.text, mod.padding(vertical = 2.dp), FontWeight.Black, Heading, Tw.tighter, leading = 0.85f,
                        case = Case.Lower, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                }
                val time = @Composable { mod: Modifier ->
                    Txt(timing, Tw.xl, c.muted, mod, FontWeight.Bold, Body, Tw.widest, case = Case.Upper, softWrap = false)
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceBetween) {
                    big(words[0], Modifier.weight(1f, fill = false))
                    if (words.size == 1) time(Modifier.padding(start = 12.dp, bottom = 8.dp))
                }
                if (words.size > 1) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        big(words.drop(1).joinToString(" "), Modifier.weight(1f).alignByBaseline())
                        time(Modifier.alignByBaseline())
                    }
                }

                // status pill
                Row(
                    Modifier.padding(top = 12.dp).fillMaxWidth().clip(CircleShape).background(c.card)
                        .border(1.5.dp, c.borderSubtle, CircleShape).padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        val live = currentClass != null && !cal.isHoliday
                        val pulse = rememberPulse(live)
                        Box(Modifier.size(10.dp).alpha(pulse).background(if (live) c.text else c.text20, CircleShape))
                        val prefix = when {
                            cal.isHoliday -> "holiday • "
                            currentClass != null -> "current class • "
                            isShowingTomorrow -> "first class • "
                            else -> "status • "
                        }
                        val strong = when {
                            cal.isHoliday -> "CHILL"
                            statusClass != null -> scheduleAcronym(statusClass.name.ifEmpty { statusClass.code }).uppercase()
                            else -> "FREE"
                        }
                        val t = buildAnnotatedString {
                            append(prefix)
                            withStyle(SpanStyle(color = c.text, fontWeight = FontWeight.Black, letterSpacing = Tw.widest.em)) { append(strong) }
                        }
                        Txt(t, 14f, c.text70, weight = FontWeight.Bold, role = Body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    val right = when {
                        cal.isHoliday -> "no classes today"
                        statusClass != null -> if (currentClass != null) "ends at ${statusClass.time.split("-").getOrNull(1)?.trim()}"
                            else "starts at ${statusClass.time.split("-")[0].trim()}"
                        else -> "check back later"
                    }
                    Txt(right, Tw.xs, c.muted, Modifier.padding(start = 8.dp), FontWeight.Bold, Body, case = Case.Lower, softWrap = false)
                }
            }

            // cards
            Column(Modifier.fillMaxWidth().entrance(nextDelay()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                DashCard(
                    bg = c.statusBoxBg(sc), border = c.statusBorder(sc), iconBg = c.statusBg(sc),
                    icon = Lucide.CheckCircle, iconTint = sc, title = att.name, titleColor = sc, titleSize = 15f,
                    sub = "${att.pct}% • ${att.margin} ${att.label}", subColor = sc, subSize = 13f, chevron = sc,
                ) { Haptics.medium(); onNavigate("attendance") }

                val markSub = latestMark?.let { "${scheduleAcronym(it.title)} • ${it.displayScore}/${com.ratiod.portalprobe.data.jsNum(it.totalMax)}" } ?: "no recent tests"
                DashCard(
                    bg = c.card, border = c.borderSubtle, iconBg = c.surface, icon = Lucide.GraduationCap, iconTint = c.text,
                    title = "recent marks", titleColor = c.text, titleSize = 15f, sub = markSub, subColor = c.muted, subSize = 13f, chevron = c.subtle,
                ) { Haptics.medium(); onNavigate("marks") }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DashCard(
                        modifier = Modifier.weight(1f), bg = c.text, border = Color.Black.copy(alpha = 0.05f), iconBg = c.bgAlpha,
                        icon = Lucide.Bell, iconTint = c.bg, title = "alerts", titleColor = c.bg, titleSize = 14f,
                        sub = null, subColor = c.bg70, subSize = 12f, chevron = null, endPad = 14,
                        subContent = {
                            val label = allAlerts.getOrNull(alertIndex)?.title?.lowercase()
                                ?: if (overallPct < 75) "attendance cooked" else "all clear"
                            AnimatedContent(alertIndex, transitionSpec = {
                                (fadeIn(tween(300)) + slideInHorizontally(tween(300)) { (5 * density).toInt() }) togetherWith
                                    (fadeOut(tween(300)) + slideOutHorizontally(tween(300)) { -(5 * density).toInt() })
                            }, label = "alert") { _ ->
                                Txt(label, Tw.xs, c.bg70, weight = FontWeight.Medium, role = Body, case = Case.Lower, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        },
                    ) { Haptics.medium(); setAlertsOpen(true) }
                    DashCard(
                        modifier = Modifier.weight(1f), bg = c.card, border = c.borderSubtle, iconBg = c.surface,
                        icon = Lucide.UtensilsCrossed, iconTint = c.text, title = "mess • $messMeal", titleColor = c.text, titleSize = 14f,
                        sub = messPreview.ifEmpty { "view menu" }, subColor = c.muted, subSize = 12f, chevron = null, endPad = 14,
                    ) { Haptics.medium(); messOpen = true }
                }
            }
        }

        Alerts(alertsOpen, { setAlertsOpen(false) }, exams, breaks)
        MessModal(messOpen) { messOpen = false }
    }
}

private val density get() = android.content.res.Resources.getSystem().displayMetrics.density

@Composable
private fun DashCard(
    modifier: Modifier = Modifier,
    bg: Color, border: Color, iconBg: Color,
    icon: com.ratiod.portalprobe.ui.icons.LucideIconData, iconTint: Color,
    title: String, titleColor: Color, titleSize: Float,
    sub: String?, subColor: Color, subSize: Float,
    chevron: Color?,
    endPad: Int = 20,
    subContent: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Row(
        modifier.fillMaxWidth().height(66.dp).clip(shape).background(bg).border(1.5.dp, border, shape).tap(onClick = onClick)
            .padding(start = 8.dp, top = 8.dp, bottom = 8.dp, end = endPad.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (chevron != null) 16.dp else 12.dp),
    ) {
        Box(Modifier.size(50.dp).background(iconBg, RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) {
            LucideIcon(icon, iconTint, size = 20.dp, strokeWidth = 2.5f)
        }
        Column(Modifier.weight(1f).padding(vertical = 2.dp), verticalArrangement = Arrangement.Center) {
            Txt(title, titleSize, titleColor, Modifier.padding(bottom = 2.dp), FontWeight.Bold, Heading, leading = Tw.leadTight,
                case = Case.Lower, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subContent != null) subContent()
            else if (sub != null) Txt(sub, subSize, subColor, weight = FontWeight.Medium, role = Body, case = Case.Lower, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (chevron != null) LucideIcon(Lucide.ChevronRight, chevron, size = 22.dp)
    }
}

/** The two-triangle star drawn inline in the israel theme. */
@Composable
fun StarOfDavid(color: Color, modifier: Modifier, strokeWidth: Float = 2.2f) {
    Canvas(modifier) {
        val s = size.minDimension / 24f
        fun tri(vararg p: Float) = Path().apply { moveTo(p[0] * s, p[1] * s); lineTo(p[2] * s, p[3] * s); lineTo(p[4] * s, p[5] * s); close() }
        val st = Stroke(strokeWidth * s, join = StrokeJoin.Miter)
        drawPath(tri(12f, 2f, 21.5f, 18.5f, 2.5f, 18.5f), color, style = st)
        drawPath(tri(12f, 22f, 2.5f, 5.5f, 21.5f, 5.5f), color, style = st)
    }
}
