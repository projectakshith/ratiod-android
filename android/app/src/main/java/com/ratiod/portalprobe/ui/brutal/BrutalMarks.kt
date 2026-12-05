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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ratiod.portalprobe.data.AppState
import com.ratiod.portalprobe.data.get
import com.ratiod.portalprobe.data.jsNum
import com.ratiod.portalprobe.data.list
import com.ratiod.portalprobe.data.obj
import com.ratiod.portalprobe.data.parseFloatJs
import com.ratiod.portalprobe.data.str
import com.ratiod.portalprobe.logic.FlavorText
import com.ratiod.portalprobe.logic.MarkSubject
import com.ratiod.portalprobe.logic.buildCourseMap
import com.ratiod.portalprobe.logic.calculatePredictedGpa
import com.ratiod.portalprobe.logic.getInitialTargetGrades
import com.ratiod.portalprobe.logic.processAndSortMarks
import com.ratiod.portalprobe.ui.LocalBottomChrome
import com.ratiod.portalprobe.ui.LocalOverlayOpen
import com.ratiod.portalprobe.ui.avatar.UserAvatar
import com.ratiod.portalprobe.ui.common.Haptics
import com.ratiod.portalprobe.ui.common.pressTap
import com.ratiod.portalprobe.ui.common.tap
import com.ratiod.portalprobe.ui.icons.Lucide
import com.ratiod.portalprobe.ui.icons.LucideIcon
import com.ratiod.portalprobe.ui.minimal.TargetSheet
import com.ratiod.portalprobe.ui.minimal.fmt2
import com.ratiod.portalprobe.ui.minimal.remainingMax
import com.ratiod.portalprobe.ui.theme.Case
import com.ratiod.portalprobe.ui.theme.FontRole
import com.ratiod.portalprobe.ui.theme.Txt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

private val CircOut = CubicBezierEasing(0f, 0.55f, 0.45f, 1f)

private fun statusTone(status: String) = when (status) { "safe" -> Neon; "danger" -> Amber; else -> Hot }

/** Marks with credits taken from the timetable's course entry (same as the minimalist page). */
internal fun marksWithCredits(data: JsonObject?): List<MarkSubject> {
    val rawMarks = data["marks"]
    if (rawMarks.list.isEmpty()) return emptyList()
    val courses = data["courses"].obj
    return processAndSortMarks(rawMarks, buildCourseMap(data)).map { sub ->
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

/** components/themes/brutalist/marks/Marks.tsx */
@Composable
fun BrutalMarks(data: JsonObject?) {
    val seed by AppState.profileSeed.collectAsState()
    val setOverlay = LocalOverlayOpen.current
    var predictMode by remember { mutableStateOf(false) }
    var intro by remember { mutableStateOf(true) }
    LaunchedEffect(predictMode) { setOverlay(predictMode) }
    LaunchedEffect(Unit) { delay(800); intro = false }

    val subjects = remember(data) { marksWithCredits(data) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var predId by remember { mutableStateOf<String?>(null) }
    val targets = remember { mutableStateMapOf<String, Int>() }
    val expected = remember { mutableStateMapOf<String, Int>() }
    val ignored = remember { mutableStateListOf<String>() }
    LaunchedEffect(subjects) {
        if (subjects.isNotEmpty() && selectedId == null) {
            val first = subjects.firstOrNull { !it.isNA } ?: subjects[0]
            selectedId = first.id; predId = first.id
        }
        if (subjects.isNotEmpty() && targets.isEmpty()) targets.putAll(getInitialTargetGrades(subjects))
    }
    val active = subjects.firstOrNull { it.id == selectedId } ?: subjects.firstOrNull()
    val roast = remember(active?.id, active?.status) { FlavorText.roast(active?.status ?: "neutral") }
    val tone by animateColorAsState(statusTone(active?.status ?: "cooked"), tween(300), label = "tone")

    val vw = LocalConfiguration.current.screenWidthDp / 100f
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val dens = LocalDensity.current
    val itemY = remember { mutableStateMapOf<String, Int>() }

    BoxWithConstraints(Modifier.fillMaxSize().background(Ink)) {
        val h = maxHeight
        Column(Modifier.fillMaxWidth().height(h * 0.45f).padding(24.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Row(
                    Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.1f)).border(1.dp, Color.White.copy(alpha = 0.05f), CircleShape)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (active?.status == "safe") LucideIcon(Lucide.Zap, tone, size = 12.dp, fill = tone) else LucideIcon(Lucide.AlertCircle, tone, size = 12.dp)
                    Txt(active?.type ?: "", 10f, tone, weight = FontWeight.Bold, role = FontRole.Mono, tracking = 0.1f, case = Case.Lower)
                }
                Spacer(Modifier.weight(1f))
                Row(
                    Modifier.pressTap(0.95f) { predId = selectedId ?: subjects.firstOrNull()?.id; predictMode = true }
                        .clip(CircleShape).background(Color.White).padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LucideIcon(Lucide.Calculator, Color.Black, size = 12.dp)
                    Txt("target", 10f, Color.Black, weight = FontWeight.Bold, role = FontRole.Mono, tracking = 0.1f, case = Case.Lower)
                }
            }

            Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    // ScoreCounter: counts to the score over .8s, circOut, two decimals at most
                    val score = if (active == null || active.isNA) 0.0 else active.totalGot
                    val counted = remember { Animatable(0f) }
                    LaunchedEffect(score) { counted.animateTo(score.toFloat(), tween(800, easing = CircOut)) }
                    Txt(fmt2(counted.value.toDouble()), 20f * vw, tone, Modifier.alignByBaseline(), weight = FontWeight.Black, role = FontRole.Urbanosta, tracking = 0.025f, leading = 0.8f)
                    Row(Modifier.alignByBaseline(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Txt(if (active == null || active.isNA) "%" else "/ ${jsNum(active.totalMax)}", 20f, tone, Modifier.alignByBaseline().alpha(0.4f), weight = FontWeight.Bold, role = FontRole.Urbanosta)
                        if (active != null && !active.isNA) Txt(active.testName, 12f, tone, Modifier.alignByBaseline().alpha(0.4f), weight = FontWeight.Black, tracking = -0.025f, case = Case.Upper)
                    }
                }
            }

            Column(Modifier.padding(bottom = 4.dp)) {
                AnimatedContent(active?.id, transitionSpec = {
                    (fadeIn() + slideInVertically { 10 }) togetherWith (fadeOut() + slideOutVertically { -10 })
                }, label = "boxes") { _ ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 16.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        active?.assessments?.forEach { box ->
                            val r = if (box.max == 0.0) Double.NaN else box.got / box.max
                            val (bg, fg) = when { r >= 0.75 -> Neon to Color.Black; r < 0.5 -> Hot to Color.White; else -> Color.White.copy(alpha = 0.1f) to Color.White }
                            Column(
                                Modifier.widthIn(min = 70.dp).clip(RoundedCornerShape(12.dp)).background(bg)
                                    .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Txt(box.title, 9f, fg, Modifier.padding(bottom = 4.dp).alpha(0.6f), weight = FontWeight.Black, role = FontRole.Aonic, tracking = 0.1f, case = Case.Upper)
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Txt(fmt2(box.got), 18f, fg, Modifier.alignByBaseline(), weight = FontWeight.Black, role = FontRole.Urbanosta, leading = 1f)
                                    Txt("/${jsNum(box.max)}", 10f, fg, Modifier.alignByBaseline().alpha(0.4f), weight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
                Txt(active?.title?.lowercase() ?: "", 20f, Color.White, Modifier.padding(bottom = 16.dp),
                    weight = FontWeight.Bold, role = FontRole.Aonic, leading = 1.25f, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val w by animateFloatAsState(if (active == null || active.isNA) 0f else (active.percentage / 100.0).toFloat().coerceIn(0f, 1f), tween(800, easing = CircOut), label = "bar")
                Box(Modifier.fillMaxWidth().padding(bottom = 8.dp).height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.1f))) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(w).background(tone))
                }
                Row(Modifier.padding(top = 4.dp).alpha(0.6f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    UserAvatar(seed, Modifier.size(14.dp))
                    Txt(roast, 10f, Color.White.copy(alpha = 0.8f), weight = FontWeight.Bold, role = FontRole.Mono, case = Case.Lower)
                }
            }
        }

        // ---- records sheet
        val slide by animateFloatAsState(if (intro) 0.6f else 0f, tween(700, easing = FastOutSlowInEasing), label = "intro")
        val sheetH = h * 0.55f
        val shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
        LaunchedEffect(intro, subjects) {
            snapshotFlow { scroll.value }.debounce(50).collect { y ->
                if (intro || predictMode || subjects.isEmpty()) return@collect
                if (y < with(dens) { 20.dp.toPx() }) {
                    if (selectedId != subjects[0].id) { selectedId = subjects[0].id; Haptics.selection() }
                    return@collect
                }
                // the list stops once the last card clears the nav, so reaching the end selects it
                if (scroll.maxValue in 1..y) {
                    if (selectedId != subjects.last().id) { selectedId = subjects.last().id; Haptics.selection() }
                    return@collect
                }
                val line = y + with(dens) { sheetH.toPx() } * 0.2f
                val best = subjects.minByOrNull { kotlin.math.abs((itemY[it.id] ?: Int.MAX_VALUE / 2) - line) }
                if (best != null && best.id != selectedId) { selectedId = best.id; Haptics.selection() }
            }
        }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(sheetH)
                .graphicsLayer { translationY = size.height * slide }
                .shadow(40.dp, shape, ambientColor = Color.Black.copy(alpha = 0.3f), spotColor = Color.Black.copy(alpha = 0.3f))
                .clip(shape).background(Mist)
                .verticalScroll(scroll)
                .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = LocalBottomChrome.current + 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Txt("/// full records", 10f, Ink.copy(alpha = 0.4f), Modifier.padding(bottom = 8.dp).padding(vertical = 8.dp), role = FontRole.Mono, tracking = 0.1f, case = Case.Lower)
            subjects.forEach { s ->
                val isSel = s.id == selectedId
                val a by animateFloatAsState(if (isSel) 1f else 0.4f, tween(300), label = "rowA")
                val statusColor = when (s.status) { "cooked" -> Hot; "danger" -> Amber; else -> Ink }
                val pill = when (s.status) { "cooked" -> Hot; "danger" -> Amber; else -> Neon }
                Column(
                    Modifier.fillMaxWidth()
                        .onGloballyPositioned { itemY[s.id] = it.positionInParent().y.toInt() }
                        .graphicsLayer {
                            alpha = a
                            // fade without an offscreen buffer, which would clip the selected card's shadow into a square
                            compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
                            if (!isSel && android.os.Build.VERSION.SDK_INT >= 31) renderEffect = android.graphics.RenderEffect
                                .createColorFilterEffect(android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply { setSaturation(0f) }))
                                .asComposeRenderEffect()
                        }
                        .then(
                            if (isSel) Modifier.graphicsLayer { scaleX = 1.02f; scaleY = 1.02f }.shadow(20.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp))
                                .background(Color.White).border(1.dp, Color.Black.copy(alpha = 0.05f), RoundedCornerShape(16.dp))
                            else Modifier,
                        )
                        .tap {
                            if (!predictMode) scope.launch {
                                scroll.animateScrollTo(((itemY[s.id] ?: 0) - with(dens) { 48.dp.toPx() }.toInt()).coerceAtLeast(0))
                            } else selectedId = s.id
                        }
                        .padding(16.dp),
                ) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.fillMaxWidth(0.7f)) {
                            Txt(s.title.lowercase(), 18f, Color.Black, weight = FontWeight.Bold, role = FontRole.Aonic, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                            Txt("${s.credits} credits", 10f, Color.Black.copy(alpha = 0.4f), role = FontRole.Mono, tracking = -0.025f, case = Case.Lower)
                        }
                        Spacer(Modifier.weight(1f))
                        if (!s.isNA) Txt("${Math.floor(s.percentage).toInt()}%", 24f, Color.Black, weight = FontWeight.Black, role = FontRole.Urbanosta)
                    }
                    Box(Modifier.fillMaxWidth().padding(bottom = 12.dp).height(2.dp).clip(CircleShape).background(Ink.copy(alpha = 0.05f))) {
                        val frac = if (s.isNA) 0f else (s.percentage / 100.0).toFloat().coerceIn(0f, 1f)
                        Box(Modifier.fillMaxHeight().fillMaxWidth(frac).background(when (s.status) { "cooked" -> Hot; "danger" -> Amber; else -> Ink }))
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.size(6.dp).clip(CircleShape).background(pill))
                            Txt(s.type, 10f, Ink.copy(alpha = 0.5f), role = FontRole.Mono, tracking = 0.025f, case = Case.Lower)
                        }
                        Txt(s.badge, 10f, statusColor, weight = FontWeight.Bold, role = FontRole.Mono, tracking = 0.025f, case = Case.Lower)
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
                    Txt("marks", 60f, Color.White, Modifier.padding(bottom = 8.dp), weight = FontWeight.Black, role = FontRole.Aonic, tracking = -0.05f, case = Case.Lower)
                    Row(Modifier.fillMaxWidth(0.8f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        UserAvatar(seed, Modifier.size(24.dp))
                        Txt(roast, 20f, Color.White.copy(alpha = 0.8f), weight = FontWeight.Bold, role = FontRole.Aonic, leading = 1.25f, case = Case.Lower)
                    }
                }
            }
        }
    }

    val pred = subjects.firstOrNull { it.id == predId } ?: subjects.firstOrNull()
    TargetSheet(
        open = predictMode, onClose = { predictMode = false },
        active = pred, subjects = subjects,
        gpa = calculatePredictedGpa(subjects, targets, ignored),
        target = pred?.let { targets[it.id] } ?: 91, onTarget = { v -> pred?.let { targets[it.id] = v } },
        expected = pred?.let { expected[it.id] } ?: 0,
        onExpected = { v -> pred?.let { a -> expected[a.id] = v.coerceIn(0, remainingMax(a)) } },
        selectedId = predId, onSelect = { predId = it },
        ignored = ignored, onToggleIgnore = { id -> if (id in ignored) ignored.remove(id) else ignored.add(id) },
        gpaTone = { g -> if (g >= 9.0) Neon else if (g <= 7.0) Hot else Amber },
    )
}
