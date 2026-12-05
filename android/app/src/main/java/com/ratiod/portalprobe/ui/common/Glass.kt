package com.ratiod.portalprobe.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.background
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ratiod.portalprobe.ui.theme.R8
import com.ratiod.portalprobe.ui.theme.mix
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur

/**
 * Alpha mask that is 0 at the shape's rim and full ~2×[feather] inside, so a progressive
 * blur eases in from the edge. [corner] null means a pill (radius = half the height).
 */
class FeatheredBrush(private val feather: Dp, private val corner: Dp? = null) : ShaderBrush() {
    private var cached: Pair<Size, android.graphics.Shader>? = null
    override fun createShader(size: Size): android.graphics.Shader {
        cached?.let { if (it.first == size) return it.second }
        val w = size.width.toInt().coerceAtLeast(1); val h = size.height.toInt().coerceAtLeast(1)
        val d = android.content.res.Resources.getSystem().displayMetrics.density
        val e = feather.value * d
        val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ALPHA_8)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            maskFilter = android.graphics.BlurMaskFilter(e * 0.8f, android.graphics.BlurMaskFilter.Blur.NORMAL)
        }
        val r = corner?.let { (it.value * d - e).coerceAtLeast(0f) } ?: ((h - 2 * e) / 2f)
        android.graphics.Canvas(bmp).drawRoundRect(android.graphics.RectF(e, e, w - e, h - e), r, r, paint)
        val sh = android.graphics.BitmapShader(bmp, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP)
        cached = size to sh
        return sh
    }
    override fun equals(other: Any?) = other is FeatheredBrush && other.feather == feather && other.corner == corner
    override fun hashCode() = feather.hashCode() * 31 + corner.hashCode()
}

/** The nav pill's glass: soft shadow, progressive backdrop blur, translucent theme tint, no stroke. */
@Composable
fun Modifier.glass(haze: HazeState, shape: Shape, corner: Dp? = null): Modifier {
    val c = R8.colors
    val style = remember(c.bg, corner) {
        HazeBlurStyle {
            blurRadius(28.dp)
            backgroundColor(c.bg)
            noiseFactor(0.04f)
            progressive(HazeProgressive.Brush(FeatheredBrush(4.dp, corner)))
        }
    }
    return this.shadow(10.dp, shape, ambientColor = Color.Black.copy(alpha = 0.08f), spotColor = Color.Black.copy(alpha = 0.08f))
        .clip(shape).hazeBlur(HazeInput.Sources(haze), style)
        .background(mix(c.text, 6f, c.bg).copy(alpha = 0.72f), shape)
}
