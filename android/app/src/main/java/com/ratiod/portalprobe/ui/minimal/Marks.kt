package com.ratiod.portalprobe.ui.minimal

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ratiod.portalprobe.data.AppState
import com.ratiod.portalprobe.data.get
import com.ratiod.portalprobe.data.list
import com.ratiod.portalprobe.data.obj
import com.ratiod.portalprobe.data.parseFloatJs
import com.ratiod.portalprobe.data.str
import com.ratiod.portalprobe.logic.FlavorText
import com.ratiod.portalprobe.logic.GRADES
import com.ratiod.portalprobe.logic.MarkSubject
import com.ratiod.portalprobe.logic.buildCourseMap
import com.ratiod.portalprobe.logic.calculatePredictedGpa
import com.ratiod.portalprobe.logic.calculateSemMarksNeeded
import com.ratiod.portalprobe.logic.getInitialTargetGrades
import com.ratiod.portalprobe.logic.getMarkLevel
import com.ratiod.portalprobe.logic.marksAcronym
import com.ratiod.portalprobe.logic.processAndSortMarks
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
import com.ratiod.portalprobe.ui.theme.Case
import com.ratiod.portalprobe.ui.theme.FontRole
import com.ratiod.portalprobe.ui.theme.Fonts
import com.ratiod.portalprobe.ui.theme.R8
import com.ratiod.portalprobe.ui.theme.RatiodColors
import com.ratiod.portalprobe.ui.theme.Txt
import com.ratiod.portalprobe.ui.theme.mix
import kotlinx.serialization.json.JsonObject
import java.math.BigDecimal
import java.math.RoundingMode

private val Sky = Color(0xFF0EA5E9)
private val Red = Color(0xFFFF4D4D)

/** `parseFloat(n.toFixed(2))` */
internal fun fmt2(n: Double): String =
    BigDecimal(n).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString().let { if (it == "-0") "0" else it }

private fun fmtMax(n: Double) = fmt2(n)

/** marksLogic LEVEL_STYLES via globals.css status-* classes. */
private class LevelStyle(val text: Color, val border: Color, val boxBg: Color, val subAlpha: Float)

private fun levelStyle(c: RatiodColors, got: Double?, max: Double): LevelStyle {
    if (got == null || max == 0.0) return LevelStyle(c.muted, c.border, c.surface, -1f)
    val level = getMarkLevel(got / max * 100)
    val base = when (level) { "safe" -> c.highlight; "danger" -> c.warning; else -> c.secondary }
    return LevelStyle(base, base.copy(alpha = 0.35f), mix(base, 18f, c.bg), if (level == "safe") 0.6f else 0.7f)
}

/** themes/minimalist/marks/Marks.tsx */
@Composable
fun MinimalMarks(data: JsonObject?) {
    val c = R8.colors
    val seed by AppState.profileSeed.collectAsState()
    val setOverlay = LocalOverlayOpen.current
    var predictMode by remember { mutableStateOf(false) }
    LaunchedEffect(predictMode) { setOverlay(predictMode) }

    val rawMarks = data["marks"]
    val subjects = remember(data) {
        if (rawMarks.list.isEmpty()) emptyList() else {
            val courses = data["courses"].obj
            processAndSortMarks(rawMarks, buildCourseMap(data)).map { sub ->
                // credits from the timetable course entry for the subject's first slot, else by code
                val idx = sub.id.substringAfterLast("-").toIntOrNull()
                val slot = idx?.let { rawMarks.list.getOrNull(it)?.get("slot")?.str } ?: ""
                val firstSlot = slot.split(Regex("""[,\s+-]""")).first().trim().uppercase()
                fun norm(s: String?) = (s ?: "").lowercase().replace(Regex("[^a-z0-9]"), "")
                val details = courses?.get(firstSlot)?.obj ?: courses?.values?.firstOrNull { cd ->
                    val t = (cd["type"].str ?: "").lowercase()
                    (norm(cd["code"].str) == norm(sub.code) || norm(cd["courseCode"].str) == norm(sub.code)) &&
                        (t.contains("lab") == sub.isPractical || t.contains("practical") == sub.isPractical)
                }?.obj
                val credits = details?.get("credits")?.str?.let { parseFloatJs(it) }?.takeIf { !it.isNaN() }?.toInt() ?: sub.credits
                sub.copy(credits = credits)
            }
        }
    }

    val targets = remember { mutableStateMapOf<String, Int>() }
    val expected = remember { mutableStateMapOf<String, Int>() }
    val ignored = remember { mutableStateListOf<String>() }
    var selectedId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(subjects) {
        if (subjects.isNotEmpty() && selectedId == null) selectedId = (subjects.firstOrNull { !it.isNA } ?: subjects[0]).id
        if (subjects.isNotEmpty() && targets.isEmpty()) targets.putAll(getInitialTargetGrades(subjects))
    }

    val attention = remember(subjects) {
        subjects.filter { !it.isNA && it.totalMax > 0 && it.percentage < 50 }
            .sortedWith(compareBy<MarkSubject> { it.percentage }.thenBy { if (it.isPractical) 1 else 0 }).take(2)
    }
    val others = subjects.filter { s -> attention.none { it.id == s.id } }
    val totalGot = subjects.sumOf { s -> s.assessments.sumOf { it.got } }
    val totalMax = subjects.sumOf { s -> s.assessments.sumOf { it.max } }
    val attentionRoast = remember(attention) {
        if (attention.isEmpty()) "" else {
            val avg = attention.sumOf { it.percentage } / attention.size
            FlavorText.roast(if (avg >= 80) "safe" else if (avg >= 60) "danger" else "cooked")
        }
    }

    val pull = rememberPullToRefresh { AppState.refreshAsync() }
    pull.enabled = !predictMode
    val isUpdating by AppState.isUpdating.collectAsState()
    val chrome = LocalBottomChrome.current
    val contentKey = "${expected.size}-${ignored.size}"
    var item = 0
    fun stagger(): Modifier = Modifier.entrance(20 + 50 * (item++), yFrom = -20f, yDurationMs = 500, opacityDurationMs = 500,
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
                .padding(start = 24.dp, end = 24.dp, top = 40.dp, bottom = chrome + 160.dp),
        ) {
            if (subjects.isEmpty()) {
                EmptyMarks(stagger())
                return@Column
            }
            Column(stagger().fillMaxWidth().padding(top = 8.dp, bottom = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Txt("total marks", 12f, c.muted, Modifier.padding(bottom = 12.dp), weight = FontWeight.Bold, role = FontRole.Heading, tracking = 0.3f, case = Case.Lower)
                val size = (com.ratiod.portalprobe.ui.common.viewportWidth() * 0.17f).coerceIn(48f, 120f)
                Row(Modifier.fitWidthRow(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Txt(fmt2(totalGot), size, c.text, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, leading = 0.8f, softWrap = false)
                    Txt("/${if (totalMax > 0) fmtMax(totalMax) else "0"}", 40f, c.muted, weight = FontWeight.Bold, role = FontRole.Heading, softWrap = false)
                }
            }
            Box(stagger().fillMaxWidth().padding(bottom = 32.dp)) {
                CalcButton("target", "predict your future grade") { Haptics.selection(); predictMode = true }
            }
            if (attention.isNotEmpty()) Column(
                stagger().fillMaxWidth().padding(bottom = 32.dp).clip(RoundedCornerShape(32.dp)).background(c.secondary.copy(alpha = 0.05f))
                    .dashedBorder(2.dp, c.secondary.copy(alpha = 0.5f), 32.dp, 12.dp, 16.dp).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                SectionLabel("academic emergency", c.secondary, c.secondary.copy(alpha = 0.4f))
                attention.forEach { MarkCard(it, emergency = true) }
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                    UserAvatar(seed, Modifier.size(16.dp).alpha(0.8f))
                    Txt(attentionRoast, 11f, c.secondary, Modifier.alpha(0.8f), weight = FontWeight.Bold, tracking = 0.1f, case = Case.Lower)
                }
            }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(stagger().padding(horizontal = 4.dp).padding(bottom = 8.dp)) {
                    SectionLabel(if (attention.isNotEmpty()) "other subjects" else "all subjects", c.muted, c.text.copy(alpha = 0.1f))
                }
                others.forEach { s -> Box(stagger()) { MarkCard(s, emergency = false) } }
            }
        }

        PageWord("marks", chrome)
    }

    val active = subjects.firstOrNull { it.id == selectedId } ?: subjects.firstOrNull()
    TargetSheet(
        open = predictMode, onClose = { predictMode = false },
        active = active, subjects = subjects.sortedByDescending { it.credits },
        gpa = calculatePredictedGpa(subjects, targets, ignored),
        target = active?.let { targets[it.id] } ?: 91, onTarget = { v -> active?.let { targets[it.id] = v } },
        expected = active?.let { expected[it.id] } ?: 0,
        onExpected = { v -> active?.let { a -> expected[a.id] = v.coerceIn(0, remainingMax(a)) } },
        selectedId = selectedId, onSelect = { selectedId = it },
        ignored = ignored, onToggleIgnore = { id -> if (id in ignored) ignored.remove(id) else ignored.add(id) },
    )
}

internal fun remainingMax(s: MarkSubject): Int =
    (if (s.totalMax > 60) maxOf(0.0, 100 - s.totalMax) else maxOf(0.0, 60 - s.totalMax)).toInt()

/** Shrinks a too-wide row to fit instead of clipping it. */
private fun Modifier.fitWidthRow() = this.layout { m, cs ->
    val p = m.measure(cs.copy(minWidth = 0, maxWidth = androidx.compose.ui.unit.Constraints.Infinity))
    val sc = if (cs.hasBoundedWidth && p.width > cs.maxWidth) cs.maxWidth.toFloat() / p.width else 1f
    layout((p.width * sc).toInt(), (p.height * sc).toInt()) {
        p.placeWithLayer(0, 0) { scaleX = sc; scaleY = sc; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f) }
    }
}

/** The page's name spelled across the bottom, over a fade into the background. */
@Composable
internal fun BoxScope.PageWord(word: String, chrome: Dp, plainFade: Boolean = false) {
    val c = R8.colors
    Row(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .background(if (plainFade) Brush.verticalGradient(0f to Color.Transparent, 1f to c.bg)
                else Brush.verticalGradient(0f to Color.Transparent, 0.4f to c.bg.copy(alpha = 0.8f), 1f to c.bg))
            .padding(start = 24.dp, end = 24.dp, top = 96.dp, bottom = chrome + 8.dp)
            .entrance(20, yFrom = -20f, yDurationMs = 500, opacityDurationMs = 500, opacityEasing = Bezier, scaleFrom = 0.98f, scaleDurationMs = 500),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom,
    ) {
        word.forEach { ch -> Txt(ch.toString(), 51.2f, c.text, leading = 0.75f, case = Case.Lower) }
    }
}

@Composable
private fun EmptyMarks(modifier: Modifier) {
    val c = R8.colors
    val t = rememberInfiniteTransition(label = "dino")
    val y by t.animateFloat(0f, -25f, infiniteRepeatable(tween(500, easing = com.ratiod.portalprobe.ui.common.EaseOut), RepeatMode.Reverse), label = "y")
    val pulse by t.animateFloat(1f, 0.5f, infiniteRepeatable(tween(1000), RepeatMode.Reverse), label = "p")
    Column(modifier.fillMaxWidth().heightIn(min = 450.dp).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Txt("🦖", 60f, Color.Unspecified, Modifier.padding(bottom = 24.dp).graphicsLayer { translationY = y * density })
        Txt("zoho ate your marks", 20f, c.text, Modifier.padding(bottom = 8.dp).alpha(pulse), weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.1f, case = Case.Upper, align = TextAlign.Center)
        Txt("no marks found. either you haven't given any tests, or zoho is taking a nap.", 14f, c.muted,
            Modifier.widthIn(max = 320.dp).padding(bottom = 24.dp), case = Case.Lower, align = TextAlign.Center)
        Txt("↓ pull down to check again ↓", 10f, c.muted.copy(alpha = c.muted.alpha * 0.5f), Modifier.alpha(pulse), weight = FontWeight.Black, tracking = 0.2f, case = Case.Upper)
    }
}

@Composable
private fun MarkCard(s: MarkSubject, emergency: Boolean) {
    val c = R8.colors
    val shape = RoundedCornerShape(24.dp)
    val low = s.percentage < 50
    val bigColor = if (emergency) (if (low) c.secondary else c.text) else if (s.totalMax > 0 && low) c.secondary else c.text
    val codeColor = if (emergency) (if (low) c.secondary else c.text) else if (s.isPractical) Sky else c.text
    val nameColor = if (emergency) (if (low) c.secondary else c.muted) else if (s.isPractical) Sky.copy(alpha = 0.7f) else c.muted
    val creditColor = if (emergency) (if (low) c.secondary else c.highlight) else c.muted
    Column(
        Modifier.fillMaxWidth().shadow(1.dp, shape).clip(shape).background(c.surface).border(1.5.dp, c.border, shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.widthIn(min = 85.dp).padding(horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Txt(fmt2(s.totalGot), 51.2f, bigColor, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, leading = 0.8f, softWrap = false)
                Txt("out of ${fmtMax(s.totalMax)}", 10f, if (emergency && low) c.secondary else c.muted, Modifier.padding(top = 4.dp),
                    weight = FontWeight.Bold, tracking = 0.1f, case = Case.Upper, align = TextAlign.Center)
            }
            Column(Modifier.weight(1f).padding(start = 16.dp), horizontalAlignment = Alignment.End) {
                Row(Modifier.padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (s.isPractical) Txt("practical", 9f, Sky, Modifier.clip(RoundedCornerShape(6.dp)).background(Sky.copy(alpha = 0.1f)).padding(horizontal = 8.dp, vertical = 2.dp),
                        weight = FontWeight.Bold, tracking = 0.25f, case = Case.Upper)
                    Txt(marksAcronym(s.title).ifEmpty { s.code }, 16f, codeColor, weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.1f,
                        leading = if (emergency) 1.1f else 1f, case = Case.Upper, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Txt(s.title.lowercase(), 13f, nameColor, Modifier.fillMaxWidth().padding(top = 2.dp), weight = FontWeight.Medium, tracking = 0.025f, leading = 1.1f,
                    align = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Txt("${s.credits} credits", 9f, creditColor, Modifier.padding(top = 8.dp).clip(CircleShape).background(c.text.copy(alpha = 0.1f)).padding(horizontal = 10.dp, vertical = 4.dp),
                    weight = FontWeight.Bold, tracking = 0.1f, case = Case.Upper)
            }
        }
        // assessments: 3 per row, padded with "tba" boxes to at least 6 / a full row
        val fill = maxOf(0, if (s.assessments.size < 6) 6 - s.assessments.size else (3 - s.assessments.size % 3) % 3)
        val boxes: List<com.ratiod.portalprobe.logic.Assessment?> = s.assessments + List(fill) { null }
        Column(Modifier.fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            boxes.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { a -> Box(Modifier.weight(1f)) { AssessmentBox(a) } }
                    repeat(3 - row.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun AssessmentBox(a: com.ratiod.portalprobe.logic.Assessment?) {
    val c = R8.colors
    val shape = RoundedCornerShape(12.dp)
    if (a == null) {
        Box(Modifier.fillMaxWidth().heightIn(min = 58.dp).clip(shape) // bg-theme-surface/50 is undefined in the web CSS
            .dashedBorder(1.5.dp, c.border, 12.dp, 5.dp, 4.dp).padding(8.dp), contentAlignment = Alignment.Center) {
            Txt("tba", 10f, c.faint, weight = FontWeight.Bold, tracking = 0.1f, case = Case.Upper)
        }
        return
    }
    val st = levelStyle(c, a.got, a.max)
    val sub = if (st.subAlpha < 0) c.subtle else st.text.copy(alpha = st.subAlpha)
    Column(Modifier.fillMaxWidth().heightIn(min = 58.dp).clip(shape).background(st.boxBg).border(1.5.dp, st.border, shape).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Txt(a.title, 12f, sub, Modifier.padding(bottom = 2.dp), weight = FontWeight.Bold, tracking = 0.1f, case = Case.Upper, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Txt(fmt2(a.got), 18f, st.text, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, leading = 1f)
            Txt("/${fmtMax(a.max)}", 10f, sub, weight = FontWeight.Bold, role = FontRole.Heading)
        }
    }
}

// ---------------------------------------------------------------- target sheet (Target.tsx)

@Composable
internal fun TargetSheet(
    open: Boolean, onClose: () -> Unit,
    active: MarkSubject?, subjects: List<MarkSubject>, gpa: String,
    target: Int, onTarget: (Int) -> Unit, expected: Int, onExpected: (Int) -> Unit,
    selectedId: String?, onSelect: (String) -> Unit,
    ignored: List<String>, onToggleIgnore: (String) -> Unit,
    gpaTone: ((Double) -> Color)? = null,
) {
    val c = R8.colors
    val totalMax = active?.totalMax ?: 60.0
    val sem = calculateSemMarksNeeded(target, active?.totalGot ?: 0.0, expected.toDouble(), active?.isPractical ?: false, totalMax)
    val maxExpected = active?.let { remainingMax(it) } ?: 0
    val gpaValue = gpa.toDoubleOrNull() ?: 0.0
    val gpaColor by animateColorAsState(gpaTone?.invoke(gpaValue) ?: if (gpaValue >= 8.5) c.highlight else if (gpaValue <= 6.0) c.secondary else c.highlight, tween(300), label = "gpa")

    FullSheet(open, { Haptics.medium(); onClose() }, c.bg, enterSpec = framerSpring(25f, 200f), closeDistance = 150f, elastic = 0.6f) {
        Column(Modifier.fillMaxSize().safePadding(top = 40.dp, bottom = 24.dp).padding(horizontal = 24.dp)) {
            SheetHandle(Modifier.padding(bottom = 24.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Txt("target", 32f, c.text, weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.15f, case = Case.Upper)
                    Txt("sgpa prediction", 10f, c.highlight, Modifier.padding(top = 6.dp), weight = FontWeight.Bold, tracking = 0.2f, case = Case.Lower)
                }
                Box(Modifier.size(40.dp).clip(CircleShape).background(c.surface).pressTap(0.9f) { Haptics.selection(); onClose() }, contentAlignment = Alignment.Center) {
                    LucideIcon(Lucide.X, c.text, size = 20.dp, strokeWidth = 2.5f)
                }
            }
            Column(Modifier.weight(1f).fillMaxWidth().padding(top = 20.dp).verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
                verticalArrangement = Arrangement.SpaceBetween) {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surface).border(1.dp, c.subtle, RoundedCornerShape(16.dp)).padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Txt(active?.let { marksAcronym(it.title).ifEmpty { it.code } } ?: "--", 16f, c.text, weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.1f, case = Case.Upper, softWrap = false)
                    Box(Modifier.width(1.5.dp).height(16.dp).background(c.faint))
                    Txt(active?.title?.lowercase() ?: "no data", 13f, c.muted, Modifier.weight(1f), weight = FontWeight.Medium, tracking = 0.025f, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Txt("predicted sgpa", 11f, c.muted, Modifier.padding(bottom = 4.dp), weight = FontWeight.Bold, tracking = 0.2f, case = Case.Lower)
                    Txt(gpa, 72f, gpaColor, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, leading = 0.9f)
                }
                Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Txt(if (sem.isInternalOnly) "no sem exam" else "sem marks needed", 11f, c.muted, Modifier.padding(bottom = 4.dp), weight = FontWeight.Bold, tracking = 0.1f, case = Case.Lower)
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        val text = when {
                            sem.isInternalOnly -> if (sem.isCooked) "cooked." else "internal"
                            sem.isCooked -> "cooked."
                            sem.semRequiredOutOfMax <= 0 -> "0"
                            else -> fmt2(sem.semRequiredOutOfMax)
                        }
                        val (size, color) = when {
                            sem.isCooked -> 64f to Red
                            sem.isInternalOnly -> 48f to c.muted
                            else -> 80f to c.highlight
                        }
                        Txt(text, size, color, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, leading = 0.85f, align = TextAlign.Center)
                        if (!sem.isInternalOnly && !sem.isCooked && sem.semRequiredOutOfMax > 0)
                            Txt("/${sem.maxExternal}", 20f, c.subtle, weight = FontWeight.Bold, role = FontRole.Heading)
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 24.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Txt("current internals", 11f, c.muted, Modifier.padding(bottom = 6.dp), weight = FontWeight.Bold, tracking = 0.1f, case = Case.Lower)
                        Row(Modifier.height(40.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Txt(fmt2(active?.totalGot ?: 0.0), 32f, c.text, weight = FontWeight.Black, role = FontRole.Heading, leading = 1f)
                            Txt("/${fmtMax(totalMax)}", 12f, c.subtle, weight = FontWeight.Bold, role = FontRole.Heading)
                        }
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                        Txt("expected remaining", 11f, c.muted, Modifier.padding(bottom = 6.dp), weight = FontWeight.Bold, tracking = 0.1f, case = Case.Lower, align = TextAlign.End)
                        Stepper(expected, maxExpected, onExpected)
                    }
                }
                Column(Modifier.fillMaxWidth().padding(top = 24.dp)) {
                    Txt("target grade", 10f, c.muted, Modifier.padding(horizontal = 8.dp).padding(bottom = 8.dp), weight = FontWeight.Bold, role = FontRole.Heading, tracking = 0.2f, case = Case.Lower)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        GRADES.chunked(3).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { g ->
                                    val on = target == g.min
                                    val bg by animateColorAsState(if (on) c.emphasis else c.surface, tween(200), label = "g")
                                    val fg = if (on) c.bg else c.muted
                                    Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(bg).tap { Haptics.selection(); onTarget(g.min) }.padding(vertical = 12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally) {
                                        Txt(g.label, 18f, fg, weight = FontWeight.Black, role = FontRole.Heading)
                                        Txt("${g.min}+", 10f, fg, Modifier.padding(top = 2.dp), weight = FontWeight.Bold, tracking = 0.1f, case = Case.Upper)
                                    }
                                }
                            }
                        }
                    }
                }
                Column(Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 8.dp)) {
                    Txt("select subject", 10f, c.muted, Modifier.padding(horizontal = 8.dp).padding(bottom = 8.dp), weight = FontWeight.Bold, role = FontRole.Heading, tracking = 0.2f, case = Case.Lower)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        subjects.forEach { s -> SubjectChip(s, s.id == selectedId, s.id in ignored, { onSelect(s.id) }) { onToggleIgnore(s.id) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun Stepper(value: Int, max: Int, onValue: (Int) -> Unit) {
    val c = R8.colors
    Row(Modifier.height(40.dp).clip(RoundedCornerShape(12.dp)).background(c.surface).padding(6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(c.text.copy(alpha = 0.1f)).pressTap(0.9f) { Haptics.selection(); onValue(maxOf(0, value - 1)) },
            contentAlignment = Alignment.Center) { Txt("-", 14f, c.text, weight = FontWeight.Bold) }
        Row(Modifier.widthIn(min = 40.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally)) {
            BasicTextField(
                if (value == 0) "" else value.toString(),
                { t -> onValue(t.filter(Char::isDigit).take(3).toIntOrNull() ?: 0) },
                Modifier.width(24.dp),
                textStyle = TextStyle(color = c.text, fontSize = 18.sp, fontFamily = com.ratiod.portalprobe.ui.theme.resolveFamily(com.ratiod.portalprobe.ui.theme.FontRole.Heading), fontWeight = FontWeight.Black, textAlign = TextAlign.Center),
                singleLine = true, cursorBrush = SolidColor(c.text),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                decorationBox = { inner -> Box(contentAlignment = Alignment.Center) { if (value == 0) Txt("0", 18f, c.subtle, weight = FontWeight.Black, role = FontRole.Heading); inner() } },
            )
            Txt("/$max", 11f, c.subtle, weight = FontWeight.Bold, role = FontRole.Heading)
        }
        Box(Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(c.emphasis).pressTap(0.9f) { Haptics.selection(); onValue(minOf(max, value + 1)) },
            contentAlignment = Alignment.Center) { Txt("+", 14f, c.bg, weight = FontWeight.Bold) }
    }
}

@Composable
private fun SubjectChip(s: MarkSubject, active: Boolean, ignored: Boolean, onSelect: () -> Unit, onToggle: () -> Unit) {
    val c = R8.colors
    val pulse = rememberInfiniteTransition(label = "chip").animateFloat(1f, 0.4f, infiniteRepeatable(tween(1000), RepeatMode.Reverse), label = "p")
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val bg by animateColorAsState(if (active) c.highlight else c.surface, tween(200), label = "chip")
        val fg = if (active) c.bg else c.text
        Column(
            Modifier.alpha(if (s.isNA) 0.25f else if (ignored) 0.4f else 1f).clip(RoundedCornerShape(12.dp)).background(bg)
                .tap(enabled = !s.isNA) { Haptics.selection(); onSelect() }.padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Txt(marksAcronym(s.title).ifEmpty { s.code }, 12f, fg, weight = FontWeight.Bold, tracking = 0.1f, case = Case.Upper, softWrap = false)
            Txt("${s.credits} credits", 9f, fg, Modifier.alpha(if (active) 1f else 0.6f), weight = FontWeight.Black, tracking = 0.1f, case = Case.Upper, softWrap = false)
        }
        Row(
            Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(6.dp))
                // bg-theme-text/5 and bg-theme-highlight/10 are undefined in the web CSS: no fill
                .tap { Haptics.light(); onToggle() }.padding(horizontal = if (ignored) 8.dp else 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(Modifier.size(4.dp).alpha(if (ignored) 1f else pulse.value).clip(CircleShape).background(if (ignored) c.muted else c.highlight))
            Txt(if (ignored) "enable" else "disable", 8f, if (ignored) c.muted else c.highlight, weight = FontWeight.Black, tracking = -0.05f, case = Case.Upper)
        }
    }
}
