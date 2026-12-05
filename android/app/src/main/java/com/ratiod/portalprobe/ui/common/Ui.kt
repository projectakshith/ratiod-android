package com.ratiod.portalprobe.ui.common

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sqrt

/** utils/shared/haptics.ts — same vibration lengths/patterns as navigator.vibrate. */
object Haptics {
    private var vibrator: Vibrator? = null

    fun init(context: Context) {
        vibrator = if (Build.VERSION.SDK_INT >= 31) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION") context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
    }

    private fun vibe(ms: Long) = runCatching {
        val v = vibrator ?: return@runCatching
        if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        else @Suppress("DEPRECATION") v.vibrate(ms)
    }

    private fun pattern(vararg p: Long) = runCatching {
        val v = vibrator ?: return@runCatching
        // navigator.vibrate([on, off, on]) → waveform that starts vibrating immediately
        val timings = longArrayOf(0L) + p
        if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createWaveform(timings, -1))
        else @Suppress("DEPRECATION") v.vibrate(timings, -1)
    }

    private var view: java.lang.ref.WeakReference<android.view.View>? = null

    /** Native haptics go through the window's view so they use the device's tuned effects. */
    fun attach(v: android.view.View) { view = java.lang.ref.WeakReference(v) }

    /** performHapticFeedback respects the system touch-feedback setting; vibrator is the fallback. */
    private fun feedback(constant: Int, fallback: () -> Unit) {
        val v = view?.get()
        if (v == null || !v.performHapticFeedback(constant)) fallback()
    }

    private val HFC = android.view.HapticFeedbackConstants::class.java
    private fun c(name: String, minSdk: Int, default: Int): Int =
        if (Build.VERSION.SDK_INT >= minSdk) runCatching { HFC.getField(name).getInt(null) }.getOrDefault(default) else default

    fun selection() = feedback(c("SEGMENT_TICK", 34, android.view.HapticFeedbackConstants.CLOCK_TICK)) { vibe(8) }
    fun light() = feedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP) { vibe(10) }
    fun medium() = feedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY) { vibe(15) }
    fun heavy() = feedback(android.view.HapticFeedbackConstants.LONG_PRESS) { vibe(20) }
    fun success() = feedback(c("CONFIRM", 30, android.view.HapticFeedbackConstants.VIRTUAL_KEY)) { pattern(10, 30, 10) }
    fun warning() = pattern(30, 50, 30)
    fun error() = feedback(c("REJECT", 30, android.view.HapticFeedbackConstants.LONG_PRESS)) { pattern(50, 100, 50) }
    fun notification() = pattern(200, 100, 200)
}

/** framer-motion's house curve, used everywhere as BEZIER. */
val Bezier: Easing = CubicBezierEasing(0.34f, 0.15f, 0.16f, 0.96f)
/** CSS / framer "easeOut" and "easeInOut". */
val EaseOut: Easing = CubicBezierEasing(0f, 0f, 0.58f, 1f)
val EaseIn: Easing = CubicBezierEasing(0.42f, 0f, 1f, 1f)
val EaseInOut: Easing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)
/** framer-motion's default tween ease ([0.25, 0.1, 0.25, 1]). */
val FramerEase: Easing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)

/** framer-motion `type: "spring"` with damping/stiffness/mass → Compose spring. */
fun <T> framerSpring(damping: Float, stiffness: Float, mass: Float = 1f, visibilityThreshold: T? = null): androidx.compose.animation.core.SpringSpec<T> =
    spring(dampingRatio = damping / (2f * sqrt(stiffness * mass)), stiffness = stiffness / mass, visibilityThreshold = visibilityThreshold)

/** A plain <button>/<div onClick>: no ripple (the web had none). */
fun Modifier.tap(enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    clickable(remember { MutableInteractionSource() }, indication = null, enabled = enabled, onClick = onClick)
}

/** `active:scale-95` style press feedback plus a click handler. */
fun Modifier.pressTap(scale: Float = 0.95f, enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed && enabled) scale else 1f, tween(150, easing = FramerEase), label = "press")
    graphicsLayer { scaleX = s; scaleY = s }.clickable(src, indication = null, enabled = enabled, onClick = onClick)
}

/** Swallows taps so an overlay doesn't pass them through (onClick={e => e.stopPropagation()}). */
fun Modifier.blockTouches(): Modifier = pointerInput(Unit) { detectTapGestures { } }

/** border-dashed with an explicit dash pattern (CSS can't, but the web passed borderDasharray). */
fun Modifier.dashedBorder(width: Dp, color: Color, radius: Dp, dash: Dp, gap: Dp): Modifier = drawWithContent {
    drawContent()
    val w = width.toPx()
    val r = radius.toPx() - w / 2
    drawRoundRect(
        color = color,
        topLeft = Offset(w / 2, w / 2),
        size = Size(size.width - w, size.height - w),
        cornerRadius = CornerRadius(r, r),
        style = Stroke(width = w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash.toPx(), gap.toPx()))),
    )
}

/** True while a page is composed underneath a back gesture: entrances start settled. */
/** Tailwind preflight: `input::placeholder { color: gray-400 }` wherever no placeholder colour class applies. */
val PlaceholderGray = androidx.compose.ui.graphics.Color(0xFF9CA3AF)

val LocalSkipEntrance = androidx.compose.runtime.staticCompositionLocalOf { false }

/**
 * framer-motion variant entrance: opacity 0→1 and y [yFrom]→0 after [delayMs].
 * y and opacity can use different timings, like the dashboard's delayedItemVariants.
 */
fun Modifier.entrance(
    delayMs: Int = 0,
    yFrom: Float = -15f,
    yDurationMs: Int = 400,
    opacityDurationMs: Int = 300,
    yEasing: Easing = Bezier,
    opacityEasing: Easing = EaseOut,
    scaleFrom: Float = 1f,
    scaleDurationMs: Int = 300,
    xFrom: Float = 0f,
    key: Any? = Unit,
): Modifier = composed {
    // composed as a back-gesture preview: show the settled page, no entrance
    val skip = LocalSkipEntrance.current
    val y = remember(key) { Animatable(if (skip) 0f else yFrom) }
    val x = remember(key) { Animatable(if (skip) 0f else xFrom) }
    val a = remember(key) { Animatable(if (skip) 1f else 0f) }
    val sc = remember(key) { Animatable(if (skip) 1f else scaleFrom) }
    LaunchedEffect(key) {
        if (skip) return@LaunchedEffect
        delay(delayMs.toLong())
        launch { y.animateTo(0f, tween(yDurationMs, easing = yEasing)) }
        launch { x.animateTo(0f, tween(yDurationMs, easing = yEasing)) }
        launch { sc.animateTo(1f, tween(scaleDurationMs, easing = yEasing)) }
        a.animateTo(1f, tween(opacityDurationMs, easing = opacityEasing))
    }
    graphicsLayer {
        translationY = y.value * density
        translationX = x.value * density
        alpha = a.value
        scaleX = sc.value; scaleY = sc.value
    }
}

/** `animate-spin`: one turn per [periodMs]. Returns the angle in degrees. */
@Composable
fun rememberSpin(periodMs: Int = 1000, running: Boolean = true): State<Float> {
    // only compose the infinite transition while spinning: an idle one still ticks every frame
    if (!running) return remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val t = rememberInfiniteTransition(label = "spin")
    return t.animateFloat(0f, 360f, infiniteRepeatable(tween(periodMs, easing = LinearEasing)), label = "spin")
}

/** Tailwind `animate-pulse`: opacity 1 → .5 → 1 over 2s, cubic-bezier(.4,0,.6,1). */
@Composable
fun rememberPulse(running: Boolean = true): Float {
    if (!running) return 1f
    val t = rememberInfiniteTransition(label = "pulse")
    val a by t.animateFloat(1f, 0.5f, infiniteRepeatable(tween(1000, easing = CubicBezierEasing(0.4f, 0f, 0.6f, 1f)), RepeatMode.Reverse), label = "pulse")
    return a
}

/** Remote links (announcement files) open only as plain https URLs: no intent://, content://, file:// or custom schemes. */
fun isSafeHttpsUrl(url: String?): Boolean {
    val u = url?.trim()?.takeIf { it.isNotEmpty() } ?: return false
    return runCatching {
        val p = java.net.URI(u)
        p.scheme.equals("https", ignoreCase = true) && !p.host.isNullOrEmpty() && p.userInfo == null
    }.getOrDefault(false)
}
