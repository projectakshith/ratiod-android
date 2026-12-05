package com.ratiod.portalprobe.ui.brutal

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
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
import com.ratiod.portalprobe.ui.common.Haptics
import com.ratiod.portalprobe.ui.common.pressTap
import com.ratiod.portalprobe.ui.common.tap
import com.ratiod.portalprobe.ui.icons.Lucide
import com.ratiod.portalprobe.ui.icons.LucideIcon
import com.ratiod.portalprobe.ui.minimal.PredictSheet
import com.ratiod.portalprobe.ui.state.rememberAcademia
import com.ratiod.portalprobe.ui.state.rememberEventTick
import com.ratiod.portalprobe.ui.theme.Case
import com.ratiod.portalprobe.ui.theme.FontRole
import com.ratiod.portalprobe.ui.theme.Txt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val Amber = Color(0xFFFFB800)
internal val Mist = Color(0xFFF5F6FC)
private val CircOut = CubicBezierEasing(0f, 0.55f, 0.45f, 1f)
private val MonthDay = DateTimeFormatter.ofPattern("MMM d", Locale.US)

private class BRow(val p: ProcessedSubject, val original: AttStatus, val recovery: LocalDate?) {
    val s get() = p.subject
    val status get() = p.pred.status
    val hasChanged get() = status.value != original.value || status.label != original.label
}

private fun pctColor(pct: Double) = if (pct < 75) Hot else if (pct < 85) Amber else Neon

/** components/themes/brutalist/attendance/Attendance.tsx */
@Composable
fun BrutalAttendance(data: JsonObject?) {
    val academia = rememberAcademia(data)
    val seed by AppState.profileSeed.collectAsState()
    val cancelTick = rememberEventTick(ClassCancellations.EVENT)
    val cancelled = remember(cancelTick) { ClassCancellations.load() }
    val setOverlay = LocalOverlayOpen.current

    var predictMode by remember { mutableStateOf(false) }
    var predicting by remember { mutableStateOf(false) }
    var intro by remember { mutableStateOf(true) }
    var action by remember { mutableStateOf(PredictAction.Leave) }
    var rangeMode by remember { mutableStateOf(false) }
    var rangeStart by remember { mutableStateOf<String?>(null) }
    val selected = remember { mutableStateMapOf<String, PredictAction>() }
    var month by remember { mutableStateOf(YearMonth.now()) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(predictMode) { setOverlay(predictMode) }
    LaunchedEffect(Unit) { delay(800); intro = false }
    LaunchedEffect(predictMode, predicting) {
        if (!predictMode && !predicting) { selected.clear(); action = PredictAction.Leave; rangeStart = null; rangeMode = false }
    }

    val attendance = data["attendance"]
    val isPortal = remember(data) { data["isPortal"].truthy || data["portal_cookies"].truthy || attendance.list.any { it["isPortal"].truthy } }
    val base = remember(attendance, isPortal) { getBaseAttendance(attendance, isPortal) }
    val schedule = academia.effectiveSchedule
    val calendar = academia.calendar
    val picks = selected.toMap()
    val impact = remember(picks, academia, base, cancelled) { if (picks.isEmpty()) emptyMap() else getImpactMap(picks, calendar, schedule, base, cancelled) }
    val rows = remember(base, impact, predicting, picks, academia, cancelled) {
        getProcessedList(base, impact, predicting).map { p ->
            BRow(p, getStatus(p.subject.pctValue, p.subject.conducted, p.subject.present), getRecoveryDate(p.subject, calendar, schedule, picks, cancelled))
        }
    }
    LaunchedEffect(rows) { if (rows.isNotEmpty() && selectedId == null) selectedId = rows[0].s.id }

    val overall = remember(base, impact) {
        val stats = getOverallStats(getProcessedList(base, impact, true))
        val badge = (FlavorText.header[stats.badge]?.firstOrNull() ?: "...").lowercase()
        Triple(badge, stats.tagline, if (stats.badge == "safe") Neon else if (stats.badge == "danger") Amber else Hot)
    }

    val holidays = remember(calendar) {
        calendar.filter { ev -> ev.type == "holiday" || ev.order == "-" || ev.order == "0" || ev.description.lowercase().contains("holiday") }.map { it.date.key() }.toSet()
    }
    val dayOrders = remember(calendar) { calendar.filter { it.order.isNotEmpty() && it.order != "-" && it.order != "0" }.associate { it.date.key() to it.order } }
    fun isWeekend(d: LocalDate) = d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY
    fun clickDate(d: LocalDate) {
        val k = d.key()
        if (d.isBefore(today()) && action != PredictAction.Od) return
        if (isWeekend(d) || k in holidays) return
        if (!rangeMode) {
            if (selected[k] == action) selected.remove(k) else selected[k] = action
        } else if (rangeStart == null) {
            rangeStart = k; selected[k] = action
        } else {
            var a = LocalDate.parse(rangeStart); var b = d
            if (a.isAfter(b)) a = b.also { b = a }
            var x = a
            while (!x.isAfter(b)) { if (!isWeekend(x) && x.key() !in holidays) selected[x.key()] = action; x = x.plusDays(1) }
            rangeStart = null; rangeMode = false
        }
    }

    val active = rows.firstOrNull { it.s.id == selectedId } ?: rows.firstOrNull()
    val activeStat = if (active == null) AttStatus(null, "margin", true) else if (predicting) active.p.pred.status else active.original
    val activePct = if (active == null) 0.0 else if (predicting) active.p.pred.pct else active.s.pctValue
    val tone by animateColorAsState(pctColor(activePct), tween(300), label = "tone")

    val vw = LocalConfiguration.current.screenWidthDp / 100f
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val dens = LocalDensity.current
    val itemY = remember { mutableStateMapOf<String, Int>() }

    BoxWithConstraints(Modifier.fillMaxSize().background(Ink)) {
        val h = maxHeight
        // ---- top 45%: the selected subject
        Box(Modifier.fillMaxWidth().height(h * 0.45f)) {
            AnimatedContent(predicting, transitionSpec = {
                (fadeIn() + scaleIn(initialScale = if (targetState) 0.95f else 1f)) togetherWith (fadeOut() + scaleOut(targetScale = if (initialState) 0.95f else 1f))
            }, label = "head") { pred ->
                Column(Modifier.fillMaxSize().padding(24.dp)) {
                    if (!pred) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        Row(
                            Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.1f)).border(1.dp, Color.White.copy(alpha = 0.05f), CircleShape)
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (activeStat.safe) LucideIcon(Lucide.Zap, tone, size = 12.dp, fill = tone) else LucideIcon(Lucide.AlertCircle, tone, size = 12.dp)
                            Txt(active?.s?.badge ?: "", 10f, tone, weight = FontWeight.Bold, role = FontRole.Mono, tracking = 0.1f, case = Case.Lower)
                        }
                        Spacer(Modifier.weight(1f))
                        Row(
                            Modifier.pressTap(0.95f) { predictMode = true }.clip(CircleShape).background(Color.White).padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LucideIcon(Lucide.Calendar, Color.Black, size = 12.dp)
                            Txt("predict", 10f, Color.Black, weight = FontWeight.Bold, role = FontRole.Mono, tracking = 0.1f, case = Case.Lower)
                        }
                    } else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Txt("prediction active", 10f, Color.White.copy(alpha = 0.4f), Modifier.padding(bottom = 4.dp), weight = FontWeight.Bold, role = FontRole.Mono, tracking = 0.1f, case = Case.Lower)
                            val days = picks.keys.sorted().joinToString(", ") { k ->
                                val t = LocalDate.parse(k).format(MonthDay)
                                if (picks[k] == PredictAction.Od) "$t (OD/ML)" else t
                            }
                            Txt("${picks.size} ${if (picks.size == 1) "day" else "days"}: $days", 14f, Color.White, Modifier.widthIn(max = 280.dp),
                                weight = FontWeight.Bold, role = FontRole.Aonic, tracking = 0.025f, case = Case.Lower, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                        }
                        Box(Modifier.pressTap(0.9f) { predicting = false }.clip(CircleShape).background(Color.White.copy(alpha = 0.1f)).padding(12.dp)) {
                            LucideIcon(Lucide.X, Color.White, size = 20.dp)
                        }
                    }

                    Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center) {
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            val v = activeStat.value
                            // MarginCounter: eases between values over .5s
                            val counted = remember { Animatable(0f) }
                            LaunchedEffect(v) { if (v != null) { if (kotlin.math.abs(counted.value - v) < 0.1f) counted.snapTo(v.toFloat()) else counted.animateTo(v.toFloat(), tween(500, easing = FastOutSlowInEasing)) } }
                            Txt(if (v != null) "${Math.round(counted.value)}h" else "—", 22f * vw, tone, Modifier.alignByBaseline(),
                                weight = FontWeight.Black, role = FontRole.Urbanosta, tracking = -0.05f, leading = 0.8f)
                            if (v != null) Txt(activeStat.label, 20f, tone, Modifier.alignByBaseline().alpha(0.7f), weight = FontWeight.Bold, role = FontRole.Aonic, case = Case.Lower)
                        }
                        val rec = active?.recovery
                        if (activeStat.label == "recover" && rec != null) Row(
                            Modifier.padding(top = 16.dp).clip(RoundedCornerShape(12.dp)).background(Hot.copy(alpha = 0.1f))
                                .border(1.dp, Hot.copy(alpha = 0.1f), RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Txt("RECOVER :", 10f, Hot.copy(alpha = 0.6f), weight = FontWeight.Black, tracking = 0.1f, case = Case.Upper)
                            Txt(rec.format(MonthDay).uppercase(), 14f, Hot, weight = FontWeight.Black)
                        }
                    }

                    Column(Modifier.padding(bottom = 4.dp)) {
                        Txt(active?.s?.title?.lowercase() ?: "", 24f, Color.White, Modifier.padding(bottom = 12.dp),
                            weight = FontWeight.Bold, role = FontRole.Aonic, leading = 1.25f, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val w by animateFloatAsState((activePct.toFloat() / 100f).coerceIn(0f, 1f), tween(if (pred) 500 else 800, easing = if (pred) FastOutSlowInEasing else CircOut), label = "bar")
                        Box(Modifier.fillMaxWidth().padding(bottom = 8.dp).height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.1f))) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(w).background(tone))
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                            if (!pred) {
                                Txt(active?.s?.tagline ?: "", 10f, Color.White.copy(alpha = 0.5f), Modifier.weight(1f), weight = FontWeight.Bold, role = FontRole.Mono, case = Case.Lower)
                                Txt("${active?.s?.present ?: 0}/${active?.s?.conducted ?: 0} sessions", 10f, Color.White.copy(alpha = 0.5f), weight = FontWeight.Bold, role = FontRole.Mono, case = Case.Lower)
                            } else {
                                val orig = Math.floor(active?.s?.pctValue ?: 0.0).toInt()
                                Txt(if (active?.hasChanged == true) "$orig% → ${Math.floor(activePct).toInt()}%" else "impact result", 10f, Color.White.copy(alpha = 0.5f), Modifier.weight(1f),
                                    weight = FontWeight.Bold, role = FontRole.Mono, case = Case.Lower)
                                Txt("${Math.floor(activePct).toInt()}% predicted", 10f, tone, weight = FontWeight.Bold, role = FontRole.Mono, case = Case.Lower)
                            }
                        }
                    }
                }
            }
        }

        // ---- bottom 55%: the watchlist sheet
        val slide by animateFloatAsState(if (intro) 0.6f else 0f, tween(700, easing = FastOutSlowInEasing), label = "intro")
        val sheetH = h * 0.55f
        val shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
        // the scroll position nearest 20% down the sheet picks the subject (50 ms throttle)
        LaunchedEffect(predicting, intro, rows) {
            snapshotFlow { scroll.value }.debounce(50).collect { y ->
                if (predicting || intro || predictMode || rows.isEmpty()) return@collect
                if (y < with(dens) { 20.dp.toPx() }) {
                    if (selectedId != rows[0].s.id) { selectedId = rows[0].s.id; Haptics.selection() }
                    return@collect
                }
                // the list stops once the last card clears the nav, so reaching the end selects it
                if (scroll.maxValue in 1..y) {
                    if (selectedId != rows.last().s.id) { selectedId = rows.last().s.id; Haptics.selection() }
                    return@collect
                }
                val line = y + with(dens) { sheetH.toPx() } * 0.2f
                val best = rows.minByOrNull { kotlin.math.abs((itemY[it.s.id] ?: Int.MAX_VALUE / 2) - line) }
                if (best != null && best.s.id != selectedId) { selectedId = best.s.id; Haptics.selection() }
            }
        }
        LaunchedEffect(predicting) { if (predicting) { scroll.scrollTo(0); rows.firstOrNull()?.let { selectedId = it.s.id } } }

        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(sheetH)
                .graphicsLayer { translationY = size.height * slide }
                .shadow(40.dp, shape, ambientColor = Color.Black.copy(alpha = 0.3f), spotColor = Color.Black.copy(alpha = 0.3f))
                .clip(shape).background(Mist)
                .verticalScroll(scroll)
                .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = LocalBottomChrome.current + 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Txt("/// ${if (predicting) "predicted margin" else "watchlist"}", 10f, Ink.copy(alpha = 0.4f),
                Modifier.padding(bottom = 8.dp).padding(vertical = 8.dp), role = FontRole.Mono, tracking = 0.1f, case = Case.Lower)
            val predictActive = predicting && picks.isNotEmpty()
            rows.forEach { r ->
                val isSel = r.s.id == selectedId
                val safe = r.status.safe
                val dimmed = predicting && predictActive && !r.p.pred.sessionsAffected
                val card = when {
                    predicting -> Modifier.shadow(1.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp)).background(Color.White)
                    isSel -> Modifier.graphicsLayer { scaleX = 1.02f; scaleY = 1.02f }.shadow(20.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp))
                        .background(Color.White).border(1.dp, Color.Black.copy(alpha = 0.05f), RoundedCornerShape(16.dp))
                    else -> Modifier
                }
                val alphaTarget = if (dimmed) 0.3f else if (!predicting && !isSel) 0.4f else 1f
                val a by animateFloatAsState(alphaTarget, tween(300), label = "rowA")
                val gray = dimmed || (!predicting && !isSel)
                Column(
                    Modifier.fillMaxWidth()
                        .onGloballyPositioned { itemY[r.s.id] = it.positionInParent().y.toInt() }
                        .graphicsLayer {
                            alpha = a
                            // fade without an offscreen buffer, which would clip the selected card's shadow into a square
                            compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
                            // CSS grayscale on the whole card (API 31+; older devices just dim)
                            if (gray && android.os.Build.VERSION.SDK_INT >= 31) renderEffect = android.graphics.RenderEffect
                                .createColorFilterEffect(android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply { setSaturation(0f) }))
                                .asComposeRenderEffect()
                        }
                        .then(card)
                        .tap {
                            if (!predicting) scope.launch {
                                val y = (itemY[r.s.id] ?: 0) - with(dens) { 64.dp.toPx() }.toInt()
                                scroll.animateScrollTo(y.coerceAtLeast(0))
                            } else selectedId = r.s.id
                        }
                        .padding(16.dp),
                ) {
                    val main = Ink
                    val bad = Hot
                    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.Bottom) {
                        Txt(r.s.title.lowercase(), 18f, Color.Black, Modifier.fillMaxWidth(0.6f), weight = FontWeight.Bold, role = FontRole.Aonic,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                        Spacer(Modifier.weight(1f))
                        Column(Modifier.widthIn(min = 80.dp), horizontalAlignment = Alignment.End) {
                            val vColor = if (safe) main else bad
                            if (predicting && r.hasChanged) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Txt("${r.original.value}h", 14f, Color.Black.copy(alpha = 0.3f), weight = FontWeight.Bold, role = FontRole.Urbanosta)
                                Txt("→", 12f, Color.Black.copy(alpha = 0.3f))
                                Txt("${r.status.value}h", 24f, vColor, weight = FontWeight.Black, role = FontRole.Urbanosta, leading = 1f)
                            } else Txt(if (predicting) "${r.status.value}h" else "${Math.floor(r.s.pctValue).toInt()}%", 24f, vColor,
                                weight = FontWeight.Black, role = FontRole.Urbanosta, leading = 1f)
                            if (predicting) Txt(r.status.label, 10f, vColor, Modifier.padding(top = 4.dp), weight = FontWeight.Bold, case = Case.Lower)
                        }
                    }
                    Box(Modifier.fillMaxWidth().padding(bottom = 12.dp).height(2.dp).clip(CircleShape).background(Ink.copy(alpha = 0.05f))) {
                        val frac = ((if (predicting) r.p.pred.pct else r.s.pctValue) / 100.0).toFloat().coerceIn(0f, 1f)
                        Box(Modifier.fillMaxHeight().fillMaxWidth(frac).background(if (safe) main else bad))
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.size(6.dp).clip(CircleShape).background(if (safe) Neon else Hot))
                            Txt("${r.s.code.lowercase()} (${r.s.type.lowercase()})", 10f, Ink.copy(alpha = 0.5f), role = FontRole.Mono, tracking = 0.025f, case = Case.Lower)
                        }
                        if (predicting) Txt(
                            if (r.hasChanged) "${Math.floor(r.s.pctValue).toInt()}% → ${Math.floor(r.p.pred.pct).toInt()}%" else "${Math.floor(r.p.pred.pct).toInt()}%",
                            10f, Ink.copy(alpha = 0.5f), weight = FontWeight.Bold, role = FontRole.Mono, case = Case.Lower,
                        )
                    }
                }
            }
        }

        // ---- the 800 ms intro card
        AnimatedVisibility(intro, enter = fadeIn(tween(1)), exit = fadeOut(tween(400))) {
            BoxWithConstraints(Modifier.fillMaxSize().background(Ink)) {
                val a = remember { Animatable(0f) }
                LaunchedEffect(Unit) { delay(150); a.animateTo(1f, tween(400)) }
                Column(
                    Modifier.align(Alignment.BottomStart).padding(start = 32.dp, end = 32.dp, bottom = maxWidth * 0.6f)
                        .graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 10f * density },
                ) {
                    Txt(overall.first, 60f, overall.third, Modifier.padding(bottom = 8.dp), weight = FontWeight.Black, role = FontRole.Aonic, tracking = -0.05f, case = Case.Lower)
                    Row(Modifier.fillMaxWidth(0.8f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        UserAvatar(seed, Modifier.size(24.dp))
                        Txt(overall.second, 20f, Color.White.copy(alpha = 0.8f), weight = FontWeight.Bold, role = FontRole.Aonic, leading = 1.25f, case = Case.Lower)
                    }
                }
            }
        }
    }

    PredictSheet(
        open = predictMode, onClose = { predictMode = false }, action = action, onAction = { action = it },
        month = month, onMonth = { month = it }, holidays = holidays, dayOrders = dayOrders,
        rangeMode = rangeMode, onRangeMode = { on -> rangeMode = on; rangeStart = null; selected.clear() },
        selected = picks, onDate = ::clickDate,
        onRevert = { selected.clear(); predicting = false },
        onConfirm = { if (selected.isNotEmpty()) { predicting = true; predictMode = false } },
    )
}
