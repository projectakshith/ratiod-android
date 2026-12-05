package com.ratiod.portalprobe.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.launch

/**
 * A `fixed inset-0` panel that slides up from y:100%, with framer-style
 * drag-to-dismiss (`drag="y"`, closes past [closeDistance]px or 500px/s) and
 * system back. Content scrolling hands over to the drag once it hits the top.
 */
@Composable
fun FullSheet(
    visible: Boolean,
    onClose: () -> Unit,
    background: Color,
    enterSpec: AnimationSpec<Float> = tween(400, easing = androidx.compose.animation.core.CubicBezierEasing(0.25f, 1f, 0.5f, 1f)),
    exitSpec: AnimationSpec<Float> = enterSpec,
    closeDistance: Float = 100f,
    elastic: Float = 0.8f,
    /** Enter sliding in from the right (exit still drops down), as UpdateHistory does. */
    enterFromRight: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var mounted by remember { mutableStateOf(visible) }
    val progress = remember { Animatable(if (visible) 0f else 1f) } // 1 = fully off-screen
    val drag = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density

    LaunchedEffect(visible) {
        if (visible) {
            mounted = true
            drag.snapTo(0f)
            progress.animateTo(0f, enterSpec)
        } else if (mounted) {
            progress.animateTo(1f, exitSpec)
            mounted = false
            drag.snapTo(0f)
        }
    }
    if (!mounted) return

    val back = rememberPredictiveBack(visible, onClose)

    fun settle(velocityPx: Float) {
        val dist = drag.value
        if (dist > closeDistance || velocityPx / density > 500f) {
            Haptics.medium()
            onClose()
        } else scope.launch { drag.animateTo(0f, framerSpring(30f, 400f)) }
    }

    val connection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || drag.value <= 0f || available.y >= 0f) return Offset.Zero
                val dy = maxOf(available.y / density, -drag.value)
                scope.launch { drag.snapTo(drag.value + dy) }
                return Offset(0f, dy * density)
            }
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
                scope.launch { drag.snapTo(drag.value + available.y / density * elastic) }
                return available
            }
            override suspend fun onPreFling(available: Velocity): Velocity {
                if (drag.value <= 0f) return Velocity.Zero
                settle(available.y)
                return available
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val h = constraints.maxHeight.toFloat()
        val w = constraints.maxWidth.toFloat()
        Box(
            modifier.fillMaxSize()
                .graphicsLayer {
                    if (enterFromRight && visible) { translationX = progress.value * w; translationY = drag.value * density }
                    else translationY = progress.value * h + drag.value * density
                }
                .backPreview(back)
                .background(background)
                .blockTouches()
                .nestedScroll(connection)
                .draggable(
                    rememberDraggableState { d -> scope.launch { drag.snapTo((drag.value + d / density * elastic).coerceAtLeast(0f)) } },
                    Orientation.Vertical,
                    onDragStopped = { v -> settle(v) },
                ),
        ) { content() }
    }
}
