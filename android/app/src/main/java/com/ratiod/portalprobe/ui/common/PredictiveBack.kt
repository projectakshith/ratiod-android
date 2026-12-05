package com.ratiod.portalprobe.ui.common

import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** Live state of a system back gesture over an overlay: 0 = idle, 1 = fully dragged. */
class BackPreview internal constructor() {
    internal val anim = Animatable(0f)
    val progress: Float get() = anim.value
    var edgeLeft by mutableStateOf(true)
        internal set
}

/**
 * A plain OnBackPressedCallback on the activity's dispatcher, like the old Capacitor shell.
 * Compose's PredictiveBackHandler (NavigationEvent-backed in activity 1.13) only ever saw
 * the first couple of 0.0 events on ColorOS, so the preview never moved; this callback gets
 * the full handleOnBackProgressed stream. Callbacks added later win, so overlays composed
 * above a page take back first.
 */
@Composable
fun SystemBackHandler(
    enabled: Boolean,
    onStart: (BackEventCompat) -> Unit = {},
    onProgress: (BackEventCompat) -> Unit = {},
    onCancel: () -> Unit = {},
    onBack: () -> Unit,
) {
    val start by rememberUpdatedState(onStart)
    val prog by rememberUpdatedState(onProgress)
    val cancel by rememberUpdatedState(onCancel)
    val back by rememberUpdatedState(onBack)
    val cb = remember {
        object : OnBackPressedCallback(enabled) {
            override fun handleOnBackStarted(backEvent: BackEventCompat) = start(backEvent)
            override fun handleOnBackProgressed(backEvent: BackEventCompat) = prog(backEvent)
            override fun handleOnBackCancelled() = cancel()
            override fun handleOnBackPressed() = back()
        }
    }
    SideEffect { cb.isEnabled = enabled }
    val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val owner = LocalLifecycleOwner.current
    DisposableEffect(dispatcher, owner) {
        dispatcher?.addCallback(owner, cb)
        onDispose { cb.remove() }
    }
}

/**
 * Predictive back for an overlay: follows the gesture with [BackPreview.progress], calls
 * [onBack] on release, and springs back if cancelled. The preview transform stays applied
 * while the overlay's own exit animation runs, and resets the next time it opens.
 */
@Composable
fun rememberPredictiveBack(enabled: Boolean, onBack: () -> Unit): BackPreview {
    val s = remember { BackPreview() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(enabled) { if (enabled) s.anim.snapTo(0f) }
    SystemBackHandler(
        enabled,
        onStart = { e -> s.edgeLeft = e.swipeEdge == BackEventCompat.EDGE_LEFT },
        onProgress = { e -> scope.launch { s.anim.snapTo(e.progress) } },
        onCancel = { scope.launch { s.anim.animateTo(0f, tween(200)) } },
    ) {
        Haptics.light()
        // With no progress (a back tap, or ColorOS, which only streams it to apps it allows)
        // close straight away like Telegram does, rather than shrinking first and then exiting.
        onBack()
    }
    return s
}

/** The same shrink-and-shift the tab-to-home gesture uses, with corners rounding in. */
fun Modifier.backPreview(s: BackPreview): Modifier = this.graphicsLayer {
    val p = s.progress
    if (p > 0f) {
        val sc = 1f - 0.1f * p
        scaleX = sc; scaleY = sc
        translationX = (if (s.edgeLeft) 1 else -1) * size.width * 0.08f * p
        shape = RoundedCornerShape((32 * p).dp)
        clip = true
    }
}
