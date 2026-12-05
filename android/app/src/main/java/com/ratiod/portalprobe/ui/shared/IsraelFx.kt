package com.ratiod.portalprobe.ui.shared

import android.graphics.BlurMaskFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PathMeasure
import android.graphics.Shader
import android.media.MediaPlayer
import android.net.Uri
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.PathParser
import com.ratiod.portalprobe.R
import com.ratiod.portalprobe.data.AppState
import com.ratiod.portalprobe.ui.common.Haptics
import com.ratiod.portalprobe.ui.common.SystemBackHandler
import com.ratiod.portalprobe.ui.common.pressTap
import com.ratiod.portalprobe.ui.common.tap
import com.ratiod.portalprobe.ui.icons.Lucide
import com.ratiod.portalprobe.ui.icons.LucideIcon
import com.ratiod.portalprobe.ui.theme.Case
import com.ratiod.portalprobe.ui.theme.R8
import com.ratiod.portalprobe.ui.theme.Txt
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * The israel theme's easter eggs (IsraelParticles + IsraelWelcome on the web):
 * stars of david on every tap and drifting up ambiently, a polaroid that floats
 * across now and then (tap it for a line), a news ticker, and on switching into
 * the theme the ink-traced "welcome / to tel aviv" → clip → "shalom." sheet.
 */
object IsraelFx {
    /** Pointer-downs anywhere in the app shell, in root coordinates (px). */
    internal val taps = MutableSharedFlow<Offset>(extraBufferCapacity = 8)
    /** The welcome takes over the screen: the particle layer stands down meanwhile. */
    internal val welcomeLive = MutableStateFlow(false)
}

private val isIsraelTheme get() = AppState.theme.value.contains("israel")

/** Observes (never consumes) every pointer-down below it, for the tap stars. */
fun Modifier.israelTaps(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val e = awaitPointerEvent(PointerEventPass.Initial)
            if (e.type == PointerEventType.Press) e.changes.firstOrNull()?.let { IsraelFx.taps.tryEmit(it.position) }
        }
    }
}

@Composable
fun IsraelOverlays(haze: HazeState, toDashboard: () -> Unit) {
    val theme by AppState.theme.collectAsState()
    val israel = theme.contains("israel")
    IsraelParticles(israel, haze)
    IsraelWelcome(theme, toDashboard)
}

// ---------------------------------------------------------------- particles

private val STAR_COLORS = listOf(Color(0xFF4DA3FF), Color(0xFF0038B8), Color(0xFF7FB2FF), Color(0xFFEAF2FF))
private val AMBIENT_STAR_COLORS = listOf(Color(0xFF4DA3FF), Color(0xFF7FB2FF), Color(0xFFEAF2FF))

private val TICKER_LINES = listOf(
    "cottage went to eight shekels. they boycotted the cheese before the government",
    "special situation in the city. your plans have been reclassified",
    "davka. it does not translate. that is the point",
    "after the holidays. the national deadline for never",
    "leaves. pink things. dwarfs. that was the code for the gifts",
    "neither bloc has 61. the beach is open. the coffee is mud",
    "your attendance fell faster than the shekel",
    "87% attendance, 0% guilty verdicts",
    "day order dropped. knesset dissolved.",
    "trial adjourned. again.",
    "the ice cream budget is classified",
    "epstein didn't kill himself",
)
private val EPSTEIN_TAP_LINES = listOf(
    "security footage 'malfunctioned'",
    "you can't prove that",
    "the cameras were 'under maintenance'",
    "the list remains 'national security'",
)
private val BIBI_TAP_LINES = listOf(
    "+1 seat in the coalition",
    "trial adjourned for another 3 months",
    "the ice cream budget just increased",
    "a new day order has been decreed",
    "the coalition holds. barely.",
)

/** Positions/sizes in dp (CSS px); one step = one 16 ms web tick. */
private class Star(
    var x: Float, var y: Float, var size: Float, val color: Color,
    val vx: Float, var vy: Float, var rot: Float,
    val decay: Float? = null, val op: Float? = null,
)

private class Floater(val id: Long, val epstein: Boolean, val y: Float, val fromLeft: Boolean, val duration: Int)

@Composable
private fun IsraelParticles(active: Boolean, haze: HazeState) {
    val videoLive by IsraelFx.welcomeLive.collectAsState()
    val density = LocalDensity.current
    val conf = LocalConfiguration.current
    val stars = remember { mutableStateListOf<Star>() }
    var frame by remember { mutableFloatStateOf(0f) } // bumps every tick to redraw
    var floater by remember { mutableStateOf<Floater?>(null) }
    var ticker by remember { mutableStateOf<String?>(null) }
    var tickerKey by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()

    fun add(s: Star) { stars.add(s); while (stars.size > 40) stars.removeAt(0) }
    fun spawnAt(xDp: Float, yDp: Float) {
        repeat(2 + Random.nextInt(3)) {
            val a = Random.nextFloat() * 2f * PI.toFloat()
            add(Star(
                x = xDp + (Random.nextFloat() - 0.5f) * 20f, y = yDp + (Random.nextFloat() - 0.5f) * 20f,
                size = (10 + Random.nextInt(12)).toFloat(), color = STAR_COLORS.random(),
                vx = cos(a) * 1.2f, vy = -(1.5f + Random.nextFloat() * 2f), rot = Random.nextFloat() * 360f,
            ))
        }
    }
    var tickerJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    fun showTicker(line: String) {
        ticker = line; tickerKey++
        tickerJob?.cancel()
        tickerJob = scope.launch { delay(4200); ticker = null }
    }

    // tap stars
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        IsraelFx.taps.collect { p -> with(density) { spawnAt(p.x.toDp().value, p.y.toDp().value) } }
    }
    // physics, 16 ms steps like the web interval
    LaunchedEffect(Unit) {
        var last = withFrameMillis { it }
        var acc = 0f
        while (isActive) {
            withFrameMillis { now ->
                acc += (now - last).coerceAtMost(100L); last = now
                var changed = false
                while (acc >= 16f) {
                    acc -= 16f
                    val it = stars.iterator()
                    while (it.hasNext()) {
                        val p = it.next()
                        p.x += p.vx; p.y += p.vy
                        if (p.decay == null) p.vy -= 0.02f
                        p.size = max(0f, p.size - (p.decay ?: 0.25f))
                        p.rot += if (p.decay != null) 1f else 4f
                        if (p.size <= 0f) it.remove()
                        changed = true
                    }
                }
                if (changed) frame++
            }
        }
    }
    // ambient stars, floaters, ticker
    LaunchedEffect(active) {
        if (!active) { floater = null; ticker = null; return@LaunchedEffect }
        launch {
            while (true) {
                delay(2400)
                if (stars.size > 24) continue
                add(Star(
                    x = Random.nextFloat() * conf.screenWidthDp, y = conf.screenHeightDp + 16f,
                    size = 9 + Random.nextFloat() * 10, color = AMBIENT_STAR_COLORS.random(),
                    vx = (Random.nextFloat() - 0.5f) * 0.3f, vy = -(0.25f + Random.nextFloat() * 0.35f),
                    rot = Random.nextFloat() * 360f, decay = 0.025f + Random.nextFloat() * 0.02f,
                    op = 0.3f + Random.nextFloat() * 0.2f,
                ))
            }
        }
        launch {
            while (true) {
                delay(45_000)
                if (Random.nextFloat() > 0.35f) {
                    val f = Floater(
                        System.currentTimeMillis(), epstein = Random.nextFloat() < 0.34f,
                        y = 12 + Random.nextFloat() * 38, fromLeft = Random.nextBoolean(),
                        duration = 11_000 + Random.nextInt(3000),
                    )
                    floater = f
                    launch { delay(15_000); if (floater === f) floater = null }
                }
            }
        }
        launch {
            delay(12_000)
            while (true) { showTicker(TICKER_LINES.random()); delay(40_000) }
        }
    }

    if (!active || videoLive) return
    val c = R8.colors
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            frame // read so each tick redraws
            for (p in stars) {
                if (p.size <= 0f) continue
                val s = p.size * density.density
                val x = p.x * density.density
                val y = p.y * density.density
                translate(x, y) {
                    rotate(p.rot, pivot = Offset(s / 2f, s / 2f)) {
                        drawStar(p.color.copy(alpha = p.op ?: 0.9f), s, 1.8f)
                    }
                }
            }
        }

        // the floating polaroid
        val fl = floater
        if (fl != null) androidx.compose.runtime.key(fl.id) {
            val prog = remember(fl.id) { Animatable(0f) }
            LaunchedEffect(fl.id) { prog.animateTo(1f, tween(fl.duration, easing = LinearEasing)) }
            val w = conf.screenWidthDp
            val from = if (fl.fromLeft) -0.15f * w else 1.15f * w
            val to = if (fl.fromLeft) 1.15f * w else -0.15f * w
            Box(
                Modifier
                    .offset { IntOffset(((from + (to - from) * prog.value) * density.density).toInt(), (conf.screenHeightDp * fl.y / 100f * density.density).toInt()) }
                    .rotate(if (fl.fromLeft) 4f else -4f)
                    .pressTap(1.15f) {
                        Haptics.success()
                        val cx = from + (to - from) * prog.value + 46f
                        spawnAt(cx, conf.screenHeightDp * fl.y / 100f + 64f)
                        showTicker((if (fl.epstein) EPSTEIN_TAP_LINES else BIBI_TAP_LINES).random())
                        floater = null
                    }
                    .shadow(30.dp, RoundedCornerShape(6.dp), ambientColor = Color.Black.copy(alpha = 0.45f), spotColor = Color.Black.copy(alpha = 0.45f))
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.White)
                    .width(92.dp)
                    .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 16.dp),
            ) {
                Image(
                    painterResource(if (fl.epstein) R.drawable.israel_epstein else R.drawable.israel_bibi), null,
                    Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(3.dp)),
                    contentScale = ContentScale.Crop, alignment = Alignment.TopCenter,
                )
            }
        }

        // ticker
        val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Box(
            Modifier.align(Alignment.BottomEnd).padding(start = 16.dp, end = 16.dp, bottom = bottomInset + 72.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            val line = ticker
            if (line != null) androidx.compose.runtime.key(tickerKey) {
                val x = remember { Animatable(conf.screenWidthDp * 0.7f) }
                val a = remember { Animatable(0f) }
                LaunchedEffect(Unit) {
                    launch { x.animateTo(0f, spring(dampingRatio = 24f / (2f * kotlin.math.sqrt(170f)), stiffness = 170f)) }
                    launch { a.animateTo(1f, spring(dampingRatio = 24f / (2f * kotlin.math.sqrt(170f)), stiffness = 170f)) }
                }
                val shape = RoundedCornerShape(16.dp)
                Txt(
                    line, 11f, c.muted,
                    Modifier
                        .graphicsLayer { translationX = x.value * density.density; alpha = a.value.coerceIn(0f, 1f) }
                        .clip(shape)
                        .background(c.surface90)
                        .border(1.dp, c.subtle, shape)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    weight = FontWeight.Bold, tracking = 0.1f, case = Case.Lower, align = TextAlign.Center,
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStar(color: Color, size: Float, stroke: Float) {
    val s = size / 24f
    fun tri(vararg p: Float) = androidx.compose.ui.graphics.Path().apply {
        moveTo(p[0] * s, p[1] * s); lineTo(p[2] * s, p[3] * s); lineTo(p[4] * s, p[5] * s); close()
    }
    val st = androidx.compose.ui.graphics.drawscope.Stroke(stroke * s, join = androidx.compose.ui.graphics.StrokeJoin.Miter)
    drawPath(tri(12f, 2f, 21.5f, 18.5f, 2.5f, 18.5f), color, style = st)
    drawPath(tri(12f, 22f, 2.5f, 5.5f, 21.5f, 5.5f), color, style = st)
}

// ---------------------------------------------------------------- welcome

private enum class Stage { Greet, Video, Sheet }

private val OutExpo = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private val InOut = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)
private val INK = Color(0xFFEAF2FF)
private val NAVY = Color(0xFF0A1428)

@Composable
private fun IsraelWelcome(theme: String, toDashboard: () -> Unit) {
    var show by remember { mutableStateOf(false) }
    var stage by remember { mutableStateOf(Stage.Greet) }
    var muted by remember { mutableStateOf(false) }
    // only a *switch* into israel fires it, never a cold start already on it
    var prev by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(theme) {
        val isIsrael = theme.contains("israel")
        val p = prev
        if (isIsrael && p != null && !p.contains("israel")) {
            Haptics.success(); stage = Stage.Greet; muted = false; show = true
        } else if (!isIsrael && show) {
            show = false; stage = Stage.Greet; muted = false
        }
        prev = theme
    }
    DisposableEffect(show) {
        IsraelFx.welcomeLive.value = show
        onDispose { IsraelFx.welcomeLive.value = false }
    }
    fun dismiss(dash: Boolean = false) {
        Haptics.selection(); show = false
        if (dash) toDashboard()
    }
    SystemBackHandler(show) { dismiss() }

    AnimatedVisibility(show, enter = fadeIn(tween(300)), exit = fadeOut(tween(300))) {
        val c = R8.colors
        val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Box(Modifier.fillMaxSize().background(NAVY).pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }) {
            if (stage == Stage.Greet) Greet(bottom) { Haptics.medium(); stage = Stage.Video }
            else {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    WelcomeVideo(muted, stage == Stage.Video) { if (stage == Stage.Video) { Haptics.success(); stage = Stage.Sheet } }
                    if (stage == Stage.Sheet) {
                        val a = remember { Animatable(0f) }
                        val col = remember { androidx.compose.animation.Animatable(Color(0xFFF0EEE9)) }
                        LaunchedEffect(Unit) {
                            launch { a.animateTo(1f, tween(400, easing = FastOutSlowInEasing)) }
                            launch { delay(300); col.animateTo(NAVY, tween(1100, easing = FastOutSlowInEasing)) }
                        }
                        Box(Modifier.fillMaxSize().graphicsLayer { alpha = a.value }.background(col.value))
                    }
                    Box(
                        Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = bottom + 28.dp).size(44.dp)
                            .pressTap(0.9f) { muted = !muted; Haptics.selection() }
                            .clip(CircleShape).background(Color.White.copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center,
                    ) { LucideIcon(if (muted) Lucide.VolumeX else Lucide.Volume2, Color.White, size = 19.dp) }
                }
            }

            if (stage == Stage.Sheet) {
                val a = remember { Animatable(0f) }
                LaunchedEffect(Unit) { delay(400); a.animateTo(1f, tween(550, easing = FastOutSlowInEasing)) }
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, bottom = bottom + 20.dp)
                        .graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 18f * density }
                        .blur(((1f - a.value) * 8f).dp)
                        .clip(RoundedCornerShape(28.dp)).background(c.bg)
                        .border(1.dp, c.subtle, RoundedCornerShape(28.dp))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.padding(bottom = 20.dp).size(40.dp, 6.dp).clip(CircleShape).background(c.text.copy(alpha = 0.1f)))
                    Box(
                        Modifier.padding(bottom = 16.dp).rotate(-1f)
                            .border(1.dp, c.highlight, RoundedCornerShape(8.dp)).padding(4.dp),
                    ) {
                        Image(
                            painterResource(R.drawable.israel_bibi), "bibi",
                            Modifier.size(112.dp, 144.dp).clip(RoundedCornerShape(4.dp)),
                            contentScale = ContentScale.Crop, alignment = Alignment.TopCenter,
                        )
                    }
                    Txt("shalom.", 30f, c.text, weight = FontWeight.Black, tracking = 0.08f, leading = 1f)
                    Box(Modifier.padding(vertical = 12.dp).size(56.dp, 2.dp).background(c.highlight))
                    Txt(
                        "you have been admitted to the coalition.\nyour attendance is now a matter of national security.",
                        13f, c.muted, Modifier.padding(bottom = 24.dp),
                        weight = FontWeight.Light, tracking = 0.025f, case = Case.Lower, align = TextAlign.Center,
                    )
                    Box(
                        Modifier.fillMaxWidth().pressTap(0.95f) { dismiss(true) }
                            .clip(RoundedCornerShape(16.dp)).background(c.highlight).padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) { Txt("yalla, to the dashboard", 13f, c.bg, weight = FontWeight.Black, tracking = 0.1f, case = Case.Upper) }
                }
            }

            Txt(
                "skip", 13f, c.muted,
                Modifier.align(Alignment.TopEnd).padding(top = top + 16.dp, end = 20.dp).tap { dismiss() },
                weight = FontWeight.Bold, tracking = 0.2f, case = Case.Lower,
            )
        }
    }
}

@Composable
private fun Greet(bottom: androidx.compose.ui.unit.Dp, onTap: () -> Unit) {
    // one clock for the whole css timeline (ms since shown)
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameMillis { it }
        while (t < 4600f) withFrameMillis { t = (it - start).toFloat() }
    }
    val drift = rememberInfiniteTransition(label = "drift")
    val da by drift.animateFloat(0f, 1f, infiniteRepeatable(tween(7000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "a")
    val db by drift.animateFloat(0f, 1f, infiniteRepeatable(tween(8500, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b")
    val c = R8.colors

    BoxWithConstraints(Modifier.fillMaxSize().tap(onClick = onTap), contentAlignment = Alignment.Center) {
        val w = maxWidth.value; val h = maxHeight.value
        Canvas(Modifier.fillMaxSize()) {
            val px = density
            // blur-3xl blobs, drawn as soft radial falloffs
            val r1 = 0.35f * w * px
            val c1 = Offset((-0.12f * w + 0.35f * w + w * (-0.08f + 0.14f * da) * 0.7f) * px, (-0.18f * h + 0.35f * w + w * (-0.06f + 0.14f * da) * 0.7f) * px)
            drawCircle(Brush.radialGradient(listOf(Color(0x290038B8), Color(0x000038B8)), c1, r1 * (1f + 0.12f * da) * 1.3f), r1 * (1f + 0.12f * da) * 1.3f, c1)
            val r2 = 0.30f * w * px
            val c2 = Offset((w + 0.14f * w - 0.30f * w + w * (0.06f - 0.12f * db) * 0.6f) * px, (h + 0.16f * h - 0.30f * w + w * (0.04f - 0.12f * db) * 0.6f) * px)
            drawCircle(Brush.radialGradient(listOf(Color(0x1F4DA3FF), Color(0x004DA3FF)), c2, r2 * (1.08f - 0.13f * db) * 1.3f), r2 * (1.08f - 0.13f * db) * 1.3f, c2)
        }

        val em = (w * 0.095f).coerceIn(38.4f, 80f)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy((em * 0.6f).dp)) {
            InkLine(IsraelPaths.WELCOME, IsraelPaths.WELCOME_VIEWBOX, min(w * 0.92f, 720f), em * 1.5f, t, itemDelay = 0f, traceDelay = 150f)
            InkLine(IsraelPaths.TAVIV, IsraelPaths.TAVIV_VIEWBOX, min(w * 0.76f, 600f), em * 1.5f, t, itemDelay = 1050f, traceDelay = 1200f)
        }

        val hint = ((t - 3900f) / 600f).coerceIn(0f, 1f)
        Txt(
            "tap anywhere", 13f, c.muted,
            Modifier.align(Alignment.BottomCenter).padding(bottom = bottom + 64.dp).graphicsLayer { alpha = hint },
            weight = FontWeight.Bold, tracking = 0.25f, case = Case.Lower,
        )
    }
}

private fun seg(t: Float, delay: Float, dur: Float) = ((t - delay) / dur).coerceIn(0f, 1f)

/** One traced line: the outline is inked along its length, then filled, glowing as it goes. */
@Composable
private fun InkLine(data: String, vb: FloatArray, wDp: Float, hDp: Float, t: Float, itemDelay: Float, traceDelay: Float) {
    val path = remember(data) { PathParser.createPathFromPathData(data) }
    val contours = remember(path) {
        val pm = PathMeasure(path, false)
        buildList { do { if (pm.length > 0f) add(pm.length to android.graphics.Path().also { pm.getSegment(0f, pm.length, it, true) }) } while (pm.nextContour()) }
    }
    val bounds = remember(path) { android.graphics.RectF().also { path.computeBounds(it, true) } }
    val stroke = remember(bounds) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 46f; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND
            shader = LinearGradient(bounds.left, 0f, bounds.right, 0f,
                intArrayOf(0xFF4DA3FF.toInt(), 0xFF7FB2FF.toInt(), 0xFFEAF2FF.toInt()), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        }
    }
    val fill = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = INK.toArgb() } }
    val glow = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = 0xFF4DA3FF.toInt() } }
    val partial = remember { android.graphics.Path() }
    val measure = remember { PathMeasure() }

    val item = OutExpo.transform(seg(t, itemDelay, 1100f))
    val trace = InOut.transform(seg(t, traceDelay, 1150f))
    val fillA = seg(t, 2400f, 600f)
    val sharpen = seg(t, 2400f, 800f)
    // io-glow: 0 → 22px @55% → 10px over 2.2s, then io-sharpen hands over 20 → 9
    val g = seg(t, traceDelay, 2200f)
    val glowPx = if (t >= 2400f) 20f + (9f - 20f) * sharpen
        else if (g < 0.55f) 22f * (g / 0.55f) else 22f + (10f - 22f) * ((g - 0.55f) / 0.45f)
    val glowAlpha = if (t >= 2400f) 0.5f + (0.18f - 0.5f) * sharpen
        else if (g < 0.55f) 0.55f * (g / 0.55f) else 0.55f + (0.18f - 0.55f) * ((g - 0.55f) / 0.45f)
    val blurDp = if (item < 1f) 10f * (1f - item) else if (t >= 2400f) 5f * (1f - sharpen) else 0f

    Canvas(
        Modifier.size(wDp.dp, hDp.dp)
            .graphicsLayer { alpha = item; val s = 1.06f - 0.06f * item; scaleX = s; scaleY = s }
            .blur(blurDp.dp, androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded),
    ) {
        val scale = min(size.width / vb[2], size.height / vb[3])
        val dx = (size.width - vb[2] * scale) / 2f - vb[0] * scale
        val dy = (size.height - vb[3] * scale) / 2f - vb[1] * scale
        drawIntoCanvas { cv ->
            val n = cv.nativeCanvas
            n.save(); n.translate(dx, dy); n.scale(scale, scale)
            if (glowPx > 0.5f && glowAlpha > 0.01f) {
                glow.alpha = (glowAlpha * 255).toInt()
                glow.maskFilter = BlurMaskFilter(glowPx * density / scale, BlurMaskFilter.Blur.NORMAL)
                partial.reset()
                for ((len, p) in contours) { measure.setPath(p, false); measure.getSegment(0f, len * trace, partial, true) }
                glow.style = Paint.Style.STROKE; glow.strokeWidth = 46f
                n.drawPath(partial, glow)
            }
            if (trace > 0f) {
                if (trace >= 1f) n.drawPath(path, stroke)
                else {
                    partial.reset()
                    for ((len, p) in contours) { measure.setPath(p, false); measure.getSegment(0f, len * trace, partial, true) }
                    n.drawPath(partial, stroke)
                }
            }
            if (fillA > 0f) { fill.alpha = (fillA * 255).toInt(); n.drawPath(path, fill) }
            n.restore()
        }
    }
}

@Composable
private fun WelcomeVideo(muted: Boolean, watching: Boolean, onEnding: () -> Unit) {
    val ctx = LocalContext.current
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var view by remember { mutableStateOf<VideoView?>(null) }
    LaunchedEffect(muted, player) { player?.let { runCatching { val v = if (muted) 0f else 1f; it.setVolume(v, v) } } }
    // begin the handoff while the clip is still moving (last 0.45 s)
    LaunchedEffect(view, watching) {
        val v = view ?: return@LaunchedEffect
        while (watching) {
            val d = v.duration
            if (d > 0 && d - v.currentPosition < 450) { onEnding(); break }
            delay(50)
        }
    }
    DisposableEffect(Unit) { onDispose { view?.stopPlayback() } }
    AndroidView(
        factory = {
            FrameLayout(it).apply {
                val v = VideoView(it)
                addView(v, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.CENTER))
                v.setOnPreparedListener { mp -> player = mp; val vol = if (muted) 0f else 1f; mp.setVolume(vol, vol); v.start() }
                v.setOnCompletionListener { onEnding() }
                v.setOnErrorListener { _, _, _ -> onEnding(); true }
                v.setVideoURI(Uri.parse("android.resource://${ctx.packageName}/${R.raw.israel_epsteindance}"))
                view = v
            }
        },
        modifier = Modifier.fillMaxSize(),
    )
}
