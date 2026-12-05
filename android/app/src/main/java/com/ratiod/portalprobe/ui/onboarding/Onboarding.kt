package com.ratiod.portalprobe.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import com.ratiod.portalprobe.data.AppState
import com.ratiod.portalprobe.data.Storage
import com.ratiod.portalprobe.ui.common.Haptics
import com.ratiod.portalprobe.ui.common.framerSpring
import com.ratiod.portalprobe.ui.common.pressTap
import com.ratiod.portalprobe.ui.common.rememberSpin
import com.ratiod.portalprobe.ui.common.safePadding
import com.ratiod.portalprobe.ui.common.tap
import com.ratiod.portalprobe.ui.icons.Lucide
import com.ratiod.portalprobe.ui.icons.LucideIcon
import com.ratiod.portalprobe.ui.icons.LucideIconData
import com.ratiod.portalprobe.ui.theme.COLOR_THEMES
import com.ratiod.portalprobe.ui.theme.Case
import com.ratiod.portalprobe.ui.theme.ColorTheme
import com.ratiod.portalprobe.ui.theme.FontRole
import com.ratiod.portalprobe.ui.theme.Fonts
import com.ratiod.portalprobe.ui.theme.LocalFontOverrideDisabled
import com.ratiod.portalprobe.ui.theme.ThemeMeta
import com.ratiod.portalprobe.ui.theme.Txt
import com.ratiod.portalprobe.ui.theme.UiStyle
import com.ratiod.portalprobe.ui.theme.buildTheme
import com.ratiod.portalprobe.ui.theme.parseTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.random.Random

private val Ease = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val Lime = Color(0xFFCEFF1C)
private val Red = Color(0xFFFF4D4D)
private val Ink = Color(0xFF111111)

/** The slide's `text-[...]` color, i.e. CSS `currentColor` inside it. */
private val LocalCurrent = staticCompositionLocalOf { Color.White }

private data class Point(
    val icon: LucideIconData, val label: String, val desc: String,
    val link: String? = null, val showAfter: Boolean = false, val hideAfter: Boolean = false,
)

private enum class Kind { Logo, Diff, Speed, Privacy, Devs, Themes }

private class Slide(
    val kind: Kind, val bg: Color, val text: Color, val subtitle: String,
    val points: List<Point> = emptyList(), val glow: Boolean = true,
)

/** onboarding/slides/0-5 */
private val SLIDES = listOf(
    Slide(Kind.Logo, Color(0xFF0C30FF), Lime, "built for speed"),
    Slide(Kind.Diff, Color(0xFF4A3A32), Color(0xFFEADFD4), "dashboard for the gng", listOf(
        Point(Lucide.Activity, "live alerts", "get real-time notifications for classes, exams, and marks.", hideAfter = true),
        Point(Lucide.Activity, "2nd yr cse alerts", "full ft/ct details for 2nd yr cse. (other courses? send us details!)", showAfter = true),
        Point(Lucide.ShieldCheck, "failproof auth engine", "seamlessly bypass session expired or concurrent session issues"),
        Point(Lucide.CloudOff, "offline caching", "your schedule and marks are always there, even without wifi."),
        Point(Lucide.BookOpen, "custom notes", "built-in private notes for every subject. stay organized lowkey."),
    )),
    Slide(Kind.Speed, Color(0xFF004643), Color(0xFFF0EDE5), "custom backend. zero lag.", listOf(
        Point(Lucide.Zap, "sub second sync", "tap the button above to see it in action. it's actually fast."),
        Point(Lucide.Activity, "bg refresh", "data fetches in the background within a sec while you chill. no wait times."),
        Point(Lucide.CloudOff, "instant offline", "everything is cached instantly. access your marks even with zero bars."),
    )),
    Slide(Kind.Privacy, Color(0xFF111111), Color(0xFFF7F7F7), "the pinky promise", listOf(
        Point(Lucide.Lock, "on device only", "all your data stays on your phone. nowhere else."),
        Point(Lucide.EyeOff, "no databases", "we dont store anything so we literally cant see your marks."),
        Point(Lucide.ShieldCheck, "aes encrypted", "even tho data is locally stored, we encrypted your creds"),
        Point(Lucide.Github, "open source", "github.com/projectakshith/ratio-d", link = "https://github.com/projectakshith/ratio-d"),
    ), glow = false),
    Slide(Kind.Devs, Color(0xFF381932), Color(0xFFFFF3E6), "we da best (kanye level delusion)"),
    Slide(Kind.Themes, Color(0xFF0E2A47), Color(0xFFD1C9FF), "pick your look"),
)

/** components/onboarding/OnboardingContainer.tsx (PwaSlideshow) */
@Composable
fun OnboardingScreen() = CompositionLocalProvider(LocalFontOverrideDisabled provides true) { Slideshow() }

@Composable
private fun Slideshow() {
    val scope = rememberCoroutineScope()
    var step by remember { mutableIntStateOf(0) }
    var direction by remember { mutableIntStateOf(1) }
    var introStage by remember { mutableIntStateOf(0) }
    var privacyOpen by remember { mutableStateOf(false) }
    var exiting by remember { mutableStateOf(false) }
    var waiting by remember { mutableStateOf(false) }
    var loginError by remember { mutableStateOf<String?>(null) }
    var interacted by remember { mutableStateOf(false) }
    val job by AppState.loginJob.collectAsState()
    val slide = SLIDES[step]

    LaunchedEffect(step) { interacted = false }
    LaunchedEffect(step) {
        if (step == 0) { introStage = 0; delay(800); introStage = 1 } else introStage = 1
    }

    fun backToLogin(error: Throwable?) {
        AppState.loginJob.value = null
        AppState.loginBgError.value = error
        AppState.onboardingPending.value = false
    }

    LaunchedEffect(job) {
        val j = job ?: return@LaunchedEffect
        runCatching { j.await() }.onFailure { e ->
            // OCR couldn't pass the captcha: that's not a bad password, so go straight back to
            // the login page with the challenge ready to type instead of the "auth failed" card
            if ((e as? com.ratiod.portalprobe.data.LoginError)?.isCaptcha == true) backToLogin(e)
            else loginError = e.message ?: "Invalid credentials"
        }
    }
    fun next() {
        Haptics.heavy()
        if (step < SLIDES.size - 1) { direction = 1; step++; return }
        if (waiting) return
        scope.launch {
            val j = AppState.loginJob.value
            if (j != null) {
                waiting = true
                val ok = runCatching { j.await() }.isSuccess
                waiting = false
                if (!ok) { backToLogin(j.getCompletionExceptionOrNull() ?: Exception("background login failed. sign in again.")); return@launch }
            }
            Haptics.success()
            AppState.showWelcome.value = true
            exiting = true
            delay(600)
            Storage.set("ratiod_onboarded", "true")
            AppState.loginJob.value = null
            AppState.onboardingPending.value = false
        }
    }

    fun prev() {
        Haptics.heavy()
        if (step > 0) { direction = -1; step-- }
    }

    BackHandler(enabled = step > 0 && !privacyOpen) { prev() }

    // container: opacity/x + bg #111 -> transparent on exit (0.6s, ease [0.22,1,0.36,1])
    val exitP by animateFloatAsState(if (exiting) 1f else 0f, tween(600, easing = Ease), label = "exit")
    val enterP = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enterP.animateTo(1f, tween(600, easing = Ease)) }

    Box(
        Modifier.fillMaxSize()
            .graphicsLayer {
                alpha = enterP.value * (1f - exitP)
                translationX = (1f - enterP.value) * 20.dp.toPx() - exitP * 20.dp.toPx()
            }
            .background(Ink.copy(alpha = 1f - exitP)),
    ) {
        // radial glow behind light-text slides
        AnimatedContent(slide, transitionSpec = { fadeIn(tween(800)) togetherWith fadeOut(tween(800)) }, label = "glow") { s ->
            // radial-gradient(circle at center, color 0%, transparent 70%) — circle sized to the farthest corner
            if (s.glow) Box(Modifier.fillMaxSize().alpha(0.15f).drawBehind {
                drawRect(Brush.radialGradient(0f to s.text, 0.7f to Color.Transparent, center = center, radius = kotlin.math.hypot(size.width, size.height) / 2f))
            })
            else Box(Modifier.fillMaxSize())
        }

        AnimatedContent(
            step,
            transitionSpec = { slideTransition(direction) },
            label = "slides",
        ) { i ->
            val s = SLIDES[i]
            CompositionLocalProvider(LocalCurrent provides s.text) {
                SlideFrame(s, onSwipeNext = ::next, onSwipePrev = ::prev) {
                    if (s.kind == Kind.Logo) LogoSlide(s, introStage == 1)
                    else ContentSlide(s, interacted, { interacted = true }, { Haptics.light(); privacyOpen = true }, ::next)
                }
            }
        }

        BottomControls(step, introStage == 1, waiting, ::next) { i ->
            Haptics.light(); direction = if (i > step) 1 else -1; step = i
        }

        PrivacyProtocol(privacyOpen) { privacyOpen = false }

        AnimatedVisibility(loginError != null, enter = fadeIn(), exit = fadeOut()) {
            AuthFailed(loginError ?: "") { loginError = null; backToLogin(null) }
        }
    }
}

/** enter: x ±100%, opacity 0, scale 1.05 -> spring(300, 30); exit 0.4s to ∓100%, scale .95 (mode="wait") */
private fun androidx.compose.animation.AnimatedContentTransitionScope<Int>.slideTransition(direction: Int): ContentTransform {
    val enter = slideInHorizontally(framerSpring(30f, 300f, visibilityThreshold = IntOffset(1, 1))) { w -> if (direction > 0) w else -w } +
        fadeIn(tween(400, delayMillis = 400)) + scaleIn(tween(400, delayMillis = 400), initialScale = 1.05f)
    val exit = slideOutHorizontally(tween(400)) { w -> if (direction < 0) w else -w } +
        fadeOut(tween(400)) + scaleOut(tween(400), targetScale = 0.95f)
    return enter togetherWith exit
}

/** The draggable slide: px-8 pt-16 pb-32, drag x with elastic 0.8, swipePower(offset, velocity) > 10000. */
@Composable
private fun SlideFrame(s: Slide, onSwipeNext: () -> Unit, onSwipePrev: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val scope = rememberCoroutineScope()
    val drag = remember { Animatable(0f) }
    Box(
        Modifier.fillMaxSize().background(s.bg)
            .pointerInput(Unit) {
                val tracker = VelocityTracker()
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { tracker.resetTracking(); total = 0f },
                    onDragEnd = {
                        val v = tracker.calculateVelocity().x / density // dp/s
                        val power = (total / density) * v
                        val dist = abs(total / density)
                        scope.launch { drag.animateTo(0f, framerSpring(30f, 300f)) }
                        if (power < -10000f || (dist > 120f && total < 0)) onSwipeNext()
                        else if (power > 10000f || (dist > 120f && total > 0)) onSwipePrev()
                    },
                    onDragCancel = { scope.launch { drag.animateTo(0f) } },
                ) { ch, dx ->
                    ch.consume()
                    total += dx
                    tracker.addPosition(ch.uptimeMillis, Offset(total, 0f))
                    scope.launch { drag.snapTo(total * 0.8f) }
                }
            }
            .graphicsLayer { translationX = drag.value },
    ) {
        Column(Modifier.fillMaxSize().safePadding(top = 64.dp, bottom = 128.dp, gap = 16.dp).padding(horizontal = 32.dp), content = content)
    }
}

// ---------------------------------------------------------------- logo slide

@Composable
private fun ColumnScope.LogoSlide(s: Slide, ready: Boolean) {
    val cur = LocalCurrent.current
    Column(Modifier.padding(top = 32.dp).weight(1f)) {
        AnimatedVisibility(ready, enter = fadeIn(tween(500, 150, Ease)) + slideInVertically(tween(500, 150, Ease)) { 20 }) {
            Txt("hiiiiii UwU\n\nwelcome to the gng.\nwe built this because the academia portal was stressing us out.\n\nswipe to see the lore.",
                20f, cur, Modifier.alpha(0.8f), FontWeight.Bold, FontRole.Heading, tracking = -0.025f, leading = 1.4f)
        }
    }
    Column {
        val a by animateFloatAsState(if (ready) 0.6f else 0f, tween(300), label = "sub")
        val b by animateDpAsState(if (ready) 0.dp else 5.dp, tween(300), label = "subblur")
        Txt(s.subtitle, 10f, cur, Modifier.padding(bottom = 16.dp).alpha(a).blur(b), FontWeight.Bold, FontRole.Heading, tracking = 0.4f, case = Case.Upper)
        SpringLetters("ratio'd", cur)
    }
}

/** letterVariants: y 15, scale .9 -> spring(damping 15, stiffness 250); stagger 0.05 after 0.1 */
@Composable
private fun SpringLetters(text: String, color: Color) {
    Row(Modifier.fitWidth()) {
        text.forEachIndexed { i, ch ->
            val p = remember { Animatable(0f) }
            LaunchedEffect(Unit) { delay(100L + 50L * i); p.animateTo(1f, framerSpring(15f, 250f)) }
            Txt(ch.toString(), 88f, color, Modifier.graphicsLayer {
                alpha = p.value.coerceIn(0f, 1f); translationY = (1f - p.value) * 15.dp.toPx()
                val sc = 0.9f + 0.1f * p.value; scaleX = sc; scaleY = sc
            }, FontWeight.Black, FontRole.Urbanosta, tracking = -0.05f, leading = 0.8f, case = Case.Lower)
        }
    }
}

// ---------------------------------------------------------------- content slides

@Composable
private fun ColumnScope.ContentSlide(s: Slide, interacted: Boolean, onInteract: () -> Unit, onPrivacy: () -> Unit, onDone: () -> Unit) {
    val cur = LocalCurrent.current
    if (s.kind == Kind.Themes) {
        Column(Modifier.weight(1f).margin(horizontal = (-32).dp)) { ThemeSelector(onDone) }
        return
    }
    Column(
        Modifier.weight(1f).fadeEdges(24.dp).verticalScroll(rememberScrollState()).padding(vertical = 12.dp).padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(if (s.kind == Kind.Diff || s.kind == Kind.Devs) 16.dp else 24.dp),
    ) {
        when (s.kind) {
            Kind.Diff -> Item(0) { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { AlertCardPreview(onInteract) } }
            Kind.Speed -> Item(0) { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { RefreshPreview() } }
            Kind.Privacy -> Item(0) { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { ScramblerPreview() } }
            Kind.Devs -> Item(0) { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { DevsPreview() } }
            else -> {}
        }
        Column(verticalArrangement = Arrangement.spacedBy(if (s.kind == Kind.Diff) 16.dp else 24.dp)) {
            s.points.filter { !(interacted && it.hideAfter) && !(!interacted && it.showAfter) }.forEach { p ->
                androidx.compose.runtime.key(p.label) { PointRow(p) }
            }
        }
        if (s.kind == Kind.Privacy) Item(2) {
            Row(
                Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.1f)).border(1.dp, cur.copy(alpha = 0.1f), CircleShape)
                    .tap(onClick = onPrivacy).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Txt("how it works", 10f, cur, weight = FontWeight.Bold, tracking = 0.1f, case = Case.Upper)
                LucideIcon(Lucide.ArrowRight, cur, size = 12.dp)
            }
        }
    }
    Column(Modifier.padding(top = if (s.kind == Kind.Diff) 16.dp else 16.dp)) {
        if (s.kind == Kind.Devs) CommunityBlock()
        Item(3) { Txt(s.subtitle, 10f, cur, Modifier.padding(bottom = 16.dp).alpha(0.4f), FontWeight.Bold, tracking = 0.4f, case = Case.Upper) }
        Item(4) { SlideTitle(s.kind) }
    }
}

/** containerVariants staggerChildren .05 delayChildren .1; itemVariants y 20 -> 0, 0.5s */
@Composable
private fun Item(index: Int, content: @Composable () -> Unit) {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(100L + 50L * index); p.animateTo(1f, tween(500, easing = Ease)) }
    Box(Modifier.graphicsLayer { alpha = p.value; translationY = (1f - p.value) * 20.dp.toPx() }) { content() }
}

@Composable
private fun PointRow(p: Point) {
    val cur = LocalCurrent.current
    val uri = LocalUriHandler.current
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { a.animateTo(1f, tween(400, easing = com.ratiod.portalprobe.ui.common.EaseOut)) }
    Row(Modifier.graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 10.dp.toPx() }, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(alpha = 0.1f)).border(1.dp, cur.copy(alpha = 0.2f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center) { LucideIcon(p.icon, cur, size = 20.dp) }
        Column(Modifier.weight(1f)) {
            Txt(p.label, 14f, cur, weight = FontWeight.Bold, tracking = 0.05f, case = Case.Upper, leading = 1.43f)
            if (p.link != null) {
                Txt(p.desc, 12f, cur, Modifier.padding(top = 4.dp).alpha(0.7f).tap { uri.openUri(p.link) }, leading = 1.33f, decoration = TextDecoration.Underline)
            } else Txt(p.desc, 12f, cur, Modifier.padding(top = 4.dp).alpha(0.7f), leading = 1.33f)
        }
    }
}

@Composable
private fun SlideTitle(kind: Kind) {
    val cur = LocalCurrent.current
    when (kind) {
        Kind.Diff -> {
            val p = remember { Animatable(0f) }
            LaunchedEffect(Unit) { p.animateTo(1f, framerSpring(20f, 300f)) }
            Column(Modifier.graphicsLayer { alpha = p.value.coerceIn(0f, 1f); translationY = (1f - p.value) * 20.dp.toPx(); val sc = 0.9f + 0.1f * p.value; scaleX = sc; scaleY = sc; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f) }) {
                Txt("built", 32f, cur, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, leading = 1f, case = Case.Upper)
                Txt("different", 64f, cur, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, leading = 0.8f, case = Case.Upper, softWrap = false, modifier = Modifier.fitWidth())
            }
        }
        Kind.Speed -> Column {
            Txt("feel the", 19.2f, cur, Modifier.padding(bottom = 4.dp).alpha(0.4f), FontWeight.Black, FontRole.Heading, tracking = 0.2f, case = Case.Upper)
            Txt("speeeeeed", 88f, cur, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, leading = 0.8f, case = Case.Upper, softWrap = false, modifier = Modifier.fitWidth())
        }
        Kind.Privacy -> Column {
            Txt("lowkenuinely", 32f, cur, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, leading = 1f, case = Case.Upper)
            Txt("private", 80f, cur, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, leading = 0.8f, case = Case.Upper, softWrap = false, modifier = Modifier.fitWidth())
        }
        Kind.Devs -> Txt("the devs", 64f, cur, Modifier.fitWidth(), weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, leading = 0.85f, case = Case.Upper, softWrap = false)
        else -> {}
    }
}

// ---------------------------------------------------------------- bottom controls

@Composable
private fun BoxScope.BottomControls(step: Int, shown: Boolean, waiting: Boolean, onNext: () -> Unit, onDot: (Int) -> Unit) {
    val s = SLIDES[step]
    val cur by animateColorAsState(s.text, tween(300), label = "cur")
    val bg by animateColorAsState(s.bg, tween(300), label = "bg")
    Row(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().safePadding(bottom = 32.dp, gap = 16.dp).padding(horizontal = 32.dp).height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The wordmark keeps its space on the logo slide so the dots never jump or slide under it.
        val markAlpha by animateFloatAsState(if (shown && step != 0) 1f else 0f, tween(300), label = "mark")
        Txt("ratio'd", 24f, cur, Modifier.alpha(markAlpha), role = FontRole.Urbanosta, tracking = -0.05f, case = Case.Lower, softWrap = false)
        Box(Modifier.weight(1f).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            RiseIn(shown) {
                Row(Modifier.fitWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    SLIDES.indices.forEach { i ->
                        val w by animateDpAsState(if (i == step) 40.dp else 8.dp, tween(300), label = "dot")
                        Box(Modifier.tap { onDot(i) }.padding(vertical = 8.dp)) {
                            Box(Modifier.width(w).height(6.dp).clip(CircleShape).background(cur.copy(alpha = if (i == step) 1f else 0.2f)))
                        }
                    }
                }
            }
        }
        AnimatedVisibility(shown, enter = fadeIn() + scaleIn(initialScale = 0.8f), exit = fadeOut() + scaleOut(targetScale = 0.8f)) {
            Box(
                Modifier.size(48.dp).shadow(10.dp, CircleShape).clip(CircleShape).background(cur).border(2.dp, bg.copy(alpha = 0.1f), CircleShape)
                    .alpha(if (waiting) 0.5f else 1f).pressTap(0.9f, enabled = !waiting, onClick = onNext),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    waiting -> { val spin = rememberSpin(); Box(Modifier.size(20.dp).graphicsLayer { rotationZ = spin.value }) { SpinnerRing(bg) } }
                    step == SLIDES.size - 1 -> LucideIcon(Lucide.CheckCircle2, bg, size = 20.dp, strokeWidth = 3f)
                    else -> LucideIcon(Lucide.ArrowRight, bg, size = 20.dp, strokeWidth = 3f)
                }
            }
        }
    }
}

@Composable
private fun RiseIn(visible: Boolean, content: @Composable () -> Unit) =
    AnimatedVisibility(visible, enter = fadeIn() + slideInVertically { it / 3 }, exit = fadeOut() + slideOutVertically { it / 3 }) { content() }

/** Shrinks (never grows) content that is wider than the space it gets, instead of clipping it. */
private fun Modifier.fitWidth() = this.layout { m, c ->
    val p = m.measure(c.copy(minWidth = 0, maxWidth = androidx.compose.ui.unit.Constraints.Infinity))
    val sc = if (c.hasBoundedWidth && p.width > c.maxWidth) c.maxWidth.toFloat() / p.width else 1f
    layout((p.width * sc).toInt(), (p.height * sc).toInt()) {
        p.placeWithLayer(0, 0) { scaleX = sc; scaleY = sc; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f) }
    }
}

/** Fades scrolled content out at the top and bottom edges instead of a hard cut. */
private fun Modifier.fadeEdges(size: androidx.compose.ui.unit.Dp) = this
    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val f = (size.toPx() / this.size.height).coerceIn(0f, 0.5f)
        drawRect(
            androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.Transparent, f to Color.Black, 1f - f to Color.Black, 1f to Color.Transparent),
            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
        )
    }

@Composable
private fun SpinnerRing(color: Color) = Canvas(Modifier.fillMaxSize()) {
    val sw = 2.dp.toPx()
    drawArc(color, 0f, 270f, false, topLeft = Offset(sw / 2, sw / 2), size = androidx.compose.ui.geometry.Size(size.width - sw, size.height - sw),
        style = androidx.compose.ui.graphics.drawscope.Stroke(sw))
}

// ---------------------------------------------------------------- auth failed

@Composable
private fun AuthFailed(message: String, onBack: () -> Unit) {
    BackHandler { onBack() }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).tap {}.padding(32.dp), contentAlignment = Alignment.Center) {
        val p = remember { Animatable(0f) }
        LaunchedEffect(Unit) { p.animateTo(1f, framerSpring(25f, 300f)) }
        val shape = RoundedCornerShape(32.dp)
        Column(
            Modifier.widthIn(max = 384.dp).fillMaxWidth()
                .graphicsLayer { val sc = 0.9f + 0.1f * p.value; scaleX = sc; scaleY = sc; translationY = (1f - p.value) * 20.dp.toPx() }
                .shadow(50.dp, shape, ambientColor = Red.copy(alpha = 0.2f), spotColor = Red.copy(alpha = 0.2f))
                .clip(shape).background(Ink).border(2.dp, Red, shape),
        ) {
            Box(Modifier.fillMaxWidth().height(6.dp).background(Red))
            Column(Modifier.padding(32.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(Modifier.size(64.dp).clip(CircleShape).background(Red.copy(alpha = 0.1f)), contentAlignment = Alignment.Center) {
                        LucideIcon(Lucide.AlertCircle, Red, size = 32.dp)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Txt("Auth Failed", 24f, Red, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, case = Case.Lower)
                        Txt(message, 14f, Color.White.copy(alpha = 0.4f), weight = FontWeight.Bold, role = FontRole.Heading, tracking = 0.1f, case = Case.Upper, align = TextAlign.Center)
                    }
                }
                Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Txt("blud your netid or\npassword is wrong :/", 10f, Color.White.copy(alpha = 0.3f), Modifier.fillMaxWidth(), FontWeight.Bold, FontRole.Heading,
                        tracking = 0.2f, leading = 1.625f, case = Case.Upper, align = TextAlign.Center)
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Red).tap { Haptics.medium(); onBack() }.padding(vertical = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LucideIcon(Lucide.ArrowLeft, Ink, size = 18.dp)
                        Txt("go back to login", 20f, Ink, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, case = Case.Lower)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- previews

/** previews/AlertCardPreview.tsx */
@Composable
private fun AlertCardPreview(onInteraction: () -> Unit) {
    val ctx = LocalContext.current
    val brown = Color(0xFF4A3A32); val cream = Color(0xFFEADFD4)
    fun current() = if (NotificationManagerCompat.from(ctx).areNotificationsEnabled()) "granted"
        else if (Build.VERSION.SDK_INT >= 33) "default" else "denied"
    var permission by remember { mutableStateOf(current()) }
    var handled by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun finish(granted: Boolean) {
        permission = if (granted) "granted" else "denied"
        Haptics.medium()
        handled = true
        onInteraction()
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { finish(it) }
    fun enable() {
        if (handled) return
        if (Build.VERSION.SDK_INT >= 33 && permission != "granted") launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        else finish(permission == "granted")
    }

    Box(Modifier.widthIn(max = 340.dp).fillMaxWidth().height(240.dp).padding(bottom = 16.dp), contentAlignment = Alignment.Center) {
        val shape = RoundedCornerShape(24.dp)
        val back = remember { Animatable(0f) }
        LaunchedEffect(Unit) { back.animateTo(1f, framerSpring(25f, 200f)) }
        Column(
            Modifier.width(260.dp).graphicsLayer { alpha = back.value.coerceIn(0f, 1f); rotationZ = -2f * back.value }
                .shadow(16.dp, shape).clip(shape).background(cream).border(1.5.dp, brown.copy(alpha = 0.1f), shape).padding(20.dp),
        ) {
            CardHeader("tomorrow", Lucide.BellRing, brown, cream)
            Txt("ct-2 tomorrow", 18f, brown, Modifier.padding(bottom = 12.dp), FontWeight.Black, FontRole.Heading, tracking = -0.05f, leading = 1.25f)
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(brown.copy(alpha = 0.05f)).border(1.dp, brown.copy(alpha = 0.1f), RoundedCornerShape(12.dp)).padding(12.dp)) {
                Txt("full syllabus exam @ 10:30 am", 11f, brown.copy(alpha = 0.7f), weight = FontWeight.Bold, leading = 1.625f, case = Case.Lower)
            }
        }
        AnimatedVisibility(!handled,
            enter = fadeIn(),
            exit = fadeOut(framerSpring<Float>(25f, 200f)) + slideOutHorizontally(framerSpring<IntOffset>(25f, 200f)) { 400 * 3 } + slideOutVertically(framerSpring<IntOffset>(25f, 200f)) { -300 }) {
            Column(
                Modifier.width(260.dp).graphicsLayer { translationX = 20.dp.toPx(); translationY = -20.dp.toPx(); rotationZ = 4f }
                    .shadow(24.dp, shape).clip(shape).background(cream).border(1.5.dp, brown.copy(alpha = 0.1f), shape)
                    .pressTap(0.95f) { enable() }.padding(20.dp),
            ) {
                CardHeader("now", Lucide.Bell, brown, cream)
                Txt("class starts now", 18f, brown, Modifier.padding(bottom = 4.dp), FontWeight.Black, FontRole.Heading, tracking = -0.05f, leading = 1.25f)
                Txt("room 402 • building 15", 10f, brown.copy(alpha = 0.4f), Modifier.padding(bottom = 16.dp), FontWeight.Bold, tracking = 0.1f, case = Case.Upper)
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(brown).padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                    Txt(when (permission) { "default" -> "allow notifs"; "granted" -> "synced"; else -> "denied" }, 11f, cream,
                        weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.1f, case = Case.Lower)
                }
            }
        }
    }
}

@Composable
private fun CardHeader(time: String, icon: LucideIconData, brown: Color, cream: Color) {
    Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clip(CircleShape).background(brown).padding(horizontal = 10.dp, vertical = 4.dp)) {
                Txt("alert", 10f, cream, weight = FontWeight.Black, tracking = 0.2f, case = Case.Upper)
            }
            Txt(time, 10f, brown.copy(alpha = 0.4f), weight = FontWeight.Bold, tracking = 0.1f, case = Case.Upper)
        }
        LucideIcon(icon, brown.copy(alpha = 0.4f), size = 14.dp)
    }
}

/** previews/RefreshPreview.tsx */
@Composable
private fun RefreshPreview() {
    val teal = Color(0xFF004643); val cream = Color(0xFFF0EDE5); val red = Color(0xFFFB3640)
    var syncing by remember { mutableStateOf(false) }
    var attendance by remember { mutableStateOf(74.5f) }
    val scope = rememberCoroutineScope()
    fun refresh() {
        if (syncing) return
        syncing = true
        scope.launch { delay(800); attendance = 75.2f; syncing = false }
    }
    LaunchedEffect(Unit) { delay(1500); refresh() }
    val safe = attendance >= 75f
    val bar by animateFloatAsState(attendance, framerSpring(20f, 100f), label = "bar")
    Column(Modifier.widthIn(max = 320.dp).fillMaxWidth().padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        val shape = RoundedCornerShape(24.dp)
        Column(Modifier.fillMaxWidth().shadow(16.dp, shape).clip(shape).background(cream).border(1.5.dp, teal.copy(alpha = 0.1f), shape).padding(20.dp)) {
            Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                Column {
                    Txt("Attendance", 10f, teal.copy(alpha = 0.6f), weight = FontWeight.Black, tracking = 0.2f, case = Case.Upper)
                    AnimatedContent(attendance, transitionSpec = { (fadeIn() + slideInVertically { it / 8 }) togetherWith fadeOut(tween(0)) }, label = "att") { v ->
                        Txt("${if (v == v.toInt().toFloat()) v.toInt() else v}%", 36f, if (v >= 75f) teal else red, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, leading = 1.11f)
                    }
                }
                Box(Modifier.clip(CircleShape).background(if (safe) teal else red).padding(horizontal = 10.dp, vertical = 4.dp)) {
                    Txt(if (safe) "Safe" else "Cooked", 9f, if (safe) cream else Color.White, weight = FontWeight.Black, tracking = 0.1f, case = Case.Upper)
                }
            }
            Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(teal.copy(alpha = 0.1f))) {
                Box(Modifier.fillMaxWidth(bar / 100f).height(8.dp).clip(CircleShape).background(if (safe) teal else red))
            }
        }
        // shadow-[4px_4px_0_0] that collapses (and the button shifts 2px) while pressed
        val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
        val pressed by src.collectIsPressedAsState()
        val sh = if (pressed) 0.dp else 4.dp
        Box(Modifier.fillMaxWidth().padding(end = 4.dp, bottom = 4.dp)) {
            Box(Modifier.matchParentSize().graphicsLayer { translationX = 4.dp.toPx(); translationY = 4.dp.toPx(); alpha = if (pressed) 0f else 1f }.clip(RoundedCornerShape(16.dp)).background(teal))
            Row(
                Modifier.fillMaxWidth().graphicsLayer { val o = (4.dp - sh).toPx() / 2; translationX = o; translationY = o; val sc = if (pressed) 0.96f else 1f; scaleX = sc; scaleY = sc }
                    .clip(RoundedCornerShape(16.dp)).background(cream).border(2.dp, teal, RoundedCornerShape(16.dp))
                    .androidx_clickable(src) { Haptics.light(); refresh() }.padding(vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
            ) {
                val spin = rememberSpin()
                LucideIcon(Lucide.RefreshCw, teal, Modifier.graphicsLayer { if (syncing) rotationZ = spin.value }, size = 18.dp)
                Txt(if (syncing) "Syncing..." else "Refresh Now", 12f, teal, weight = FontWeight.Black, tracking = 0.1f, case = Case.Upper)
            }
        }
    }
}

private fun Modifier.androidx_clickable(src: androidx.compose.foundation.interaction.MutableInteractionSource, onClick: () -> Unit) =
    this.then(Modifier.clickableNoIndication(src, onClick))

private fun Modifier.clickableNoIndication(src: androidx.compose.foundation.interaction.MutableInteractionSource, onClick: () -> Unit) =
    this.clickable(src, null, onClick = onClick)

/** previews/ScramblerPreview.tsx */
@Composable
private fun ScramblerPreview() {
    var input by remember { mutableStateOf("") }
    val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    val scrambled = remember(input) { if (input.isEmpty()) "" else "U2FsdGVkX1" + (0 until 15).map { chars[Random.nextInt(chars.length)] }.joinToString("") + "..." }
    var focused by remember { mutableStateOf(false) }
    Column(Modifier.widthIn(max = 320.dp).fillMaxWidth().padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        val shape = RoundedCornerShape(24.dp)
        Column(Modifier.fillMaxWidth().heightIn(min = 70.dp).clip(shape).background(Color.White.copy(alpha = 0.05f)).border(1.dp, Color.White.copy(alpha = 0.1f), shape).padding(20.dp),
            verticalArrangement = Arrangement.Center) {
            Txt("AES-256 encrypted stream", 7f, Color.White, Modifier.padding(bottom = 4.dp).alpha(0.4f), role = FontRole.Mono, tracking = 0.1f, case = Case.Upper)
            Txt(if (input.isEmpty()) "Waiting for input..." else scrambled, 10f, Lime, Modifier.alpha(0.8f), role = FontRole.Mono, leading = 1.25f)
        }
        val fShape = RoundedCornerShape(16.dp)
        Box(Modifier.fillMaxWidth().clip(fShape).background(Color.White.copy(alpha = 0.1f))
            .border(1.dp, if (focused) Lime.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.2f), fShape)) {
            BasicTextField(input, { input = it },
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 48.dp, top = 16.dp, bottom = 16.dp)
                    .let { m -> m.then(Modifier.onFocusChangedCompat { focused = it }) },
                singleLine = true, cursorBrush = SolidColor(Lime),
                textStyle = TextStyle(color = Color.White, fontSize = 14.sp, fontFamily = com.ratiod.portalprobe.ui.theme.resolveFamily(com.ratiod.portalprobe.ui.theme.FontRole.Body), lineHeight = 20.sp),
                decorationBox = { inner ->
                    Box { if (input.isEmpty()) Txt("type your name to encrypt...", 14f, Color.White.copy(alpha = 0.3f), leading = 1.43f, maxLines = 1); inner() }
                })
            LucideIcon(Lucide.Lock, Color.White.copy(alpha = 0.2f), Modifier.align(Alignment.CenterEnd).padding(end = 20.dp), size = 18.dp)
        }
    }
}

private fun Modifier.onFocusChangedCompat(f: (Boolean) -> Unit) = this.onFocusChanged { f(it.isFocused) }

/** previews/DevsPreview.tsx */
@Composable
private fun DevsPreview() {
    val uri = LocalUriHandler.current
    Column(Modifier.widthIn(max = 300.dp).fillMaxWidth().padding(horizontal = 8.dp)) {
        Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                DevCard("Akshith", "design & dev", "https://github.com/projectakshith", "https://www.instagram.com/akshithfilms/", "https://www.linkedin.com/in/akshith-rajesh/", 0)
                DevCard("Debaditya", "themes", "https://github.com/DebadityaMalakar", "https://www.instagram.com/anxy.4.uriel/", "https://www.linkedin.com/in/debaditya-malakar-3ba9b5334/", 2)
            }
            Column(Modifier.weight(1f).padding(top = 24.dp)) {
                DevCard("Prethiv", "core logic & dev", "https://github.com/wtfPrethiv", "https://www.instagram.com/_prethiv/", "https://www.linkedin.com/in/prethiv-sriman/", 1)
            }
        }
        val cur = LocalCurrent.current
        Column(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val thanks = buildAnnotatedString {
                append("special thanks to the goat aka the ")
                withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) { append("class pro") }
                append(" guy aka ")
                withStyle(SpanStyle(fontSize = 9.sp)) { append("RAHUL MARBAN") }
                append("\nwho basically saved our lives with his app and\nsupported on this one asw.")
            }
            Txt(thanks, 7f, cur, Modifier.padding(horizontal = 16.dp).alpha(0.6f).tap { uri.openUri("https://github.com/Rahuletto/ClassPro") },
                FontWeight.Bold, FontRole.Heading, tracking = 0.1f, leading = 1.625f, align = TextAlign.Center)
            val friends = buildAnnotatedString {
                append("and our friends who helped us\nthrough the dev period ")
                withStyle(SpanStyle(fontSize = 12.sp)) { append("UwU") }
            }
            Txt(friends, 7f, cur, Modifier.alpha(0.3f), FontWeight.Bold, FontRole.Heading, tracking = 0.1f, leading = 1.625f, align = TextAlign.Center)
        }
    }
}

@Composable
private fun DevCard(name: String, role: String, github: String, ig: String, linkedin: String, index: Int) {
    val uri = LocalUriHandler.current
    val plum = Color(0xFF381932); val cream = Color(0xFFFFF3E6)
    val dark = index % 2 == 0
    val tilt = if (dark) -2f else 2f
    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 1f else 0f, tween(150), label = "dev")
    val shape = RoundedCornerShape(19.2.dp)
    Column(
        Modifier.fillMaxWidth().graphicsLayer { rotationZ = tilt * (1f - press); val sc = 1f - 0.05f * press; scaleX = sc; scaleY = sc }
            .shadow(8.dp, shape).clip(shape).border(1.dp, Color.Black.copy(alpha = 0.05f), shape)
            .clickableNoIndication(src) {},
    ) {
        Column(Modifier.fillMaxWidth().background(if (dark) plum else cream).padding(horizontal = 12.dp, vertical = 10.dp)) {
            Txt(name, 14f, if (dark) cream else plum, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, leading = 1f, case = Case.Upper)
            Txt(role, 8f, (if (dark) cream else plum).copy(alpha = 0.6f), Modifier.padding(top = 2.dp), FontWeight.Bold, tracking = 0.1f, case = Case.Upper)
        }
        Row(Modifier.fillMaxWidth().background(if (dark) cream else plum).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)) {
            val fg = if (dark) plum else cream
            LucideIcon(Lucide.Github, fg, Modifier.tap { uri.openUri(github) }, size = 14.dp)
            LucideIcon(Lucide.Linkedin, fg, Modifier.tap { uri.openUri(linkedin) }, size = 14.dp)
            LucideIcon(Lucide.Instagram, fg, Modifier.tap { uri.openUri(ig) }, size = 14.dp)
        }
    }
}

/** The devs slide's lore + community block with the WhatsApp pill and chat bubbles. */
@Composable
private fun CommunityBlock() {
    val uri = LocalUriHandler.current
    val cream = Color(0xFFFFF3E6)
    val cur = LocalCurrent.current
    Column(Modifier.padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Txt("the lore", 10f, cream, weight = FontWeight.Black, tracking = 0.2f, case = Case.Upper)
            Txt("ratio'd was basically built for fun. thats it. thats the lore. \")", 12f, cur, Modifier.widthIn(max = 300.dp).alpha(0.8f), leading = 1.625f)
        }
        Column(Modifier.padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Txt("join the community", 10f, cream, weight = FontWeight.Black, tracking = 0.2f, case = Case.Upper)
            Txt("for sum fun, bug reports, and feature suggestions. if something breaks, just shout in the group.", 12f, cur, Modifier.widthIn(max = 280.dp).alpha(0.8f), leading = 1.625f)
        }
        Box(Modifier.fillMaxWidth().margin(top = (-8).dp), contentAlignment = Alignment.TopCenter) {
            CommunityPreview()
            val pulse = androidx.compose.animation.core.rememberInfiniteTransition(label = "wa")
            val sc by pulse.animateFloat(1f, 1.05f, androidx.compose.animation.core.infiniteRepeatable(tween(1000, easing = com.ratiod.portalprobe.ui.common.EaseInOut), androidx.compose.animation.core.RepeatMode.Reverse), label = "wa")
            val green = Color(0xFF25D366)
            Row(
                Modifier.align(Alignment.TopEnd).padding(end = 48.dp)
                    .graphicsLayer { rotationZ = 5f; scaleX = sc; scaleY = sc }
                    .shadow(20.dp, CircleShape, ambientColor = green.copy(alpha = 0.4f), spotColor = green.copy(alpha = 0.4f))
                    .clip(CircleShape).background(green).border(2.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                    .pressTap(0.95f) { Haptics.heavy(); uri.openUri("https://chat.whatsapp.com/D7wymoQ1zrQKqf4Qs4gw91") }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Txt("join da gng", 10f, Color.White, weight = FontWeight.Black, tracking = 0.1f, case = Case.Upper)
                WhatsappIcon(Color.White, 12.dp)
            }
        }
    }
}

@Composable
private fun CommunityPreview() {
    Box(Modifier.fillMaxWidth().height(192.dp).padding(top = 16.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(256.dp).blur(100.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.1f)))
        Column(Modifier.widthIn(max = 280.dp).fillMaxWidth().fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
            Bubble("Student", "yo, marks aren't updating...", 500, -5f, -8f, -20f, Alignment.Start,
                Color.White.copy(alpha = 0.05f), Color.White.copy(alpha = 0.9f), RoundedCornerShape(24.dp, 24.dp, 24.dp, 0.dp), FontWeight.Medium, Color.White.copy(alpha = 0.1f))
            Bubble("Devs", "fixed it. refresh blud!", 1800, 5f, 6f, 20f, Alignment.End,
                Lime, Ink, RoundedCornerShape(24.dp, 24.dp, 0.dp, 24.dp), FontWeight.Bold, null)
        }
    }
}

@Composable
private fun ColumnScope.Bubble(
    who: String, text: String, delayMs: Long, rotFrom: Float, rotTo: Float, xFrom: Float, align: Alignment.Horizontal,
    bg: Color, fg: Color, shape: RoundedCornerShape, weight: FontWeight, border: Color?,
) {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(delayMs); p.animateTo(1f, framerSpring(20f, 260f)) }
    Column(
        Modifier.align(align)
            .graphicsLayer { val s = p.value.coerceAtLeast(0f); scaleX = s; scaleY = s; alpha = p.value.coerceIn(0f, 1f); rotationZ = rotFrom + (rotTo - rotFrom) * p.value; translationX = xFrom.dp.toPx() * (1f - p.value) }
            .shadow(16.dp, shape).clip(shape).background(bg).let { if (border != null) it.border(1.dp, border, shape) else it }.padding(16.dp),
    ) {
        Txt(who, 8f, fg, Modifier.padding(bottom = 4.dp).alpha(0.4f), FontWeight.Black, tracking = 0.1f, case = Case.Upper)
        Txt(text, 11f, fg, weight = weight, leading = 1.25f)
    }
}

private const val WHATSAPP_PATH = "M17.472 14.382c-.297-.149-1.758-.867-2.03-.967-.273-.099-.471-.148-.67.15-.197.297-.767.966-.94 1.164-.173.199-.347.223-.644.075-.297-.15-1.255-.463-2.39-1.475-.883-.788-1.48-1.761-1.653-2.059-.173-.297-.018-.458.13-.606.134-.133.298-.347.446-.52.149-.174.198-.298.298-.497.099-.198.05-.371-.025-.52-.075-.149-.669-1.612-.916-2.207-.242-.579-.487-.5-.669-.51-.173-.008-.371-.01-.57-.01-.198 0-.52.074-.792.372-.272.297-1.04 1.016-1.04 2.479 0 1.462 1.065 2.875 1.213 3.074.149.198 2.096 3.2 5.077 4.487.709.306 1.262.489 1.694.625.712.227 1.36.195 1.871.118.571-.085 1.758-.719 2.006-1.413.248-.694.248-1.289.173-1.413-.074-.124-.272-.198-.57-.347m-5.421 7.403h-.004a9.87 9.87 0 01-5.031-1.378l-.361-.214-3.741.982.998-3.648-.235-.374a9.86 9.86 0 01-1.51-5.26c.001-5.45 4.436-9.884 9.888-9.884 2.64 0 5.122 1.03 6.988 2.898a9.825 9.825 0 012.893 6.994c-.003 5.45-4.437 9.884-9.885 9.884m8.413-18.297A14.142 14.142 0 0012 0C5.383 0 0 5.383 0 12c0 2.112.551 4.17 1.595 5.987L0 24l6.155-1.614A11.954 11.954 0 0012 24c6.617 0 12-5.383 12-12 0-3.204-1.248-6.216-3.514-8.482z"

@Composable
private fun WhatsappIcon(color: Color, size: Dp) {
    val path = remember { PathParser().parsePathString(WHATSAPP_PATH).toPath() }
    Canvas(Modifier.size(size)) {
        val s = this.size.minDimension / 24f
        scale(s, s, Offset.Zero) { drawPath(path, color) }
    }
}

// ---------------------------------------------------------------- theme selector

/** onboarding/ThemeSelector.tsx */
@Composable
private fun ThemeSelector(onComplete: () -> Unit) {
    val full by AppState.theme.collectAsState()
    LaunchedEffect(Unit) {
        val saved = Storage.get("ratiod_theme")
        if (saved.isNullOrEmpty() || saved.contains("default")) AppState.setTheme(buildTheme(UiStyle.Minimalist, ColorTheme.MinimalistDark))
    }
    val current = parseTheme(full).colorTheme
    val minimal = COLOR_THEMES.filter { it.id == ColorTheme.Default || it.id == ColorTheme.MinimalistDark }
    val others = COLOR_THEMES.filter { it.id == ColorTheme.Brutalist }
    val named = COLOR_THEMES.filter { it.id !in setOf(ColorTheme.Default, ColorTheme.MinimalistDark, ColorTheme.Brutalist) }
    fun pick(t: ThemeMeta) { Haptics.medium(); AppState.setTheme(buildTheme(UiStyle.Minimalist, t.id)) }

    Column(Modifier.padding(top = 8.dp).fillMaxSize()) {
        Txt("try defaults (stable). change later in profile.", 11f, Color.White.copy(alpha = 0.5f), Modifier.padding(bottom = 32.dp, start = 24.dp, end = 24.dp),
            FontWeight.Bold, tracking = 0.1f, leading = 1.625f, case = Case.Lower)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 80.dp), verticalArrangement = Arrangement.spacedBy(40.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Txt("Default Presets", 10f, Color.White.copy(alpha = 0.2f), Modifier.padding(horizontal = 4.dp), FontWeight.Black, tracking = 0.3f, case = Case.Upper)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    minimal.forEach { ThemeButton(it, current == it.id) { pick(it) } }
                    Box(Modifier.padding(vertical = 8.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.05f)))
                    others.forEach { ThemeButton(it, current == it.id) { pick(it) } }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Txt("Named Pallets", 10f, Color.White.copy(alpha = 0.4f), weight = FontWeight.Black, tracking = 0.3f, case = Case.Upper)
                        Txt("(for minimalist)", 8f, Color.White.copy(alpha = 0.2f), weight = FontWeight.Bold, tracking = 0.1f, case = Case.Upper)
                    }
                    Txt("</debaditiya>", 10f, Color.White.copy(alpha = 0.1f), weight = FontWeight.Bold, role = FontRole.Mono, tracking = -0.05f)
                }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { named.forEach { ThemeButton(it, current == it.id) { pick(it) } } }
            }
            Box(Modifier.padding(top = 16.dp, bottom = 40.dp)) {
                Box(Modifier.fillMaxWidth().shadow(20.dp, RoundedCornerShape(32.dp)).clip(RoundedCornerShape(32.dp)).background(Color.White)
                    .pressTap(0.95f, onClick = onComplete).padding(vertical = 20.dp), contentAlignment = Alignment.Center) {
                    Txt("start using ratio'd", 14f, Color(0xFF0E2A47), weight = FontWeight.Black, tracking = 0.1f, case = Case.Upper)
                }
            }
        }
    }
}

@Composable
private fun ThemeButton(t: ThemeMeta, active: Boolean, onClick: () -> Unit) {
    val name = when (t.id) { ColorTheme.Default -> "Minimalist Light"; ColorTheme.MinimalistDark -> "Minimalist Dark"; else -> t.name }
    val shape = RoundedCornerShape(32.dp)
    val bg by animateColorAsState(if (active) Color.White else Color.White.copy(alpha = 0.05f), tween(150), label = "tb")
    val fg by animateColorAsState(if (active) Color(0xFF0E2A47) else Color.White, tween(150), label = "tf")
    Row(
        Modifier.fillMaxWidth().clip(shape).background(bg).border(2.dp, if (active) Color.White else Color.White.copy(alpha = 0.1f), shape)
            .pressTap(0.98f, onClick = onClick).padding(20.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Txt(name, 14f, fg, weight = FontWeight.Black, tracking = 0.05f, case = Case.Upper)
            Txt(t.deity, 9f, fg.copy(alpha = 0.3f), weight = FontWeight.Black, tracking = 0.1f, leading = 1.25f, case = Case.Upper)
        }
        Row(Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.2f)).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            t.swatches.forEach { s -> Box(Modifier.size(10.dp).clip(CircleShape).background(s).border(1.dp, Color.White.copy(alpha = 0.1f), CircleShape)) }
        }
    }
}

// ---------------------------------------------------------------- privacy protocol

/** shared/PrivacyProtocol.tsx: full-screen sheet, spring(damping 25, stiffness 200) from the bottom. */
@Composable
fun PrivacyProtocol(open: Boolean, onClose: () -> Unit) {
    val cream = Color(0xFFF0EDE5)
    AnimatedVisibility(open,
        enter = slideInVertically(framerSpring(25f, 200f, visibilityThreshold = IntOffset(1, 1))) { it },
        exit = slideOutVertically(framerSpring(25f, 200f, visibilityThreshold = IntOffset(1, 1))) { it }) {
        BackHandler { onClose() }
        Column(Modifier.fillMaxSize().background(Ink).tap {}.safePadding(top = 32.dp, bottom = 32.dp).padding(horizontal = 32.dp)) {
            Row(Modifier.fillMaxWidth().padding(bottom = 48.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Txt("ratio'd", 24f, cream, weight = FontWeight.Black, role = FontRole.Urbanosta, tracking = -0.05f, case = Case.Lower)
                Box(Modifier.size(48.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.1f)).tap { Haptics.light(); onClose() }, contentAlignment = Alignment.Center) {
                    LucideIcon(Lucide.X, cream, size = 24.dp)
                }
            }
            Txt("how it\nworks.", 40f, cream, Modifier.padding(bottom = 32.dp), FontWeight.Black, FontRole.Heading, tracking = -0.05f, leading = 0.9f, case = Case.Lower)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(40.dp)) {
                PrivacySection(Lucide.Lock, "AES-256 Encryption",
                    "When you log in, we use window.crypto to generate a unique 32-byte key locally on your device. Your Academia credentials and session cookies are encrypted using AES-256 before ever touching localStorage.")
                PrivacySection(Lucide.ServerOff, "Stateless Proxy",
                    "We don't have a user database. Our FastAPI backend acts strictly as a stateless proxy scraper. It takes your decrypted credentials, authenticates with the SRM portal, parses the HTML into JSON, and immediately drops the session data.")
                PrivacySection(Lucide.Database, "Local-First Caching",
                    "All your parsed data (attendance, marks, schedule) is cached in your browser's localStorage for offline access. Deleting the app or clearing your browser cache acts as a permanent kill switch, wiping everything.")
            }
            Txt("we built this for fun.\n we don't own the data, and we don't own the portal.\nuse it at your own risk, gng.", 9f, cream,
                Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 16.dp).alpha(0.3f), FontWeight.Bold, FontRole.Heading, tracking = 0.1f, leading = 1.625f, case = Case.Lower, align = TextAlign.Center)
            Box(Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(cream).pressTap(0.98f) { Haptics.light(); onClose() }.padding(vertical = 20.dp),
                contentAlignment = Alignment.Center) {
                Txt("understood", 16f, Ink, weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.2f, case = Case.Upper)
            }
        }
    }
}

@Composable
private fun PrivacySection(icon: LucideIconData, title: String, body: String) {
    val cream = Color(0xFFF0EDE5)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            LucideIcon(icon, Color.White.copy(alpha = 0.6f), size = 18.dp)
            Txt(title, 14f, Color.White, weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.2f, case = Case.Upper)
        }
        Txt(body, 12f, cream, Modifier.alpha(0.7f), FontWeight.Bold, FontRole.Heading, leading = 1.625f)
    }
}

/** Negative margins (Tailwind -m*) via layout offset. */
private fun Modifier.margin(top: Dp = 0.dp, horizontal: Dp = 0.dp) = this.layout { m, c ->
    val h = horizontal.roundToPx(); val t = top.roundToPx()
    val p = m.measure(c.copy(maxWidth = (c.maxWidth - 2 * h).coerceAtLeast(0), minWidth = 0))
    layout(p.width + 2 * h, (p.height + t).coerceAtLeast(0)) { p.place(h, t) }
}
