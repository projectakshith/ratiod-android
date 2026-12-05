package com.ratiod.portalprobe.ui.shared

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ratiod.portalprobe.data.AppState
import com.ratiod.portalprobe.data.bool
import com.ratiod.portalprobe.data.get
import com.ratiod.portalprobe.data.jsNum
import com.ratiod.portalprobe.data.str
import com.ratiod.portalprobe.logic.DataDiff
import com.ratiod.portalprobe.ui.common.Bezier
import com.ratiod.portalprobe.ui.common.Haptics
import com.ratiod.portalprobe.ui.common.backPreview
import com.ratiod.portalprobe.ui.common.blockTouches
import com.ratiod.portalprobe.ui.common.framerSpring
import com.ratiod.portalprobe.ui.common.pressTap
import com.ratiod.portalprobe.ui.common.rememberPredictiveBack
import com.ratiod.portalprobe.ui.common.rememberPulse
import com.ratiod.portalprobe.ui.common.rememberSpin
import com.ratiod.portalprobe.ui.common.tap
import com.ratiod.portalprobe.ui.icons.Lucide
import com.ratiod.portalprobe.ui.icons.LucideIcon
import com.ratiod.portalprobe.ui.theme.Case
import com.ratiod.portalprobe.ui.theme.FontRole
import com.ratiod.portalprobe.ui.theme.R8
import com.ratiod.portalprobe.ui.theme.Txt
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The app-wide overlays AppWrapper.tsx mounts over every page: status pills, the sync
 * "updates" sheet, the welcome card and the offline wifi popup. [haze] is a source wrapping
 * the whole app, for the backdrop-blur ones.
 */
@Composable
fun AppOverlays(haze: HazeState) {
    val offline by AppState.isOffline.collectAsState()
    ThemeFeatureModal(haze)
    PortalFeatureModal(haze)
    PortalLoginModal(haze)
    AnnouncementToast(haze)
    SyncStatusSheet(haze)
    WelcomeOverlay()
    StatusPills(haze, offline)
    WifiPopup(haze, offline)
}

/** backdrop-filter: blur(r) over the app, with no tint of its own. */
@Composable
private fun Modifier.backdrop(haze: HazeState, radius: Dp): Modifier {
    val style = remember(radius) { HazeBlurStyle { blurRadius(radius); backgroundColor(Color.Transparent); noiseFactor(0f) } }
    return this.hazeBlur(HazeInput.Sources(haze), style)
}

// ---------------------------------------------------------------- status pills

private enum class Pill { Offline, Backend, Syncing, Synced }

@Composable
private fun StatusPills(haze: HazeState, offline: Boolean) {
    val backendError by AppState.isBackendError.collectAsState()
    val backendMsg by AppState.backendErrorMsg.collectAsState()
    val updating by AppState.isUpdating.collectAsState()
    val checkingPortal by AppState.isCheckingPortal.collectAsState()
    val data by AppState.userData.collectAsState()
    val isPortal = data?.get("isPortal")?.bool == true

    var syncText by remember { mutableStateOf("syncing...") }
    var syncFailed by remember { mutableStateOf(false) }
    var syncingVisible by remember { mutableStateOf(false) }
    var showSuccess by remember { mutableStateOf(false) }
    var wasUpdating by remember { mutableStateOf(false) }

    LaunchedEffect(updating, backendError, offline) {
        if (updating) {
            wasUpdating = true
            syncingVisible = true; showSuccess = false; syncFailed = false
            syncText = "syncing..."
            delay(2500); syncText = "session expired"
            delay(1500); syncText = "re-authenticating..."
            delay(11000); syncFailed = true; syncText = "sync failed • check internet or try logging back in"
        } else if (wasUpdating) {
            wasUpdating = false
            syncingVisible = false
            if (!backendError && !offline) {
                showSuccess = true
                delay(2500)
                showSuccess = false
            }
        }
    }
    // the backend pill clears itself after 10s
    LaunchedEffect(backendError) {
        if (!backendError) return@LaunchedEffect
        delay(10000)
        AppState.isBackendError.value = false
        AppState.backendErrorMsg.value = null
    }

    val d = LocalDensity.current
    val safeTop = with(d) { WindowInsets.statusBars.union(WindowInsets.displayCutout).getTop(this).toDp() }
    val top = maxOf(16.dp, safeTop + 8.dp)
    val c = R8.colors

    // the web stacks these in one AnimatePresence; at most one is meant to show at a time
    PillSlot(offline, top) {
        PillBox(Color(0xFFFF4D4D), Color.White.copy(alpha = 0.2f)) {
            LucideIcon(Lucide.WifiOff, Color.White, size = 12.dp)
            PillText("Offline Mode", Color.White)
        }
    }
    PillSlot(backendError && !offline, top) {
        PillBox(c.secondary, Color.White.copy(alpha = 0.2f), gap = 12.dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                LucideIcon(Lucide.ServerCrash, Color.White, size = 12.dp)
                PillText(backendMsg ?: "Backend Servers Down", Color.White)
            }
            if (!isPortal) Txt(
                "try student portal", 9f, Color.White,
                Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.2f))
                    .tap { Haptics.light(); AppState.portalAuthOpen.value = true }
                    .padding(horizontal = 10.dp, vertical = 2.dp),
                weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.05f, case = Case.Upper,
            )
        }
    }
    PillSlot(syncingVisible && !offline, top) {
        val pillShape = CircleShape
        // bg-theme-surface/90 isn't a generated class: only the backdrop blur and the border show
        val bg = if (syncFailed) Color(0xFFFF4D4D) else Color.Transparent
        val border = if (syncFailed) Color.White.copy(alpha = 0.2f) else c.border
        val fg = if (syncFailed) Color.White else c.text
        Row(
            Modifier.shadow(10.dp, pillShape, ambientColor = Color.Black.copy(alpha = 0.1f), spotColor = Color.Black.copy(alpha = 0.1f))
                .clip(pillShape).backdrop(haze, 12.dp).background(bg).border(1.dp, border, pillShape)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            val spin = rememberSpin(running = !syncFailed)
            Box(Modifier.rotate(if (syncFailed) 0f else spin.value)) {
                LucideIcon(Lucide.RefreshCw, if (syncFailed) Color.White else c.highlight, size = 12.dp)
            }
            // the long "sync failed" line wraps; it must not squeeze the portal tag to zero width
            PillText(syncText, fg, modifier = Modifier.weight(1f, fill = false))
            AnimatedVisibility(
                checkingPortal,
                enter = fadeIn() + slideInHorizontally { -it / 4 },
                exit = fadeOut() + slideOutHorizontally { -it / 4 },
            ) {
                Row(Modifier.alpha(0.9f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    val pulse = rememberPulse()
                    Box(Modifier.size(4.dp).alpha(pulse).clip(CircleShape).background(c.highlight))
                    Txt("portal", 9f, c.highlight, role = FontRole.Mono, softWrap = false)
                }
            }
        }
    }
    PillSlot(showSuccess && !offline && !syncingVisible, top) {
        PillBox(c.emphasis, c.emphasis) {
            LucideIcon(Lucide.CheckCircle2, c.bg, size = 12.dp)
            PillText("synced", c.bg, FontWeight.Black)
        }
    }
}

@Composable
private fun PillSlot(visible: Boolean, top: Dp, content: @Composable () -> Unit) {
    // initial/exit { y: -20, opacity: 0 }: framer's default spring for y, tween for opacity
    val lift = with(LocalDensity.current) { 20.dp.roundToPx() }
    Box(Modifier.fillMaxWidth().padding(top = top, start = 16.dp, end = 16.dp), contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(
            visible,
            enter = fadeIn(tween(300)) + slideInVertically(framerSpring(25f, 500f)) { -lift },
            exit = fadeOut(tween(300)) + slideOutVertically(framerSpring(25f, 500f)) { -lift },
        ) { content() }
    }
}

@Composable
private fun PillBox(bg: Color, border: Color, gap: Dp = 8.dp, content: @Composable () -> Unit) {
    Row(
        Modifier.shadow(10.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.1f), spotColor = Color.Black.copy(alpha = 0.1f))
            .clip(CircleShape).background(bg).border(1.dp, border, CircleShape)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

@Composable
private fun PillText(text: String, color: Color, weight: FontWeight = FontWeight.Bold, modifier: Modifier = Modifier) =
    Txt(text, 10f, color, modifier, weight = weight, tracking = 0.1f, case = Case.Upper)

// ---------------------------------------------------------------- sync "updates" sheet

/** SyncStatusNotification.tsx: a full-screen sheet listing what changed in the last sync. */
@Composable
private fun SyncStatusSheet(haze: HazeState) {
    val diff by AppState.latestDiff.collectAsState()
    var visible by remember { mutableStateOf(false) }
    var shown by remember { mutableStateOf<DataDiff?>(null) }
    val scope = rememberCoroutineScope()
    val close: () -> Unit = {
        visible = false
        scope.launch { delay(600); AppState.latestDiff.value = null }
    }
    LaunchedEffect(diff) {
        val d = diff ?: return@LaunchedEffect
        shown = d
        visible = true
        delay(10000)
        visible = false
        delay(600)
        AppState.latestDiff.value = null
    }
    val back = rememberPredictiveBack(visible, close)
    val drag = remember { Animatable(0f) }
    LaunchedEffect(visible) { if (visible) drag.snapTo(0f) }

    AnimatedVisibility(
        visible,
        enter = slideInVertically(framerSpring(25f, 300f)) { it },
        exit = slideOutVertically(framerSpring(25f, 300f)) { it },
    ) {
        val c = R8.colors
        val d = shown ?: return@AnimatedVisibility
        val density = LocalDensity.current.density
        Box(
            Modifier.fillMaxSize()
                .backPreview(back)
                .graphicsLayer { translationY = drag.value }
                // bg-theme-bg/95 isn't generated: the sheet is just a heavy backdrop blur
                .backdrop(haze, 64.dp)
                .blockTouches()
                .pointerInput(Unit) {
                    // drag="y" with dragElastic .8; >120px or a fast flick closes
                    var vel = 0f
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (drag.value > 120f * density || vel > 600f * density) close()
                            else scope.launch { drag.animateTo(0f, framerSpring(25f, 300f)) }
                        },
                    ) { ch, dy ->
                        ch.consume()
                        vel = dy * 60f
                        scope.launch { drag.snapTo(drag.value + dy * 0.8f) }
                    }
                },
        ) {
            val top = with(LocalDensity.current) { WindowInsets.statusBars.getTop(this).toDp() }
            Column(Modifier.fillMaxSize().padding(top = top)) {
                Box(Modifier.padding(top = 16.dp).align(Alignment.CenterHorizontally).width(48.dp).height(6.dp).alpha(0.6f).clip(CircleShape).background(c.text))
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 32.dp, end = 32.dp, top = 40.dp, bottom = 128.dp),
                ) {
                    Txt("updates", 88f, c.text, Modifier.padding(bottom = 48.dp), weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, leading = 0.8f, case = Case.Lower)
                    Column(verticalArrangement = Arrangement.spacedBy(48.dp)) {
                        DiffSection("attendance") {
                            if (d.attendanceChanges.isEmpty()) EmptyLine("no shifts detected")
                            d.attendanceChanges.forEach { ch -> AttendanceChangeCard(ch) }
                        }
                        DiffSection("marks") {
                            if (d.newMarks.isEmpty()) EmptyLine("no new marks published")
                            d.newMarks.forEach { m -> NewMarkCard(m) }
                        }
                    }
                }
            }
            // the from-theme-bg gradient isn't generated either: the button floats bare
            val bottom = with(LocalDensity.current) { WindowInsets.navigationBars.getBottom(this).toDp() }
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(32.dp).padding(bottom = bottom)) {
                val shape = RoundedCornerShape(28.dp)
                Txt(
                    "dismiss", 14f, c.bg,
                    Modifier.fillMaxWidth().shadow(20.dp, shape).clip(shape).background(c.emphasis)
                        .pressTap(0.98f) { Haptics.light(); close() }.padding(vertical = 24.dp),
                    weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.4f, case = Case.Upper, align = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun DiffSection(label: String, content: @Composable () -> Unit) {
    val c = R8.colors
    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Txt(label, 11f, c.highlight, weight = FontWeight.Black, tracking = 0.3f, case = Case.Upper)
            Box(Modifier.weight(1f).height(1.5.dp).alpha(0.6f).clip(CircleShape).background(c.text))
        }
        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) { content() }
    }
}

@Composable
private fun EmptyLine(text: String) =
    Txt(text, 11f, R8.colors.text, Modifier.alpha(0.6f).padding(horizontal = 4.dp), weight = FontWeight.Bold, tracking = 0.1f, case = Case.Upper)

@Composable
private fun DiffCard(course: String, practical: Boolean, body: @Composable () -> Unit) {
    val c = R8.colors
    val shape = RoundedCornerShape(32.dp)
    Column(Modifier.fillMaxWidth().border(1.5.dp, c.text, shape).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Txt(course, 22f, c.text, Modifier.weight(1f), weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.025f, case = Case.Lower)
            Txt(
                if (practical) "practical" else "theory", 8f, c.text,
                Modifier.clip(CircleShape).background(c.text10).border(1.dp, c.text, CircleShape).padding(horizontal = 12.dp, vertical = 4.dp),
                weight = FontWeight.Black, tracking = 0.2f, case = Case.Upper,
            )
        }
        body()
    }
}

@Composable
private fun AttendanceChangeCard(ch: com.ratiod.portalprobe.logic.AttendanceChange) {
    val c = R8.colors
    val oldSafe = ch.oldPercent >= 75
    val newSafe = ch.newPercent >= 75
    val degraded = (oldSafe && !newSafe) ||
        (oldSafe && newSafe && ch.newMargin < ch.oldMargin) ||
        (!oldSafe && !newSafe && ch.newMargin > ch.oldMargin)
    DiffCard(ch.course, ch.isPractical) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(40.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.alpha(0.6f), horizontalAlignment = Alignment.CenterHorizontally) {
                Txt(ch.oldMargin.toString(), 36f, c.text, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f)
                Txt(if (oldSafe) "margin" else "recover", 9f, c.text, Modifier.padding(top = 4.dp), weight = FontWeight.Bold, tracking = 0.1f, case = Case.Upper)
            }
            LucideIcon(Lucide.ArrowRight, c.highlight, size = 24.dp)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Txt(ch.newMargin.toString(), 60f, if (degraded) c.secondary else c.highlight, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, leading = 1f)
                // text-theme-*/60 isn't generated: the label inherits the page text colour
                Txt(if (newSafe) "margin" else "recover", 10f, c.text, Modifier.padding(top = 4.dp), weight = FontWeight.Bold, tracking = 0.1f, case = Case.Upper)
            }
        }
    }
}

@Composable
private fun NewMarkCard(m: com.ratiod.portalprobe.logic.NewMark) {
    val c = R8.colors
    DiffCard(m.course, m.isPractical) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Txt(jsNum(m.score), 60f, c.text, Modifier.alignByBaseline(), weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, leading = 1f)
                Txt("/${jsNum(m.max)}", 24f, c.text, Modifier.alignByBaseline().alpha(0.6f), weight = FontWeight.Bold, tracking = -0.05f)
            }
            val shape = RoundedCornerShape(16.dp)
            Txt(
                "${m.test} published", 10f, c.bg,
                Modifier.shadow(15.dp, shape, ambientColor = c.highlight, spotColor = c.highlight).clip(shape).background(c.highlight).padding(horizontal = 16.dp, vertical = 8.dp),
                weight = FontWeight.Black, tracking = 0.2f, case = Case.Upper,
            )
        }
    }
}

// ---------------------------------------------------------------- welcome

@Composable
private fun WelcomeOverlay() {
    val show by AppState.showWelcome.collectAsState()
    val data by AppState.userData.collectAsState()
    LaunchedEffect(show) {
        if (!show) return@LaunchedEffect
        delay(2000)
        AppState.showWelcome.value = false
    }
    val c = R8.colors
    AnimatedVisibility(show, enter = fadeIn(tween(800, easing = Bezier)), exit = fadeOut(tween(800, easing = Bezier))) {
        Box(Modifier.fillMaxSize().background(c.bg).blockTouches().padding(horizontal = 32.dp), contentAlignment = Alignment.Center) {
            val a = remember { Animatable(0f) }
            LaunchedEffect(Unit) { delay(200); a.animateTo(1f, tween(500)) }
            Column(
                Modifier.graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 20f * density },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Txt("Welcome", 14f, c.muted, Modifier.padding(bottom = 8.dp), weight = FontWeight.Bold, tracking = 0.3f, case = Case.Upper)
                val name = data?.get("profile")?.get("name")?.str?.ifEmpty { null } ?: "Student"
                Txt(name, 36f, c.text, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, leading = 1f, case = Case.Lower, align = TextAlign.Center)
            }
        }
    }
}

// ---------------------------------------------------------------- offline wifi popup

@Composable
private fun WifiPopup(haze: HazeState, offline: Boolean) {
    var open by remember { mutableStateOf(false) }
    var prev by remember { mutableStateOf(offline) }
    LaunchedEffect(offline) {
        if (offline && !prev) open = true
        prev = offline
    }
    val close = { open = false }
    val back = rememberPredictiveBack(open, close)
    val c = R8.colors
    AnimatedVisibility(open, enter = fadeIn(), exit = fadeOut()) {
        Box(Modifier.fillMaxSize().backdrop(haze, 4.dp).background(Color.Black.copy(alpha = 0.6f)).tap(onClick = close))
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            open,
            enter = slideInVertically(framerSpring(25f, 250f)) { it } + fadeIn(),
            exit = slideOutVertically(framerSpring(25f, 250f)) { it } + fadeOut(),
        ) {
            val shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
            val uri = LocalUriHandler.current
            Column(
                Modifier.widthIn(max = 576.dp).fillMaxWidth().backPreview(back)
                    .shadow(24.dp, shape).clip(shape).background(c.bg).topBorder(c.border).blockTouches()
                    .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 48.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.padding(bottom = 24.dp).width(48.dp).height(6.dp).clip(CircleShape).background(c.text10))
                Txt("🛜", 48f, c.text, Modifier.padding(bottom = 16.dp), leading = 1f)
                Txt("offline. again.", 18f, c.text, Modifier.padding(bottom = 8.dp), weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.1f, case = Case.Upper)
                Txt(
                    "you're completely off the grid. if you're on srmist wifi, you probably forgot to log in (again). go feed the captive portal.",
                    12f, c.muted, Modifier.widthIn(max = 320.dp).padding(bottom = 24.dp), leading = 1.625f, case = Case.Lower, align = TextAlign.Center,
                )
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val btn = RoundedCornerShape(12.dp)
                    Txt(
                        "login to srm wifi", 11f, c.bg,
                        Modifier.fillMaxWidth().clip(btn).background(c.emphasis)
                            .pressTap(0.98f) { Haptics.light(); runCatching { uri.openUri("https://iac.srmist.edu.in/Connect/PortalMain") } }
                            .padding(vertical = 16.dp),
                        weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.2f, case = Case.Upper, align = TextAlign.Center,
                    )
                    Txt(
                        "whatever", 11f, c.text,
                        Modifier.fillMaxWidth().clip(btn).background(c.surface).border(1.dp, c.border, btn)
                            .pressTap(0.98f) { Haptics.light(); close() }
                            .padding(vertical = 16.dp),
                        weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.2f, case = Case.Upper, align = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/** border-t only. */
private fun Modifier.topBorder(color: Color): Modifier = this.drawWithContent {
    drawContent()
    drawLine(color, androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
}

