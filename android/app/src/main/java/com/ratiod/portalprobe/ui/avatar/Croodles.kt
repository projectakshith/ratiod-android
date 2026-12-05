package com.ratiod.portalprobe.ui.avatar

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import com.caverock.androidsvg.SVG
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.floor

/** Port of @dicebear/core 9.x prng.js — must stay bit-for-bit identical. */
internal class DicePrng(seed: String) {
    private var value: Int = hashSeed(seed.take(1024)).let { if (it == 0) 1 else it }

    fun next(): Int { value = xorshift(value); return value }

    fun integer(min: Int, max: Int): Int =
        floor((next().toDouble() - MIN) / (MAX - MIN) * (max + 1 - min) + min).toInt()

    fun bool(likelihood: Int = 50): Boolean = integer(1, 100) <= likelihood

    fun <T> pick(arr: List<T>, fallback: T? = null): T? {
        if (arr.isEmpty()) { next(); return fallback }
        return arr.getOrNull(integer(0, arr.size - 1)) ?: fallback
    }

    companion object {
        private const val MIN = -2147483648.0
        private const val MAX = 2147483647.0
        fun xorshift(v0: Int): Int {
            var v = v0
            v = v xor (v shl 13)
            v = v xor (v shr 17)
            v = v xor (v shl 5)
            return v
        }
        fun hashSeed(seed: String): Int {
            var hash = 0
            for (ch in seed) {
                hash = (hash shl 5) - hash + ch.code
                hash = xorshift(hash)
            }
            return hash
        }
    }
}

data class CroodlesPick(
    val face: String?, val nose: String?, val beard: String?, val mouth: String?,
    val top: String?, val mustache: String?, val eyes: String?,
    val topColor: String, val baseColor: String,
)

object Croodles {
    /** Same PRNG call order as createAvatar(croodles, { seed }). */
    fun pick(seed: String): CroodlesPick {
        val prng = DicePrng(seed.ifEmpty { "default" })
        val d = CroodlesData
        val face = prng.pick(d.faceDefault)
        val nose = prng.pick(d.noseDefault)
        val beard = prng.pick(d.beardDefault)
        val mouth = prng.pick(d.mouthDefault)
        val top = prng.pick(d.topDefault)
        val mustache = prng.pick(d.mustacheDefault)
        val eyes = prng.pick(d.eyesDefault)
        val hasBeard = prng.bool(d.beardProbability)
        val hasMustache = prng.bool(d.mustacheProbability)
        val topColor = prng.pick(d.topColorDefault, "transparent")!!
        val baseColor = prng.pick(d.baseColorDefault, "transparent")!!
        return CroodlesPick(face, nose, if (hasBeard) beard else null, mouth, top, if (hasMustache) mustache else null, eyes,
            if (topColor == "transparent") topColor else "#$topColor",
            if (baseColor == "transparent") baseColor else "#$baseColor")
    }

    fun svg(seed: String): String {
        val p = pick(seed)
        val d = CroodlesData
        val parts = mapOf(
            "nose" to (p.nose to d.nose), "beard" to (p.beard to d.beard), "mouth" to (p.mouth to d.mouth),
            "top" to (p.top to d.top), "mustache" to (p.mustache to d.mustache), "eyes" to (p.eyes to d.eyes),
        )
        fun fill(t: String): String = Regex("""\{\{([a-z.]+)\}\}""").replace(t) { m ->
            when (val k = m.groupValues[1]) {
                "color.top" -> p.topColor
                "color.base" -> p.baseColor
                else -> parts[k]?.let { (name, table) -> name?.let { table[it] }?.let(::fill) } ?: ""
            }
        }
        val body = p.face?.let { fill(d.face[it] ?: "") } ?: ""
        // clip: true (core default) → viewbox mask
        return "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 256 256\" fill=\"none\" shape-rendering=\"auto\">" +
            "<mask id=\"viewboxMask\"><rect width=\"256\" height=\"256\" rx=\"0\" ry=\"0\" x=\"0\" y=\"0\" fill=\"#fff\" /></mask>" +
            "<g mask=\"url(#viewboxMask)\">$body</g></svg>"
    }

    private val cache = object : android.util.LruCache<String, Bitmap>(8) {}

    fun render(seed: String, px: Int): Bitmap {
        val key = "$seed@$px"
        cache.get(key)?.let { return it }
        val svg = SVG.getFromString(svg(seed))
        svg.documentWidth = px.toFloat()
        svg.documentHeight = px.toFloat()
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        svg.renderToCanvas(AndroidCanvas(bmp))
        cache.put(key, bmp)
        return bmp
    }
}

/** <UserAvatar seed=… /> — the croodles SVG, rasterised at the exact pixel size. */
@Composable
fun UserAvatar(seed: String, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier) {
        val px = with(LocalDensity.current) { maxWidth.roundToPx() }.coerceAtLeast(1)
        val img by produceState<ImageBitmap?>(null, seed, px) {
            value = withContext(Dispatchers.Default) { Croodles.render(seed, px).asImageBitmap() }
        }
        img?.let { Image(it, null, contentScale = ContentScale.Fit, modifier = Modifier.matchParentSize()) }
    }
}
