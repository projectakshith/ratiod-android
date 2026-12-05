package com.ratiod.portalprobe.ui

import com.ratiod.portalprobe.ui.shared.israelTaps
import com.ratiod.portalprobe.ui.common.LocalSkipEntrance
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.layout
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ratiod.portalprobe.data.AppState
import com.ratiod.portalprobe.data.rememberStored
import com.ratiod.portalprobe.ui.common.Bezier
import com.ratiod.portalprobe.ui.common.Haptics
import com.ratiod.portalprobe.ui.common.tap
import com.ratiod.portalprobe.ui.minimal.MinimalDashboard
import com.ratiod.portalprobe.ui.theme.Case
import com.ratiod.portalprobe.ui.theme.FontRole
import com.ratiod.portalprobe.ui.theme.ProvideRatiodTheme
import com.ratiod.portalprobe.ui.theme.R8
import com.ratiod.portalprobe.ui.theme.RatiodTheme
import com.ratiod.portalprobe.ui.theme.Txt
import com.ratiod.portalprobe.ui.theme.UiStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.abs
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur

/** The five app routes, in swipe order (MinimalTheme's `paths`). */
enum class Tab(val id: String, val label: String) {
    Marks("marks", "marks"), Attendance("attendance", "attnd"), Home("home", "home"),
    Timetable("timetable", "time"), Calendar("calendar", "cal");

    companion object { fun of(id: String) = entries.firstOrNull { it.id == id } ?: if (id == "dashboard") Home else null }
}

/** AppLayoutContext: what screens need from the shell. */
class AppNav(
    val tab: Tab,
    val go: (Tab) -> Unit,
    val openSettings: () -> Unit,
    val setSwipeDisabled: (Boolean) -> Unit,
)

val LocalAppNav = staticCompositionLocalOf<AppNav> { error("no AppNav") }

@Composable
fun RatiodRoot() {
    val full by AppState.theme.collectAsState()
    val theme = remember(full) { RatiodTheme.of(full) }
    ProvideRatiodTheme(theme) {
        val session by rememberStored("ratio_session")
        val onboarded by rememberStored("ratiod_onboarded")
        val pending by AppState.onboardingPending.collectAsState()
        Box(Modifier.fillMaxSize().background(R8.colors.bg)) {
            when {
                session != "active" && !pending -> CompositionLocalProvider(com.ratiod.portalprobe.ui.theme.LocalFontOverrideDisabled provides true) {
                    com.ratiod.portalprobe.ui.shared.LoginScreen()
                }
                onboarded != "true" -> com.ratiod.portalprobe.ui.onboarding.OnboardingScreen()
                else -> AppLayout()
            }
        }
    }
}

@Composable
private fun AppLayout() {
    var tab by rememberSaveable { mutableStateOf(Tab.Home) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var swipeDisabled by remember { mutableStateOf(false) }
    val nav = AppNav(tab, { tab = it }, { settingsOpen = true }, { swipeDisabled = it })
    val ui = R8.theme.uiStyle

    CompositionLocalProvider(LocalAppNav provides nav) {
        // one blur source over the whole app for the full-screen overlays' backdrop-blur
        val appHaze = rememberHazeState()
        Box(Modifier.fillMaxSize().background(R8.colors.bg).israelTaps()) {
            Box(Modifier.fillMaxSize().hazeSource(appHaze)) {
                if (ui == UiStyle.Brutalist) com.ratiod.portalprobe.ui.brutal.BrutalistShell(tab, { tab = it }, swipeDisabled)
                else MinimalShell(tab, { tab = it }, swipeDisabled)
            }
            com.ratiod.portalprobe.ui.shared.FeedbackPopup(appHaze)
            com.ratiod.portalprobe.ui.shared.CommunityPopup(appHaze)
            com.ratiod.portalprobe.ui.shared.SettingsPage(settingsOpen) { settingsOpen = false }
            val historyOpen by com.ratiod.portalprobe.data.AppState.isUpdateHistoryOpen.collectAsState()
            com.ratiod.portalprobe.ui.shared.UpdateHistory(historyOpen) { com.ratiod.portalprobe.data.AppState.isUpdateHistoryOpen.value = false }
            // The launch check found (and usually staged) an update: offer it once.
            val prompt by com.ratiod.portalprobe.data.AppUpdater.prompt.collectAsState()
            com.ratiod.portalprobe.ui.shared.UpdateModal(prompt != null, { com.ratiod.portalprobe.data.AppUpdater.dismissPrompt() }, prompt)
            com.ratiod.portalprobe.ui.shared.AppOverlays(appHaze)
            com.ratiod.portalprobe.ui.shared.TimetablePreviewModal(appHaze)
            com.ratiod.portalprobe.ui.shared.IsraelOverlays(appHaze) { settingsOpen = false; tab = Tab.Home }
        }
    }
}

/**
 * Predictive back from any tab to home: the dashboard is composed underneath (already
 * settled, no entrance) and the current page shrinks/slides with the gesture. On release
 * the page fades off and the same dashboard composition becomes the live one, so nothing
 * remounts or replays.
 */
@Composable
internal fun TabHost(tab: Tab, go: (Tab) -> Unit, content: @Composable (Tab) -> Unit) {
    val progress = remember { Animatable(0f) }
    val leave = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var edgeLeft by remember { mutableStateOf(true) }
    val bg = R8.colors.bg

    LaunchedEffect(tab) { progress.snapTo(0f); leave.snapTo(0f) }
    com.ratiod.portalprobe.ui.common.SystemBackHandler(
        tab != Tab.Home,
        onStart = { e -> edgeLeft = e.swipeEdge == androidx.activity.BackEventCompat.EDGE_LEFT },
        onProgress = { e -> scope.launch { progress.snapTo(e.progress) } },
        onCancel = { scope.launch { progress.animateTo(0f, tween(200)) } },
    ) {
        Haptics.light()
        scope.launch {
            // ColorOS sends no swipe progress, so the preview plays on release: the page
            // shrinks toward the swipe edge and, overlapping, slides off over the dashboard
            if (progress.value < 0.05f) {
                launch { progress.animateTo(1f, tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
                kotlinx.coroutines.delay(110)
            }
            leave.animateTo(1f, tween(200, easing = androidx.compose.animation.core.FastOutSlowInEasing))
            go(Tab.Home)
        }
    }

    Box(Modifier.fillMaxSize()) {
        val p = progress.value
        if (tab == Tab.Home || p > 0f) key(Tab.Home) {
            CompositionLocalProvider(LocalSkipEntrance provides (tab != Tab.Home)) {
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        // the destination eases up from slightly behind, like system back-to-home
                        if (tab != Tab.Home) {
                            val s = 0.94f + 0.06f * maxOf(p, leave.value)
                            scaleX = s; scaleY = s
                        }
                    },
                ) { content(Tab.Home) }
            }
        }
        if (tab != Tab.Home) key(tab) {
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer {
                        if (p > 0f) {
                            val s = 1f - 0.1f * p
                            scaleX = s; scaleY = s
                            translationX = (if (edgeLeft) 1 else -1) * size.width * (0.08f * p + 0.12f * leave.value)
                            alpha = 1f - leave.value
                            shape = androidx.compose.foundation.shape.RoundedCornerShape((28 * p).dp)
                            clip = true
                        }
                    }
                    // opaque card so the dashboard doesn't show through the page's content
                    .then(if (p > 0f) Modifier.background(bg) else Modifier),
            ) { content(tab) }
        }
    }
}

@Composable
private fun MinimalShell(tab: Tab, go: (Tab) -> Unit, swipeDisabled: Boolean) {
    val c = R8.colors
    val nav = LocalAppNav.current
    var alertsOpen by rememberSaveable { mutableStateOf(false) }
    var overlayOpen by remember { mutableStateOf(false) }
    val data by AppState.userData.collectAsState()
    val haze = rememberHazeState()
    // the pill is on every tab; the user can flick it away and bring it back
    var pillHidden by rememberSaveable { mutableStateOf(false) }
    val showPill = { if (pillHidden) { pillHidden = false; Haptics.light() } }
    // scrolling back up (or pulling at the top) by ~120dp brings a hidden pill back
    val revealOnScrollUp = remember {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            var up = 0f
            override fun onPreScroll(available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                if (source == androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput) {
                    up = if (available.y > 0f) up + available.y else 0f
                    if (up > 120f * density) { up = 0f; showPill() }
                }
                return androidx.compose.ui.geometry.Offset.Zero
            }
            var density = 1f
        }
    }
    revealOnScrollUp.density = LocalDensity.current.density

    Box(
        Modifier.fillMaxSize().background(c.bg)
            // touchAction: pan-y + >70px horizontal swipe between tabs
            .pointerInput(swipeDisabled, tab) {
                if (swipeDisabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var vertical = false
                    var fired = false
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        if (vertical || fired) continue
                        val dx = abs(ch.position.x - down.position.x) / density
                        val dy = abs(ch.position.y - down.position.y) / density
                        if (dy > dx && dy > 10) { vertical = true; continue }
                        if (dx > 70) {
                            val i = Tab.entries.indexOf(tab)
                            val left = ch.position.x < down.position.x
                            if (left && i < Tab.entries.size - 1) { fired = true; Haptics.heavy(); go(Tab.entries[i + 1]) }
                            else if (!left && i > 0) { fired = true; Haptics.heavy(); go(Tab.entries[i - 1]) }
                        }
                    }
                }
            }
            .windowInsetsPadding(WindowInsets.displayCutout.union(WindowInsets.navigationBars).only(WindowInsetsSides.Horizontal)),
    ) {
        // paddingTop: max(1rem, safe-top). The bottom is left open on purpose: content
        // scrolls under the transparent system nav bar and the floating pill, and
        // screens pad their scroll content by LocalBottomChrome instead.
        val d = LocalDensity.current
        val top = with(d) { WindowInsets.statusBars.union(WindowInsets.displayCutout).getTop(this).toDp() }
        val bottom = with(d) { WindowInsets.navigationBars.getBottom(this).toDp() }
        val covered = alertsOpen || overlayOpen
        val navVisible = !covered && !pillHidden
        val chrome = when {
            navVisible -> bottom + PillGap + PillHeight
            !covered -> bottom + HandleZone
            else -> maxOf(8.dp, bottom)
        }
        CompositionLocalProvider(LocalBottomChrome provides chrome, LocalOverlayOpen provides { open -> overlayOpen = open; nav.setSwipeDisabled(open) }) {
            Box(Modifier.fillMaxSize().hazeSource(haze).nestedScroll(revealOnScrollUp).padding(top = maxOf(16.dp, top))) {
                TabHost(tab, go) { t ->
                    when (t) {
                        Tab.Home -> MinimalDashboard(data, nav.openSettings, { id -> Tab.of(id)?.let(go) }, alertsOpen) {
                            alertsOpen = it; nav.setSwipeDisabled(it)
                        }
                        Tab.Attendance -> com.ratiod.portalprobe.ui.minimal.MinimalAttendance(data)
                        Tab.Marks -> com.ratiod.portalprobe.ui.minimal.MinimalMarks(data)
                        Tab.Timetable -> com.ratiod.portalprobe.ui.minimal.MinimalTimetable(data)
                        Tab.Calendar -> com.ratiod.portalprobe.ui.minimal.MinimalCalendar(data) { go(Tab.Timetable) }
                    }
                }
            }
        }

        AnimatedVisibility(
            navVisible,
            Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(tween(600, easing = Bezier)) { it } + fadeIn(tween(600, easing = Bezier)),
            exit = slideOutVertically(tween(600, easing = Bezier)) { it } + fadeOut(tween(600, easing = Bezier)),
        ) { NavPill(tab, go, bottom, haze, onHide = { pillHidden = true; Haptics.light() }) }

        // grab handle left behind when the pill is hidden: tap or swipe it up to restore
        AnimatedVisibility(
            pillHidden && !covered,
            Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(tween(300, 250)),
            exit = fadeOut(tween(150)),
        ) { PillHandle(bottom, showPill) }
    }
}

private val HandleZone = 28.dp

@Composable
private fun PillHandle(safeBottom: androidx.compose.ui.unit.Dp, onShow: () -> Unit) {
    val c = R8.colors
    Box(
        Modifier.padding(bottom = safeBottom).size(120.dp, HandleZone)
            .tap(onClick = onShow)
            .pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = { if (total < -16.dp.toPx()) onShow() },
                    onVerticalDrag = { ch: androidx.compose.ui.input.pointer.PointerInputChange, dy: Float -> ch.consume(); total += dy })
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(40.dp, 5.dp).clip(androidx.compose.foundation.shape.CircleShape).background(c.subtle.copy(alpha = c.subtle.alpha * 0.8f)))
    }
}

/** Space the bottom chrome (system nav bar + floating pill) covers; scroll content pads by it. */
val LocalBottomChrome = androidx.compose.runtime.compositionLocalOf { 0.dp }

/** A tab reports a full-screen overlay (sheet) so the shell hides the pill and stops tab swipes. */
val LocalOverlayOpen = androidx.compose.runtime.staticCompositionLocalOf<(Boolean) -> Unit> { {} }
private val PillHeight = 56.dp
private val PillGap = 12.dp

/**
 * Floating navigation pill (replaces the web's full-width bottom bar): same five
 * labels, translucent theme surface, hairline border, and an active capsule that
 * slides between tabs. Sits [PillGap] above the gesture/nav bar.
 */
@Composable
private fun NavPill(active: Tab, go: (Tab) -> Unit, safeBottom: androidx.compose.ui.unit.Dp, haze: HazeState, onHide: () -> Unit) {
    val c = R8.colors
    // drag down to dismiss: follows the finger (rubber-banded upward). Hides when the release
    // would carry it past 32dp (distance + velocity projection) or on a downward flick.
    // Every threshold is in dp so it feels the same at any density.
    val drag = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val dragMod = Modifier
        .offset { androidx.compose.ui.unit.IntOffset(0, drag.value.toInt()) }
        .pointerInput(Unit) {
            val tracker = androidx.compose.ui.input.pointer.util.VelocityTracker()
            var finger = 0f // finger travel in screen space (the node itself moves with the drag)
            detectVerticalDragGestures(
                onDragStart = { tracker.resetTracking(); finger = 0f },
                onDragEnd = {
                    val v = tracker.calculateVelocity().y // px/s
                    val projected = drag.value + v * 0.12f
                    if (projected > 32.dp.toPx() || v > 350.dp.toPx()) onHide()
                    else scope.launch { drag.animateTo(0f, com.ratiod.portalprobe.ui.common.framerSpring(30f, 400f)) }
                },
                onDragCancel = { scope.launch { drag.animateTo(0f) } },
                onVerticalDrag = { ch: androidx.compose.ui.input.pointer.PointerInputChange, dy: Float ->
                ch.consume()
                finger += dy
                tracker.addPosition(ch.uptimeMillis, androidx.compose.ui.geometry.Offset(0f, finger))
                val next = drag.value + dy
                scope.launch { drag.snapTo(if (next < 0f) next * 0.25f else next) }
            })
        }
    val shape = androidx.compose.foundation.shape.CircleShape
    // Glass: a smooth backdrop blur whose radius eases in from 0 at the rim (progressive),
    // under a uniform theme tint that gives a clean silhouette without any stroke.
    // API < 31 has no RenderEffect, so Haze falls back to a flat scrim there.
    val surface = com.ratiod.portalprobe.ui.theme.mix(c.text, 6f, c.bg)
    val style = remember(c.bg) {
        HazeBlurStyle {
            blurRadius(28.dp)
            backgroundColor(c.bg)
            noiseFactor(0.04f)
            progressive(HazeProgressive.Brush(com.ratiod.portalprobe.ui.common.FeatheredBrush(PillFeather)))
        }
    }
    Box(Modifier.padding(start = 20.dp, end = 20.dp, bottom = safeBottom + PillGap).then(dragMod).fillMaxWidth()) {
    Box(Modifier.matchParentSize().pillShadow(shape).clip(shape)
        .hazeBlur(HazeInput.Sources(haze), style)
        .background(surface.copy(alpha = 0.72f)))
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().padding(6.dp)) {
        val cell = maxWidth / Tab.entries.size
        val x by androidx.compose.animation.core.animateDpAsState(cell * Tab.entries.indexOf(active),
            com.ratiod.portalprobe.ui.common.framerSpring(30f, 400f), label = "pill")
        Box(Modifier.offset(x = x).size(cell, 44.dp).clip(shape).background(c.text10))
        Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
            Tab.entries.forEach { t ->
                val isActive = t == active
                val col by androidx.compose.animation.animateColorAsState(if (isActive) c.text else c.subtle, tween(300), label = "nav")
                Box(Modifier.weight(1f).fillMaxSize().clip(shape).tap { Haptics.light(); go(t) }, contentAlignment = Alignment.Center) {
                    Txt(t.label, 10f, col, weight = FontWeight.Bold, role = FontRole.Heading, tracking = 0.15f, case = Case.Upper, control = true)
                }
            }
        }
    }
    }
}

private val PillFeather = 4.dp

/** Grows the node by [by] on every side without affecting layout. */
private fun Modifier.outset(by: androidx.compose.ui.unit.Dp) = this.layout { m, c ->
    val e = by.roundToPx()
    val p = m.measure(androidx.compose.ui.unit.Constraints.fixed(c.maxWidth + 2 * e, c.maxHeight + 2 * e))
    layout(c.maxWidth, c.maxHeight) { p.place(-e, -e) }
}

/**
 * Progressive-blur intensity for the pill: a pill inset by [feather] and Gaussian-softened,
 * so intensity is ~0 at the rim and builds to full about [feather] inside it.
 */
private fun Modifier.pillShadow(shape: androidx.compose.ui.graphics.Shape) =
    this.shadow(10.dp, shape, ambientColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.08f), spotColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.08f))



@Composable
fun PlaceholderScreen(name: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Txt(name, 24f, R8.colors.muted, weight = FontWeight.Bold, role = FontRole.Heading)
        }
    }
}
