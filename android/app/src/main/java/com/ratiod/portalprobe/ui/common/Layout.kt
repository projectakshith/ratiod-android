package com.ratiod.portalprobe.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.pow

/** CSS negative margins (mb-[-4px], -mt-1 …): shrink the reported size without clipping. */
fun Modifier.margin(top: Dp = 0.dp, bottom: Dp = 0.dp, start: Dp = 0.dp, end: Dp = 0.dp): Modifier = layout { m, c ->
    val p = m.measure(c)
    val t = top.roundToPx(); val b = bottom.roundToPx(); val s = start.roundToPx(); val e = end.roundToPx()
    val w = (p.width + s + e).coerceAtLeast(0)
    val h = (p.height + t + b).coerceAtLeast(0)
    layout(w, h) { p.place(s, t) }
}

/** A rounded hairline divider: `flex-1 h-[1.5px] rounded-full`. */
@Composable
fun Rule(color: Color, thickness: Dp = 1.5.dp, modifier: Modifier = Modifier.fillMaxWidth()) {
    Box(modifier.height(thickness).background(color, androidx.compose.foundation.shape.RoundedCornerShape(50)))
}

/** CSS viewport width in px (min-[380px]: breakpoints). */
@Composable
fun viewportWidth(): Int = LocalConfiguration.current.screenWidthDp

/**
 * hooks/usePullToRefresh.ts as a nested-scroll connection: the pull only starts
 * while the list is at the top, follows diff^0.8 and triggers past 80px.
 */
class PullToRefresh(private val onRefresh: () -> Unit, private val scope: kotlinx.coroutines.CoroutineScope, private val density: Float) {
    private var raw = 0f
    var pullY by mutableFloatStateOf(0f); private set
    var isRefreshing by mutableStateOf(false); private set
    var enabled = true
    private val settle = Animatable(0f)

    val connection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (source != NestedScrollSource.UserInput || raw <= 0f || available.y >= 0f || isRefreshing) return Offset.Zero
            // dragging back up while pulled: shrink the pull first
            val dy = available.y / density
            val used = maxOf(dy, -raw)
            raw += used
            pullY = raw.coerceAtLeast(0f).pow(0.8f)
            return Offset(0f, used * density)
        }

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (!enabled || source != NestedScrollSource.UserInput || available.y <= 0f || isRefreshing) return Offset.Zero
            raw += available.y / density
            pullY = raw.pow(0.8f)
            return available
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
            if (raw <= 0f) return Velocity.Zero
            release()
            return available
        }
    }

    fun release() {
        if (isRefreshing) return
        if (pullY > 80f) {
            isRefreshing = true
            pullY = 80f
            Haptics.heavy()
            scope.launch {
                delay(400)
                onRefresh()
                animateBack()
                isRefreshing = false
            }
        } else scope.launch { animateBack() }
        raw = 0f
    }

    private suspend fun animateBack() {
        settle.snapTo(pullY)
        settle.animateTo(0f, tween(300, easing = FramerEase)) { pullY = value }
        raw = 0f
    }
}

@Composable
fun rememberPullToRefresh(onRefresh: () -> Unit): PullToRefresh {
    val scope = rememberCoroutineScope()
    val d = androidx.compose.ui.platform.LocalDensity.current.density
    return remember { PullToRefresh(onRefresh, scope, d) }
}

/**
 * The web used `max(<design value>, env(safe-area-inset-*) + gap)`. Natively we
 * know the real system bars and cutouts, so pad by whichever is larger: the
 * designed spacing, or the inset plus a small breathing gap.
 */
@Composable
fun Modifier.safePadding(top: Dp = 0.dp, bottom: Dp = 0.dp, gap: Dp = 8.dp, horizontalCutout: Boolean = true): Modifier {
    val d = androidx.compose.ui.platform.LocalDensity.current
    val dir = androidx.compose.ui.platform.LocalLayoutDirection.current
    val bars = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val t = with(d) { bars.getTop(this).toDp() }
    val b = with(d) { bars.getBottom(this).toDp() }
    val l = if (horizontalCutout) with(d) { bars.getLeft(this, dir).toDp() } else 0.dp
    val r = if (horizontalCutout) with(d) { bars.getRight(this, dir).toDp() } else 0.dp
    return this.padding(
        top = if (top > 0.dp) maxOf(top, t + gap) else 0.dp,
        bottom = if (bottom > 0.dp) maxOf(bottom, b + gap) else 0.dp,
        start = l, end = r,
    )
}
