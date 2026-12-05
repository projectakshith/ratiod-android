package com.ratiod.portalprobe.ui.brutal

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.ratiod.portalprobe.data.AppState
import com.ratiod.portalprobe.ui.LocalAppNav
import com.ratiod.portalprobe.ui.LocalBottomChrome
import com.ratiod.portalprobe.ui.LocalOverlayOpen
import com.ratiod.portalprobe.ui.Tab
import com.ratiod.portalprobe.ui.TabHost
import com.ratiod.portalprobe.ui.common.Haptics
import com.ratiod.portalprobe.ui.common.LocalSkipEntrance
import com.ratiod.portalprobe.ui.common.tap
import com.ratiod.portalprobe.ui.icons.Lucide
import com.ratiod.portalprobe.ui.icons.LucideIcon
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlin.math.abs

/** Brutalist palette: these screens hard-code their colours rather than following the theme. */
internal val Ink = Color(0xFF050505)
internal val Neon = Color(0xFFCEFF1C)
internal val Paper = Color(0xFFFDFDFD)
internal val Hot = Color(0xFFFF003C)
internal val Volt = Color(0xFF3233FF)

/** components/themes/brutalist/BrutalistTheme.tsx */
@Composable
fun BrutalistShell(tab: Tab, go: (Tab) -> Unit, swipeDisabled: Boolean) {
    val nav = LocalAppNav.current
    val data by AppState.userData.collectAsState()
    val haze = rememberHazeState()
    var overlayOpen by remember { mutableStateOf(false) }

    Box(
        Modifier.fillMaxSize().background(Color.Black)
            // touchAction: pan-y + a 70px horizontal swipe between tabs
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
            },
    ) {
        val d = LocalDensity.current
        val top = with(d) { WindowInsets.statusBars.union(WindowInsets.displayCutout).getTop(this).toDp() }
        val bottom = with(d) { WindowInsets.navigationBars.getBottom(this).toDp() }
        CompositionLocalProvider(
            LocalBottomChrome provides maxOf(8.dp, bottom) + 24.dp + 68.dp,
            LocalOverlayOpen provides { open -> overlayOpen = open; nav.setSwipeDisabled(open) },
        ) {
            // the page card: top max(1rem, safe-top), bottom max(.5rem, safe-bottom)
            Box(Modifier.fillMaxSize().padding(top = maxOf(16.dp, top), bottom = maxOf(8.dp, bottom)).hazeSource(haze)) {
                TabHost(tab, go) { t ->
                    PageFade(t) {
                        Box(Modifier.fillMaxSize().background(Ink)) {
                            when (t) {
                                Tab.Home -> BrutalDashboard(data, nav.openSettings) { go(Tab.Timetable) }
                                Tab.Attendance -> BrutalAttendance(data)
                                Tab.Marks -> BrutalMarks(data)
                                Tab.Timetable -> BrutalTimetable(data)
                                Tab.Calendar -> BrutalCalendar(data) { go(Tab.Timetable) }
                            }
                        }
                    }
                }
            }
        }
        if (!overlayOpen) BottomNav(tab, go, bottom, haze, Modifier.align(Alignment.BottomCenter))
    }
}

/** AnimatePresence: each route fades in over 300 ms. */
@Composable
private fun PageFade(key: Tab, content: @Composable () -> Unit) {
    val skip = LocalSkipEntrance.current
    val a = remember(key) { Animatable(if (skip) 1f else 0f) }
    LaunchedEffect(key) { if (!skip) a.animateTo(1f, tween(300)) }
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = a.value }) { content() }
}

private val NavTabs = listOf(
    Tab.Marks to Lucide.GraduationCap,
    Tab.Attendance to Lucide.CheckCircle,
    Tab.Home to Lucide.Home,
    Tab.Timetable to Lucide.LayoutGrid,
    Tab.Calendar to Lucide.Calendar,
)

/** BottomNav.tsx: a floating glass bar with a neon puck that springs to the active tab. */
@Composable
private fun BottomNav(active: Tab, go: (Tab) -> Unit, safeBottom: androidx.compose.ui.unit.Dp, haze: HazeState, modifier: Modifier) {
    val shape = RoundedCornerShape(32.dp)
    val style = remember { HazeBlurStyle { blurRadius(24.dp); backgroundColor(Color.Transparent); noiseFactor(0f) } }
    BoxWithConstraints(modifier.fillMaxWidth().padding(bottom = 24.dp + safeBottom), contentAlignment = Alignment.BottomCenter) {
        Box(
            Modifier.fillMaxWidth(0.9f).widthIn(max = 400.dp)
                .shadow(40.dp, shape, ambientColor = Color.Black.copy(alpha = 0.5f), spotColor = Color.Black.copy(alpha = 0.5f))
                .clip(shape)
                .hazeBlur(HazeInput.Sources(haze), style)
                .background(Ink.copy(alpha = 0.8f))
                .border(1.dp, Color.White.copy(alpha = 0.1f), shape)
                .padding(6.dp),
        ) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                // justify-between over five 56px buttons
                val gap = (maxWidth - 56.dp * 5) / 4
                val idx = NavTabs.indexOfFirst { it.first == active }.coerceAtLeast(0)
                val x by animateDpAsState((56.dp + gap) * idx, spring(dampingRatio = 35f / (2f * kotlin.math.sqrt(500f)), stiffness = 500f), label = "puck")
                Box(
                    Modifier.offset(x = x).size(56.dp)
                        .shadow(15.dp, CircleShape, ambientColor = Neon.copy(alpha = 0.2f), spotColor = Neon.copy(alpha = 0.2f))
                        .clip(CircleShape).background(Neon),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween) {
                    NavTabs.forEach { (t, icon) ->
                        val on = t == active
                        Box(Modifier.size(56.dp).clip(CircleShape).tap { go(t) }, contentAlignment = Alignment.Center) {
                            val tint by androidx.compose.animation.animateColorAsState(if (on) Ink else Color.White.copy(alpha = 0.4f), tween(300), label = "tint")
                            LucideIcon(icon, tint, size = 22.dp, strokeWidth = if (on) 2.5f else 2f)
                        }
                    }
                }
            }
        }
    }
}
