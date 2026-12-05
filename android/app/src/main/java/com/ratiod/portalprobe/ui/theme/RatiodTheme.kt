package com.ratiod.portalprobe.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontFamily

/** CSS color-mix(in srgb, a p%, b) for opaque/transparent inputs. */
fun mix(a: Color, pct: Float, b: Color): Color = lerp(b, a, pct / 100f)

/** color-mix(in srgb, c p%, transparent). */
fun Color.pct(p: Float): Color = copy(alpha = alpha * p / 100f)

@Immutable
data class RatiodColors(
    val primary: Color,
    val secondary: Color,
    val accent: Color,
    val bg: Color,
    val text: Color,
    val highlight: Color,
) {
    val warning = Color(0xFFFFB020)
    val emphasis get() = text
    val surface get() = mix(text, 6f, bg)
    val card get() = mix(text, 8f, bg)
    /** .bg-theme-surface-90 */
    val surface90 get() = mix(text, 10f, bg.pct(90f))
    val muted get() = text.pct(50f)
    val subtle get() = text.pct(30f)
    val faint get() = text.pct(20f)
    val border get() = text.pct(12f)
    val borderSubtle get() = text.pct(8f)
    val text5 get() = text.pct(5f)
    val text8 get() = text.pct(8f)
    val text10 get() = text.pct(10f)
    val text20 get() = text.pct(20f)
    val text70 get() = text.pct(70f)
    val bgAlpha get() = bg.pct(15f)
    val bg30 get() = bg.pct(30f)
    val bg60 get() = bg.pct(60f)
    val bg70 get() = bg.pct(70f)
    val bgBorder10 get() = bg.pct(10f)

    // status-* utilities
    val statusTextSafe get() = highlight
    val statusTextDanger get() = highlight
    val statusTextCooked get() = secondary
    val statusTextWarning get() = warning
    fun statusBg(c: Color) = c.pct(12f)
    fun statusBorder(c: Color) = c.pct(35f)
    fun statusBoxBg(c: Color) = mix(c, 18f, bg)

    companion object {
        fun from(p: Palette) = RatiodColors(p.primary, p.secondary, p.accent, p.bg, p.text, p.highlight)
    }
}

/** Global accents from :root in globals.css. */
object Accent {
    val green = Color(0xFF85A818)
    val greenLight = Color(0xFFF2FFDB)
    val greenDark = Color(0xFF4D6600)
    val red = Color(0xFFFF4D4D)
    val redLight = Color(0xFFFFEDED)
    val redDark = Color(0xFFCC0000)
    val orange = Color(0xFFF97316)
    val orangeLight = Color(0xFFFFF4E5)
    val orangeDark = Color(0xFFEA580C)
    val blue = Color(0xFF0EA5E9)
    val blueLight = Color(0xFFE0F2FE)
    val purple = Color(0xFF8B5CF6)
    val brutalBlue = Color(0xFF0C30FF)
    val neon = Color(0xFFCEFF1C)
}

@Immutable
data class RatiodTheme(
    val fullTheme: String,
    val uiStyle: UiStyle,
    val colorTheme: ColorTheme,
    val isDark: Boolean,
    val colors: RatiodColors,
) {
    val isIsrael get() = colorTheme == ColorTheme.Israel

    companion object {
        fun of(fullTheme: String): RatiodTheme {
            val p = parseTheme(fullTheme)
            return RatiodTheme(fullTheme, p.uiStyle, p.colorTheme, p.isDark, RatiodColors.from(paletteFor(p.colorTheme)))
        }

        /** A scoped palette, like a nested data-theme="gojo" wrapper. */
        fun scoped(base: RatiodTheme, colorTheme: ColorTheme): RatiodTheme =
            base.copy(colorTheme = colorTheme, colors = RatiodColors.from(paletteFor(colorTheme)), isDark = colorTheme in DARK_COLOR_THEMES)
    }
}

val LocalRatiodTheme = compositionLocalOf { RatiodTheme.of("minimalist_minimalist-dark") }

/**
 * True inside a subtree whose fonts should not follow the steve/israel
 * override (the login screen scopes its own gojo palette and display fonts).
 */
val LocalFontOverrideDisabled = staticCompositionLocalOf { false }

object R8 {
    val theme: RatiodTheme
        @Composable @ReadOnlyComposable get() = LocalRatiodTheme.current
    val colors: RatiodColors
        @Composable @ReadOnlyComposable get() = LocalRatiodTheme.current.colors
}

@Composable
fun ProvideRatiodTheme(theme: RatiodTheme, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalRatiodTheme provides theme, content = content)
}

/** Resolve a [FontRole] to a family, honoring the theme-level override. */
@Composable
@ReadOnlyComposable
fun resolveFamily(role: FontRole): FontFamily {
    val theme = LocalRatiodTheme.current
    val overrideOff = LocalFontOverrideDisabled.current
    if (!overrideOff) {
        if (theme.isIsrael) return Fonts.FrankRuhl
    }
    return when (role) {
        FontRole.Body -> Fonts.Afacad
        FontRole.Heading -> Fonts.Montserrat
        FontRole.Akira -> Fonts.Akira
        FontRole.Aonic -> Fonts.Aonic
        FontRole.Urbanosta -> Fonts.Urbanosta
        FontRole.Mono -> Fonts.Mono
        FontRole.Sans -> Fonts.Sans
    }
}
