package com.ratiod.portalprobe.ui.theme

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Tailwind's type scale. Sizes are CSS px; the app runs with fontScale = 1 so
 * 1 sp == 1 dp == 1 CSS px, matching the WebView the UI was designed in.
 * The second value is Tailwind's paired line-height in px.
 */
object Tw {
    const val xs = 12f; const val xsLh = 16f
    const val sm = 14f; const val smLh = 20f
    const val base = 16f; const val baseLh = 24f
    const val lg = 18f; const val lgLh = 28f
    const val xl = 20f; const val xlLh = 28f
    const val x2l = 24f; const val x2lLh = 32f
    const val x3l = 30f; const val x3lLh = 36f
    const val x4l = 36f; const val x4lLh = 40f
    const val x5l = 48f
    const val x6l = 60f
    const val x7l = 72f
    const val x8l = 96f
    const val x9l = 128f

    // tracking-* in em
    const val tighter = -0.05f
    const val tight = -0.025f
    const val normal = 0f
    const val wide = 0.025f
    const val wider = 0.05f
    const val widest = 0.1f

    // leading-* multipliers
    const val none = 1f
    const val leadTight = 1.25f
    const val snug = 1.375f
    const val leadNormal = 1.5f
    const val relaxed = 1.625f
    const val loose = 2f
}

enum class Case { None, Upper, Lower, Capitalize }

/**
 * Text that renders like a styled <span>. [leading] is a multiplier of the
 * font size; [leadingPx] an absolute CSS line-height. When neither is given
 * the preflight default (1.5) applies.
 */
@Composable
fun Txt(
    text: String,
    size: Float,
    color: Color,
    modifier: Modifier = Modifier,
    weight: FontWeight = FontWeight.Normal,
    role: FontRole = FontRole.Body,
    tracking: Float = 0f,
    leading: Float? = null,
    leadingPx: Float? = null,
    case: Case = Case.None,
    italic: Boolean = false,
    align: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    decoration: TextDecoration? = null,
    control: Boolean = false,
    inlineStyle: Boolean = false,
) {
    val style = rememberTxtStyle(size, color, weight, role, tracking, leading, leadingPx, italic, align, decoration, control, inlineStyle)
    val theme = LocalRatiodTheme.current
    val shown = applyCase(text, case)
    val lines = remember { IntArray(1) }
    BasicText(shown, modifier.cssLineBox(style, maxLines, softWrap, lines), style, onTextLayout = { lines[0] = it.lineCount }, maxLines = maxLines, overflow = overflow, softWrap = softWrap)
}

@Composable
fun Txt(
    text: AnnotatedString,
    size: Float,
    color: Color,
    modifier: Modifier = Modifier,
    weight: FontWeight = FontWeight.Normal,
    role: FontRole = FontRole.Body,
    tracking: Float = 0f,
    leading: Float? = null,
    leadingPx: Float? = null,
    italic: Boolean = false,
    align: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
) {
    val style = rememberTxtStyle(size, color, weight, role, tracking, leading, leadingPx, italic, align, null, false, false)
    val lines = remember { IntArray(1) }
    BasicText(text, modifier.cssLineBox(style, maxLines, softWrap, lines), style, onTextLayout = { lines[0] = it.lineCount }, maxLines = maxLines, overflow = overflow, softWrap = softWrap)
}

/**
 * Single-line text (maxLines = 1 or no wrapping) goes through Android's
 * BoringLayout, which ignores line-height, so it comes out at the font's natural
 * height. Give it the CSS line box instead: report exactly line-height and centre
 * the glyphs in it (CSS half-leading). Multi-line text already honours lineHeight.
 */
private fun Modifier.cssLineBox(style: TextStyle, maxLines: Int, softWrap: Boolean, lines: IntArray): Modifier {
    val alwaysSingle = maxLines == 1 || !softWrap
    val lh = style.lineHeight
    return this.layout { m, c ->
        val p = m.measure(c.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity))
        val target = lh.roundToPx().coerceAtLeast(0)
        // wrapping text that laid out as one line takes the same boring path, but only the
        // negative-leading case (line-height under the font's height) comes out wrong there
        if (!alwaysSingle && !(lines[0] == 1 && p.height > target)) {
            return@layout layout(p.width, p.height.coerceIn(c.minHeight, c.maxHeight)) { p.place(0, 0) }
        }
        val h = target.coerceIn(c.minHeight, c.maxHeight)
        layout(p.width, h) { p.place(0, (h - p.height) / 2) }
    }
}

fun applyCase(text: String, case: Case): String = when (case) {
    Case.None -> text
    Case.Upper -> text.uppercase()
    Case.Lower -> text.lowercase()
    Case.Capitalize -> text.split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.uppercaseChar() } }
}

@Composable
fun rememberTxtStyle(
    size: Float,
    color: Color,
    weight: FontWeight = FontWeight.Normal,
    role: FontRole = FontRole.Body,
    tracking: Float = 0f,
    leading: Float? = null,
    leadingPx: Float? = null,
    italic: Boolean = false,
    align: TextAlign? = null,
    decoration: TextDecoration? = null,
    control: Boolean = false,
    inlineStyle: Boolean = false,
): TextStyle {
    val family = resolveFamily(role)
    val effTracking = tracking
    val lh = when {
        leadingPx != null -> leadingPx
        leading != null -> size * leading
        else -> size * 1.5f
    }
    return TextStyle(
        color = color,
        fontSize = size.sp,
        fontWeight = weight,
        fontFamily = family,
        fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
        letterSpacing = effTracking.em,
        lineHeight = lh.sp,
        textAlign = align ?: TextAlign.Unspecified,
        textDecoration = decoration,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    )
}
