package com.ratiod.portalprobe.ui.minimal

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ratiod.portalprobe.data.AppState
import com.ratiod.portalprobe.data.get
import com.ratiod.portalprobe.data.list
import com.ratiod.portalprobe.data.truthy
import com.ratiod.portalprobe.logic.AttStatus
import com.ratiod.portalprobe.logic.ClassCancellations
import com.ratiod.portalprobe.logic.FlavorText
import com.ratiod.portalprobe.logic.PredictAction
import com.ratiod.portalprobe.logic.ProcessedSubject
import com.ratiod.portalprobe.logic.attendanceAcronym
import com.ratiod.portalprobe.logic.getBaseAttendance
import com.ratiod.portalprobe.logic.getImpactMap
import com.ratiod.portalprobe.logic.getOverallStats
import com.ratiod.portalprobe.logic.getProcessedList
import com.ratiod.portalprobe.logic.getRecoveryDate
import com.ratiod.portalprobe.logic.getStatus
import com.ratiod.portalprobe.logic.key
import com.ratiod.portalprobe.logic.today
import com.ratiod.portalprobe.ui.LocalBottomChrome
import com.ratiod.portalprobe.ui.LocalOverlayOpen
import com.ratiod.portalprobe.ui.avatar.UserAvatar
import com.ratiod.portalprobe.ui.common.Bezier
import com.ratiod.portalprobe.ui.common.FullSheet
import com.ratiod.portalprobe.ui.common.Haptics
import com.ratiod.portalprobe.ui.common.dashedBorder
import com.ratiod.portalprobe.ui.common.entrance
import com.ratiod.portalprobe.ui.common.framerSpring
import com.ratiod.portalprobe.ui.common.pressTap
import com.ratiod.portalprobe.ui.common.rememberPullToRefresh
import com.ratiod.portalprobe.ui.common.rememberSpin
import com.ratiod.portalprobe.ui.common.safePadding
import com.ratiod.portalprobe.ui.common.tap
import com.ratiod.portalprobe.ui.icons.Lucide
import com.ratiod.portalprobe.ui.icons.LucideIcon
import com.ratiod.portalprobe.ui.state.rememberAcademia
import com.ratiod.portalprobe.ui.state.rememberEventTick
import com.ratiod.portalprobe.ui.theme.Case
import com.ratiod.portalprobe.ui.theme.FontRole
import com.ratiod.portalprobe.ui.theme.R8
import com.ratiod.portalprobe.ui.theme.Txt
import kotlinx.serialization.json.JsonObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Red = Color(0xFFFF4D4D)
private val Sky = Color(0xFF0EA5E9)
private val Orange = Color(0xFFF97316)
private val Amber = Color(0xFFF59E0B)
private val Amber400 = Color(0xFFFBBF24)
private val MonthDay = DateTimeFormatter.ofPattern("MMM d", Locale.US)

/** A subject row with everything the cards show (Attendance.tsx processedList). */
private class AttRow(
    val p: ProcessedSubject,
    val displayCode: String,
    val percent: String,
    val original: AttStatus,
    val recovery: LocalDate?,
) {
    val s get() = p.subject
    val status get() = p.pred.status
    val hasChanged get() = status.value != original.value || status.label != original.label
}

/** themes/minimalist/attendance/Attendance.tsx */
@Composable
fun MinimalAttendance(data: JsonObject?) {
    val c = R8.colors
    val academia = rememberAcademia(data)
    val seed by AppState.profileSeed.collectAsState()
    val cancelTick = rememberEventTick(ClassCancellations.EVENT)
    val cancelled = remember(cancelTick) { ClassCancellations.load() }
    val setOverlay = LocalOverlayOpen.current

    var overlay by remember { mutableStateOf(false) }
    var predicting by remember { mutableStateOf(false) }
    var action by remember { mutableStateOf(PredictAction.Leave) }
    var rangeMode by remember { mutableStateOf(false) }
    val selected = remember { mutableStateMapOf<String, PredictAction>() }
    var rangeStart by remember { mutableStateOf<String?>(null) }
    var rangeEnd by remember { mutableStateOf<String?>(null) }
    var month by remember { mutableStateOf(YearMonth.now()) }
    LaunchedEffect(overlay) { setOverlay(overlay) }

    val attendance = data["attendance"]
    val isPortal = remember(data) { data["isPortal"].truthy || data["portal_cookies"].truthy || attendance.list.any { it["isPortal"].truthy } }
    val base = remember(attendance, isPortal) { getBaseAttendance(attendance, isPortal) }
    val schedule = academia.effectiveSchedule
    val calendar = academia.calendar
    val picks = selected.toMap()

    val impact = remember(predicting, picks, academia, base, cancelled) {
        if (!predicting || picks.isEmpty()) emptyMap() else getImpactMap(picks, calendar, schedule, base, cancelled)
    }
    val rows = remember(base, impact, predicting, picks, action, academia, cancelled) {
        getProcessedList(base, impact, predicting).map { p ->
            val s = p.subject
            AttRow(
                p,
                attendanceAcronym(s.title).ifEmpty { s.code.ifEmpty { "SUB" } },
                String.format(Locale.US, "%.1f", p.pred.pct),
                getStatus(s.pctValue, s.conducted, s.present),
                getRecoveryDate(s, calendar, schedule, picks, cancelled),
            )
        }
    }
    val actionRequired = rows.filter { !it.status.safe }.sortedByDescending { it.status.value ?: 0 }
    val safeRows = rows.filter { it.status.safe }.sortedWith(
        compareBy<AttRow> { if (it.p.pred.sessionsAffected) 0 else 1 }.thenBy { it.status.value ?: 0 })
    val overall = remember(rows) { getOverallStats(rows.map { it.p }) }
    val emergencyRoast = remember(rows.size) { FlavorText.roast("cooked", "header") }

    val holidays = remember(calendar) {
        calendar.filter { ev ->
            ev.type == "holiday" || ev.order == "-" || ev.order == "0" || ev.description.lowercase().contains("holiday")
        }.map { it.date.key() }.toSet()
    }
    val dayOrders = remember(calendar) {
        calendar.filter { it.order.isNotEmpty() && it.order != "-" && it.order != "0" }.associate { it.date.key() to it.order }
    }
    fun isWeekend(d: LocalDate) = d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY
    fun clickDate(d: LocalDate) {
        val k = d.key()
        if (isWeekend(d) || k in holidays) return
        if (!rangeMode) {
            if (selected[k] == action) selected.remove(k) else selected[k] = action
        } else if (rangeStart == null || rangeEnd != null) {
            rangeStart = k; rangeEnd = null; selected[k] = action
        } else {
            rangeEnd = k
            var a = LocalDate.parse(rangeStart); var b = d
            if (a.isAfter(b)) a = b.also { b = a }
            var x = a
            while (!x.isAfter(b)) { if (!isWeekend(x) && x.key() !in holidays) selected[x.key()] = action; x = x.plusDays(1) }
        }
    }

    val pull = rememberPullToRefresh { AppState.refreshAsync() }
    pull.enabled = !overlay
    val isUpdating by AppState.isUpdating.collectAsState()
    val chrome = LocalBottomChrome.current
    val contentKey = "$predicting-${picks.size}-$action"
    var item = 0
    fun stagger(): Modifier = Modifier.entrance(20 + 40 * (item++), yFrom = -20f, yDurationMs = 500, opacityDurationMs = 500,
        opacityEasing = Bezier, scaleFrom = 0.98f, scaleDurationMs = 500, key = contentKey)

    Box(Modifier.fillMaxSize().background(c.bg)) {
        val spin = rememberSpin(1000, pull.isRefreshing || isUpdating && pull.pullY > 0f)
        Box(Modifier.fillMaxWidth().padding(top = 32.dp).graphicsLayer {
            alpha = (pull.pullY / 60f).coerceAtMost(1f); translationY = pull.pullY * 0.3f * density
        }, contentAlignment = Alignment.TopCenter) {
            LucideIcon(Lucide.Loader, c.muted, Modifier.rotate(if (pull.isRefreshing) spin.value else pull.pullY * 2f), size = 24.dp)
        }

        Column(
            Modifier.fillMaxSize().nestedScroll(pull.connection).graphicsLayer { translationY = pull.pullY * density }
                .verticalScroll(rememberScrollState()).background(c.bg)
                .padding(start = 24.dp, end = 24.dp, top = 40.dp, bottom = chrome + 120.dp),
        ) {
            if (base.isEmpty()) {
                EmptyAttendance(isPortal, stagger())
                return@Column
            }
            // header
            Column(stagger().fillMaxWidth().padding(top = 8.dp, bottom = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (!isPortal) Txt("overall attendance", 12f, c.muted, Modifier.padding(bottom = 12.dp), weight = FontWeight.Bold, role = FontRole.Heading, tracking = 0.3f, case = Case.Lower)
                else Txt("student portal", 12f, Amber400,
                    Modifier.padding(bottom = 16.dp).clip(CircleShape).background(Amber.copy(alpha = 0.15f)).border(1.dp, Amber.copy(alpha = 0.3f), CircleShape).padding(horizontal = 20.dp, vertical = 10.dp),
                    weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.25f, case = Case.Upper)
                run {
                    val size = (com.ratiod.portalprobe.ui.common.viewportWidth() * 0.17f).coerceIn(48f, 120f)
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Txt(String.format(Locale.US, "%.1f", overall.pct), size, c.text, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, leading = 0.8f)
                        Txt("%", 40f, c.muted, weight = FontWeight.Bold, role = FontRole.Heading)
                    }
                }
                if (isPortal) Txt(
                    androidx.compose.ui.text.buildAnnotatedString {
                        withStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold, color = Amber400)) { append("note:") }
                        append(" this is a temporary and fragile fallback.\nstudent portal displays theory & practical hours combined.")
                    },
                    10f, Amber400.copy(alpha = 0.8f), Modifier.padding(top = 16.dp).widthIn(max = 360.dp),
                    weight = FontWeight.Medium, role = FontRole.Heading, tracking = -0.025f, leading = 1.625f, align = TextAlign.Center,
                )
            }

            // predict button / predicting banner
            Box(stagger().fillMaxWidth().padding(bottom = 32.dp)) {
                if (!predicting) CalcButton("predict", "calculate future attendance") { Haptics.selection(); overlay = true }
                else PredictingBanner(picks, onOpen = { overlay = true }) {
                    Haptics.selection(); predicting = false; selected.clear(); rangeStart = null; rangeEnd = null
                }
            }

            if (actionRequired.isNotEmpty()) Column(
                Modifier.entrance(0, yFrom = -20f, yDurationMs = 400, opacityDurationMs = 400, key = contentKey)
                    .fillMaxWidth().padding(bottom = 48.dp).clip(RoundedCornerShape(32.dp)).background(c.secondary.copy(alpha = 0.05f))
                    .dashedBorder(2.dp, c.secondary.copy(alpha = 0.5f), 32.dp, 12.dp, 16.dp).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                SectionLabel("action required", Red, Red.copy(alpha = 0.2f))
                actionRequired.forEach { r -> ActionCard(r, predicting) }
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                    UserAvatar(seed, Modifier.size(16.dp).alpha(0.8f))
                    Txt(emergencyRoast.ifEmpty { "cooked." }, 11f, Red, Modifier.alpha(0.8f), weight = FontWeight.Bold, tracking = 0.1f, case = Case.Lower)
                }
            }

            Column(Modifier.entrance(0, yFrom = 10f, yDurationMs = 300, opacityDurationMs = 300, key = contentKey).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.padding(horizontal = 4.dp).padding(bottom = 8.dp)) { SectionLabel("subjects", c.muted, c.text.copy(alpha = 0.1f)) }
                safeRows.forEach { r -> SafeCard(r, predicting) }
            }
        }

        PageWord("attendance", chrome)
    }

    PredictSheet(
        open = overlay, onClose = { overlay = false }, action = action, onAction = { action = it },
        month = month, onMonth = { month = it }, holidays = holidays, dayOrders = dayOrders,
        rangeMode = rangeMode, onRangeMode = { on -> rangeMode = on; rangeStart = null; rangeEnd = null; selected.clear() },
        selected = picks, onDate = ::clickDate,
        onRevert = { selected.clear(); predicting = false },
        onConfirm = { if (selected.isNotEmpty()) { predicting = true; overlay = false } },
    )
}

@Composable
private fun EmptyAttendance(isPortal: Boolean, modifier: Modifier) {
    val bounce = rememberInfiniteTransition(label = "dino")
    val y by bounce.animateFloat(0f, -25f, infiniteRepeatable(tween(500, easing = com.ratiod.portalprobe.ui.common.EaseOut), RepeatMode.Reverse), label = "y")
    val pulse by bounce.animateFloat(1f, 0.5f, infiniteRepeatable(tween(1000), RepeatMode.Reverse), label = "pulse")
    Column(modifier.fillMaxWidth().heightIn(min = 450.dp).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Txt("🦖", 60f, Color.Unspecified, Modifier.padding(bottom = 24.dp).graphicsLayer { translationY = y * density })
        Txt("zoho ate your attendance", 20f, Red, Modifier.padding(bottom = 8.dp), weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.1f, case = Case.Upper, align = TextAlign.Center)
        Txt("academia is either digesting your records or hasn't generated your classes yet.", 14f, Red.copy(alpha = 0.7f),
            Modifier.widthIn(max = 320.dp).padding(bottom = 24.dp), case = Case.Lower, align = TextAlign.Center)
        Txt("↓ pull down to search the dino's stomach ↓", 10f, Red.copy(alpha = 0.5f), Modifier.alpha(pulse), weight = FontWeight.Black, tracking = 0.2f, case = Case.Upper, align = TextAlign.Center)
        if (!isPortal) {
            val c = R8.colors
            Txt("try student portal", 12f, c.bg,
                Modifier.padding(top = 24.dp).shadow(20.dp, RoundedCornerShape(16.dp), spotColor = c.highlight.copy(alpha = 0.2f)).clip(RoundedCornerShape(16.dp)).background(c.highlight)
                    .pressTap(0.95f) { Haptics.selection(); AppState.portalAuthOpen.value = true }.padding(horizontal = 24.dp, vertical = 14.dp),
                weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.2f, case = Case.Upper)
        }
    }
}

@Composable
internal fun SectionLabel(text: String, color: Color, rule: Color) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Txt(text, 12f, color, weight = FontWeight.Bold, role = FontRole.Heading, tracking = 0.25f, case = Case.Lower, softWrap = false)
        Box(Modifier.weight(1f).height(1.5.dp).clip(CircleShape).background(rule))
    }
}

/** Bordered button. The web also stacks a `bg-theme-text` block under it, but that class is undefined, so it never shows. */
@Composable
internal fun RaisedCard(fill: Color, onClick: (() -> Unit)?, content: @Composable () -> Unit) {
    val c = R8.colors
    val shape = RoundedCornerShape(24.dp)
    Box(Modifier.fillMaxWidth()) {
        Box(
            Modifier.fillMaxWidth().clip(shape).background(fill).border(1.5.dp, c.text, shape)
                .let { if (onClick != null) it.pressTap(0.98f, onClick = onClick) else it }.padding(16.dp),
        ) { content() }
    }
}

@Composable
internal fun CalcButton(title: String, subtitle: String, icon: com.ratiod.portalprobe.ui.icons.LucideIconData = Lucide.Calculator, onClick: () -> Unit) {
    val c = R8.colors
    RaisedCard(c.bg, onClick) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(c.surface), contentAlignment = Alignment.Center) {
                LucideIcon(icon, c.text, size = 20.dp, strokeWidth = 2.5f)
            }
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Txt(title, 14f, c.text, weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.1f, leading = 1f, case = Case.Upper)
                Txt(subtitle, 10f, c.muted, Modifier.padding(top = 4.dp), weight = FontWeight.Bold, tracking = 0.05f, case = Case.Lower)
            }
            Box(Modifier.size(38.dp)) {
                Box(Modifier.size(36.dp).offset(2.dp, 2.dp).clip(CircleShape).background(c.text)) // the 2px hard shadow
                Box(Modifier.size(36.dp).clip(CircleShape).background(c.surface).border(1.dp, c.border, CircleShape),
                    contentAlignment = Alignment.Center) { LucideIcon(Lucide.ChevronRight, c.text, size = 20.dp, strokeWidth = 3f) }
            }
        }
    }
}

@Composable
private fun PredictingBanner(picks: Map<String, PredictAction>, onOpen: () -> Unit, onCancel: () -> Unit) {
    val c = R8.colors
    val pulse = rememberInfiniteTransition(label = "p").animateFloat(1f, 0.4f, infiniteRepeatable(tween(1000), RepeatMode.Reverse), label = "p")
    val summary = picks.keys.sorted().joinToString(", ") { k ->
        val t = LocalDate.parse(k).format(MonthDay)
        if (picks[k] == PredictAction.Od) "$t (OD/ML)" else t
    }
    RaisedCard(c.emphasis, null) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(c.bg.copy(alpha = 0.1f)), contentAlignment = Alignment.Center) {
                Box(Modifier.size(8.dp).alpha(pulse.value).clip(CircleShape).background(c.bg))
            }
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Txt("predicting", 14f, c.bg, weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.1f, leading = 1f, case = Case.Upper)
                Txt("${picks.size} ${if (picks.size == 1) "day" else "days"}: $summary", 11f, c.bg, Modifier.padding(top = 4.dp).widthIn(max = 240.dp),
                    weight = FontWeight.Bold, tracking = 0.025f, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(c.bg.copy(alpha = 0.1f)).border(1.dp, c.bg.copy(alpha = 0.1f), CircleShape)
                    .pressTap(0.9f) { Haptics.selection(); onOpen() }, contentAlignment = Alignment.Center) {
                    LucideIcon(Lucide.ChevronRight, c.bg, size = 18.dp, strokeWidth = 2.5f)
                }
                Box(Modifier.size(36.dp).clip(CircleShape).background(Red.copy(alpha = 0.2f)).border(1.dp, Red.copy(alpha = 0.2f), CircleShape)
                    .pressTap(0.9f, onClick = onCancel), contentAlignment = Alignment.Center) {
                    LucideIcon(Lucide.X, Red, size = 18.dp, strokeWidth = 2.5f)
                }
            }
        }
    }
}

@Composable
private fun BigValue(value: Int?, color: Color) {
    if (value != null) Txt(value.toString(), 51.2f, color, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, leading = 0.8f)
    else Txt("n/a", 20f, color, Modifier.alpha(0.4f).offset(y = (-8).dp), weight = FontWeight.Bold, role = FontRole.Heading)
}

@Composable
private fun CardRight(r: AttRow, predicting: Boolean, main: Color, sub: Color, nameSize: Float, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.End) {
        Row(Modifier.padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (r.s.isPractical) Txt("practical", 9f, Sky, Modifier.clip(RoundedCornerShape(6.dp)).background(Sky.copy(alpha = 0.1f)).padding(horizontal = 8.dp, vertical = 2.dp),
                weight = FontWeight.Bold, tracking = 0.25f, case = Case.Upper)
            Txt(r.displayCode, 16f, main, weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.1f, leading = 1.1f, case = Case.Upper, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Txt(r.s.title.lowercase(), nameSize, sub, Modifier.fillMaxWidth(), weight = FontWeight.Medium, tracking = 0.025f, leading = 1.1f,
            align = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val frac = if (predicting) "${r.p.predPresent}/${r.p.predConducted}" else if (r.s.conducted > 0) "${r.s.present}/${r.s.conducted}" else "—"
            Txt(frac, 12f, main, Modifier.alpha(0.7f), weight = FontWeight.Bold)
            Box(Modifier.size(3.dp).alpha(0.4f).clip(CircleShape).background(main))
            Txt("${r.percent}%", 16f, main, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f)
        }
    }
}

@Composable
private fun ActionCard(r: AttRow, predicting: Boolean) {
    val c = R8.colors
    val shape = RoundedCornerShape(18.dp)
    val changed = predicting && r.hasChanged
    Row(
        Modifier.fillMaxWidth().shadow(1.dp, shape).clip(shape).background(c.surface)
            .let { if (changed) it.dashedBorder(2.dp, c.text.copy(alpha = 0.4f), 18.dp, 6.dp, 4.dp) else it.border(1.5.dp, Red.copy(alpha = 0.2f), shape) }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.widthIn(min = 80.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (changed) Row(
                Modifier.padding(bottom = 6.dp).clip(CircleShape).background(Red.copy(alpha = 0.1f)).border(1.dp, Red.copy(alpha = 0.2f), CircleShape).padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Txt(r.original.value?.toString() ?: "—", 10f, Red, Modifier.alpha(0.4f), weight = FontWeight.Bold)
                LucideIcon(Lucide.ChevronRight, Red.copy(alpha = 0.4f), size = 8.dp)
                Txt(r.status.value?.toString() ?: "—", 10f, Red, weight = FontWeight.Black)
            }
            BigValue(r.status.value, Red)
            if (r.status.label == "recover" && r.recovery != null) Row(
                Modifier.padding(top = 6.dp).clip(CircleShape).background(Red.copy(alpha = 0.1f)).border(1.dp, Red.copy(alpha = 0.1f), CircleShape).padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Txt("recover :", 7f, Red.copy(alpha = 0.6f), weight = FontWeight.Black, tracking = 0.1f, case = Case.Upper, softWrap = false)
                Txt(r.recovery.format(MonthDay).uppercase(), 8.5f, Red, weight = FontWeight.Black, softWrap = false)
            } else if (!changed) Txt(r.status.label, 10f, Red.copy(alpha = 0.7f), Modifier.padding(top = 4.dp), weight = FontWeight.Bold, tracking = 0.1f, case = Case.Upper, align = TextAlign.Center)
        }
        CardRight(r, predicting, Red, Red.copy(alpha = 0.7f), 12f, Modifier.weight(1f).padding(start = 16.dp))
    }
}

@Composable
private fun SafeCard(r: AttRow, predicting: Boolean) {
    val c = R8.colors
    val shape = RoundedCornerShape(24.dp)
    val changed = predicting && r.hasChanged
    val prac = r.s.isPractical
    val main = if (prac) Sky else c.text
    Row(
        Modifier.entrance(0, yFrom = 10f, yDurationMs = 250, opacityDurationMs = 250).fillMaxWidth().shadow(1.dp, shape).clip(shape).background(c.surface)
            .let { if (changed) it.dashedBorder(2.dp, c.text.copy(alpha = 0.4f), 24.dp, 6.dp, 4.dp) else it.border(1.5.dp, c.subtle, shape) }
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.widthIn(min = 80.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            BigValue(r.status.value, main)
            if (changed) Row(
                Modifier.padding(top = 6.dp).clip(CircleShape).background(c.surface).border(1.dp, c.subtle, CircleShape).padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Txt(r.original.value?.toString() ?: "—", 10f, main, Modifier.alpha(0.4f), weight = FontWeight.Bold)
                LucideIcon(Lucide.ChevronRight, main.copy(alpha = 0.4f), size = 8.dp)
                Txt(r.status.value?.toString() ?: "n/a", 10f, main, weight = FontWeight.Black)
            } else Txt(r.status.label, 10f, if (prac) Sky.copy(alpha = 0.7f) else c.text.copy(alpha = 0.4f), Modifier.padding(top = 4.dp),
                weight = FontWeight.Bold, tracking = 0.1f, case = Case.Upper, align = TextAlign.Center)
            if (changed && r.original.label != r.status.label) Txt("${r.original.label} → ${r.status.label}", 8f, main, Modifier.padding(top = 4.dp).alpha(0.6f),
                weight = FontWeight.Black, tracking = -0.05f, case = Case.Upper, align = TextAlign.Center)
        }
        CardRight(r, predicting, main, if (prac) Sky.copy(alpha = 0.7f) else c.text.copy(alpha = 0.5f), 13f, Modifier.weight(1f).padding(start = 16.dp))
    }
}

// ---------------------------------------------------------------- predict sheet (Predict.tsx)

@Composable
internal fun PredictSheet(
    open: Boolean, onClose: () -> Unit,
    action: PredictAction, onAction: (PredictAction) -> Unit,
    month: YearMonth, onMonth: (YearMonth) -> Unit,
    holidays: Set<String>, dayOrders: Map<String, String>,
    rangeMode: Boolean, onRangeMode: (Boolean) -> Unit,
    selected: Map<String, PredictAction>, onDate: (LocalDate) -> Unit,
    onRevert: () -> Unit, onConfirm: () -> Unit,
) {
    val c = R8.colors
    var showOrder by remember { mutableStateOf(false) }
    FullSheet(open, onClose, c.bg, enterSpec = framerSpring(25f, 200f), closeDistance = 150f, elastic = 0.6f) {
        Column(Modifier.fillMaxSize().safePadding(top = 40.dp, bottom = 24.dp).padding(horizontal = 24.dp)) {
            SheetHandle(Modifier.padding(bottom = 24.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Txt("predict", 32f, c.text, weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.15f, leading = 1f, case = Case.Upper)
                    Txt(when (action) { PredictAction.Leave -> "plan your leaves"; PredictAction.Attend -> "plan your presence"; PredictAction.Od -> "plan your od/ml" },
                        10f, c.highlight, Modifier.padding(top = 6.dp), weight = FontWeight.Bold, tracking = 0.2f, case = Case.Lower)
                }
                Box(Modifier.size(40.dp).clip(CircleShape).background(c.surface).pressTap(0.9f) { Haptics.selection(); onClose() }, contentAlignment = Alignment.Center) {
                    LucideIcon(Lucide.X, c.text, size = 20.dp, strokeWidth = 2.5f)
                }
            }
            Column(Modifier.weight(1f).fillMaxWidth().padding(top = 24.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
                Segmented(Modifier.padding(bottom = 12.dp), radius = 16, listOf(
                    Seg("leaves", action == PredictAction.Leave, Red) { onAction(PredictAction.Leave) },
                    Seg("od/ml", action == PredictAction.Od, Orange) { onAction(PredictAction.Od) },
                ), textSize = 11f, tracking = 0f)
                Row(Modifier.fillMaxWidth().padding(bottom = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                    RoundIcon(Lucide.ChevronLeft) { onMonth(month.minusMonths(1)) }
                    Txt("${month.month.getDisplayName(java.time.format.TextStyle.FULL, Locale.US)} ${month.year}", 16f, c.text, Modifier.weight(1f),
                        weight = FontWeight.Black, role = FontRole.Heading, case = Case.Upper, align = TextAlign.Center)
                    RoundIcon(Lucide.ChevronRight) { onMonth(month.plusMonths(1)) }
                }
                Column(Modifier.fillMaxWidth().padding(bottom = 16.dp).clip(RoundedCornerShape(24.dp)).background(c.surface).border(1.dp, c.subtle, RoundedCornerShape(24.dp)).padding(20.dp)) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Txt("select dates", 10f, c.muted, Modifier.weight(1f), weight = FontWeight.Bold, role = FontRole.Heading, tracking = 0.1f, case = Case.Upper)
                        Row(Modifier.clip(RoundedCornerShape(10.dp)).background(c.bg).padding(2.dp)) {
                            listOf("dates" to false, "day order" to true).forEach { (label, v) ->
                                val on = showOrder == v
                                Txt(label, 9f, if (on) c.text else c.muted,
                                    Modifier.clip(RoundedCornerShape(8.dp)).background(if (on) c.faint else Color.Transparent).tap { Haptics.selection(); showOrder = v }.padding(horizontal = 10.dp, vertical = 4.dp),
                                    weight = FontWeight.Bold, role = FontRole.Heading, tracking = 0.1f, case = Case.Upper)
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("s", "m", "t", "w", "t", "f", "s").forEach { d ->
                            Txt(d, 11f, c.muted, Modifier.weight(1f), weight = FontWeight.Bold, role = FontRole.Heading, case = Case.Upper, align = TextAlign.Center)
                        }
                    }
                    val offset = month.atDay(1).dayOfWeek.value % 7
                    val cells = (List(offset) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }).chunked(7)
                    val now = today()
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        cells.forEach { week ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                (0 until 7).forEach { i ->
                                    val d = week.getOrNull(i)
                                    Box(Modifier.weight(1f).aspectRatio(1f)) {
                                        if (d != null) DayCell(d, now, action, holidays, dayOrders, showOrder, selected[d.key()], onDate)
                                    }
                                }
                            }
                        }
                    }
                }
                Segmented(Modifier, radius = 16, listOf(
                    Seg("single day", !rangeMode, null) { onRangeMode(false) },
                    Seg("date range", rangeMode, null) { onRangeMode(true) },
                ), textSize = 10f, tracking = 0.1f)
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(24.dp)).background(c.surface).border(1.dp, c.subtle, RoundedCornerShape(24.dp)).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.padding(start = 8.dp).weight(1f)) {
                    Txt("total days", 12f, c.muted, Modifier.padding(bottom = 2.dp), weight = FontWeight.Bold, tracking = 0.1f, case = Case.Lower)
                    Txt(selected.size.toString(), 28f, c.text, weight = FontWeight.Black, role = FontRole.Heading)
                }
                if (selected.isNotEmpty()) Txt("revert", 12f, c.muted,
                    Modifier.clip(RoundedCornerShape(16.dp)).background(c.surface).border(1.dp, c.subtle, RoundedCornerShape(16.dp))
                        .pressTap(0.95f) { Haptics.selection(); onRevert() }.padding(16.dp),
                    weight = FontWeight.Black, role = FontRole.Heading, case = Case.Upper)
                Row(
                    Modifier.shadow(16.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp)).background(c.highlight)
                        .pressTap(0.95f) { Haptics.medium(); onConfirm() }.padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Txt("confirm", 14f, c.bg, weight = FontWeight.Black, role = FontRole.Heading, case = Case.Upper)
                    LucideIcon(Lucide.Check, c.bg, size = 20.dp, strokeWidth = 3f)
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    d: LocalDate, now: LocalDate, action: PredictAction, holidays: Set<String>, dayOrders: Map<String, String>,
    showOrder: Boolean, type: PredictAction?, onDate: (LocalDate) -> Unit,
) {
    val c = R8.colors
    val k = d.key()
    val isPast = d.isBefore(now)
    val isToday = d == now
    val weekend = d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY
    val holiday = k in holidays
    val disabled = weekend || holiday || (if (action == PredictAction.Od) !isPast else isPast)
    val sel = type != null
    val shape = RoundedCornerShape(12.dp)
    val fill = when {
        sel -> if (type == PredictAction.Leave) Red else Orange
        disabled -> Color.Transparent
        isToday -> Sky.copy(alpha = 0.1f)
        else -> c.surface
    }
    val bg by animateColorAsState(fill, tween(150), label = "cell")
    val fg = when { sel -> Color.White; disabled -> c.subtle; isToday -> Sky; else -> c.text }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().alpha(if (!sel && disabled) 0.2f else 1f)
                .let { if (!disabled || sel) it.shadow(if (sel) 10.dp else 6.dp, shape, spotColor = if (sel) fill.copy(alpha = 0.4f) else Color.Black.copy(alpha = 0.25f)) else it }
                .clip(shape).background(bg)
                .let { if (isToday && !sel) it.border(1.dp, Sky.copy(alpha = 0.3f), shape) else it }
                .tap(enabled = !disabled || sel) { Haptics.selection(); onDate(d) },
            contentAlignment = Alignment.Center,
        ) {
            Txt(if (showOrder) dayOrders[k] ?: "–" else d.dayOfMonth.toString(), 15f, fg, weight = FontWeight.Black, role = FontRole.Heading)
        }
        if (isToday && !sel) Box(Modifier.align(Alignment.TopEnd).offset(x = (-4).dp, y = (-4).dp).size(6.dp).clip(CircleShape).background(Sky))
        if (holiday && !weekend) Box(Modifier.align(Alignment.BottomCenter).offset(y = 4.dp).size(4.dp).clip(CircleShape).background(Red))
    }
}

internal class Seg(val label: String, val on: Boolean, val activeFill: Color?, val onClick: () -> Unit)

@Composable
internal fun Segmented(modifier: Modifier, radius: Int, items: List<Seg>, textSize: Float, tracking: Float) {
    val c = R8.colors
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(radius.dp)).background(c.surface).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { s ->
            val fill by animateColorAsState(if (s.on) s.activeFill ?: c.faint else Color.Transparent, tween(200), label = "seg")
            Box(Modifier.weight(1f).clip(RoundedCornerShape((radius - 4).dp)).background(fill).tap { Haptics.selection(); s.onClick() }.padding(vertical = 10.dp),
                contentAlignment = Alignment.Center) {
                Txt(s.label, textSize, if (s.on) (if (s.activeFill != null) Color.White else c.text) else c.muted,
                    weight = FontWeight.Bold, role = FontRole.Heading, tracking = tracking, case = Case.Upper)
            }
        }
    }
}

@Composable
internal fun RoundIcon(icon: com.ratiod.portalprobe.ui.icons.LucideIconData, onClick: () -> Unit) {
    val c = R8.colors
    Box(Modifier.size(40.dp).clip(CircleShape).background(c.surface).pressTap(0.9f) { Haptics.selection(); onClick() }, contentAlignment = Alignment.Center) {
        LucideIcon(icon, c.text, size = 24.dp)
    }
}
