package com.ratiod.portalprobe.ui.theme

import androidx.compose.ui.graphics.Color

/** Port of utils/theme/themeUtils.ts + the [data-theme] blocks in globals.css. */
enum class UiStyle { Minimalist, Brutalist }

enum class ColorTheme(val id: String) {
    El("el"), Asherah("asherah"), Baal("baal"), Shapash("shapash"), Yhwh("yhwh"),
    Lucifer("lucifer"), Gad("gad"), Gabriel("gabriel"), Mot("mot"), Default("default"),
    MinimalistDark("minimalist-dark"), Brutalist("brutalist"), Yam("yam"), Gojo("gojo"),
    Eren("eren"), Israel("israel");  // "steve" (Minecraft) was retired: parseTheme falls back to minimalist-dark

    companion object {
        fun fromId(id: String?): ColorTheme? = entries.firstOrNull { it.id == id }
    }
}

data class ThemeMeta(
    val id: ColorTheme,
    val name: String,
    val deity: String,
    val description: String,
    val isDark: Boolean,
    val swatches: List<Color>,
)

private fun hex(s: String): Color {
    val v = s.removePrefix("#")
    val full = if (v.length == 3) v.map { "$it$it" }.joinToString("") else v
    return Color(("FF$full").toLong(16))
}

val COLOR_THEMES: List<ThemeMeta> = listOf(
    ThemeMeta(ColorTheme.El, "El", "Egyptian", "Warm earthy browns & tans", false, listOf(hex("#F5E6D3"), hex("#8B7355"), hex("#C5A572"))),
    ThemeMeta(ColorTheme.Asherah, "Asherah", "Canaanite", "Soft pinks & forest greens", false, listOf(hex("#FFF9E6"), hex("#2E7D32"), hex("#FFB74D"))),
    ThemeMeta(ColorTheme.Baal, "Baal", "Storm God", "Dark stormy with gold", true, listOf(hex("#263238"), hex("#37474F"), hex("#D4AF37"))),
    ThemeMeta(ColorTheme.Shapash, "Shapash", "Sun Goddess", "Warm golden & amber", false, listOf(hex("#FFF9C4"), hex("#FFB300"), hex("#FFF176"))),
    ThemeMeta(ColorTheme.Yhwh, "Yhwh", "Abstract", "Pure minimal black & white", false, listOf(hex("#FFFFFF"), hex("#212121"), hex("#BDBDBD"))),
    ThemeMeta(ColorTheme.Lucifer, "Lucifer", "Light Bearer", "Abyss dark with blood red", true, listOf(hex("#0D0D0D"), hex("#1A1A1A"), hex("#FF4444"))),
    ThemeMeta(ColorTheme.Gad, "Gad", "Fortune God", "Deep charcoal & muted grays", true, listOf(hex("#1A1A1A"), hex("#2A2A2A"), hex("#6A6A6A"))),
    ThemeMeta(ColorTheme.Gabriel, "Gabriel", "Archangel", "Celestial blues & purples", false, listOf(hex("#EEF0FF"), hex("#5C6BC0"), hex("#7C4DFF"))),
    ThemeMeta(ColorTheme.Mot, "Mot", "Death God", "Deep teal darkness", true, listOf(hex("#1A1F2E"), hex("#607D8B"), hex("#80CBC4"))),
    ThemeMeta(ColorTheme.Default, "Default Light", "Classic Minimal", "Clean grayscale with green highlight", false, listOf(hex("#F7F7F7"), hex("#555555"), hex("#85a818"))),
    ThemeMeta(ColorTheme.MinimalistDark, "Default Dark", "Classic Minimal", "Pure black with green highlight", true, listOf(hex("#111111"), hex("#37474F"), hex("#85a818"))),
    ThemeMeta(ColorTheme.Brutalist, "Neon Brutalist", "Classic Brutal", "Deep black with neon yellow", true, listOf(hex("#050505"), hex("#3b82f6"), hex("#ceff1c"))),
    ThemeMeta(ColorTheme.Yam, "Yam", "River God", "Minimal white with stark lines", false, listOf(hex("#FFFFFF"), hex("#000000"), hex("#333333"))),
    ThemeMeta(ColorTheme.Gojo, "Gojo", "Six Eyes", "Deep void with electric teal", true, listOf(hex("#00001A"), hex("#000033"), hex("#00FFFF"))),
    ThemeMeta(ColorTheme.Eren, "Eren", "Founding Titan", "Earthy charcoal with blood red", true, listOf(hex("#1A1A1A"), hex("#4B3621"), hex("#8B0000"))),
    ThemeMeta(ColorTheme.Israel, "Israel", "The Coalition", "Jerusalem stone, tekhelet & gold", true, listOf(hex("#0A1428"), hex("#0038B8"), hex("#4DA3FF"))),
)

val DARK_COLOR_THEMES = setOf(
    ColorTheme.Baal, ColorTheme.Lucifer, ColorTheme.Gad, ColorTheme.Mot, ColorTheme.MinimalistDark,
    ColorTheme.Brutalist, ColorTheme.Gojo, ColorTheme.Eren, ColorTheme.Israel,
)

/** The six CSS variables each [data-theme] block defines. */
data class Palette(
    val primary: Color,
    val secondary: Color,
    val accent: Color,
    val bg: Color,
    val text: Color,
    val highlight: Color,
)

fun paletteFor(theme: ColorTheme): Palette = when (theme) {
    ColorTheme.El -> Palette(hex("#8B7355"), hex("#FF4D4D"), hex("#C5A572"), hex("#F5E6D3"), hex("#4A3B2A"), hex("#C5A572"))
    ColorTheme.Asherah -> Palette(hex("#2E7D32"), hex("#FF4D4D"), hex("#FFB74D"), hex("#FFF9E6"), hex("#1B5E20"), hex("#FFB74D"))
    ColorTheme.Baal -> Palette(hex("#37474F"), hex("#FF4D4D"), hex("#D4AF37"), hex("#263238"), hex("#ECEFF1"), hex("#D4AF37"))
    ColorTheme.Shapash -> Palette(hex("#FFB300"), hex("#FF4D4D"), hex("#FFF176"), hex("#FFF9C4"), hex("#BF360C"), hex("#FFF176"))
    ColorTheme.Yhwh -> Palette(hex("#212121"), hex("#FF4D4D"), hex("#BDBDBD"), hex("#FFFFFF"), hex("#000000"), hex("#BDBDBD"))
    ColorTheme.Lucifer -> Palette(hex("#FF4D4D"), hex("#FF4D4D"), hex("#FF4D4D"), hex("#000000"), hex("#FFFFFF"), hex("#FF4D4D"))
    ColorTheme.Gad -> Palette(hex("#2A2A2A"), hex("#FF4D4D"), hex("#6A6A6A"), hex("#1A1A1A"), hex("#AAAAAA"), hex("#6A6A6A"))
    ColorTheme.Gabriel -> Palette(hex("#5C6BC0"), hex("#FF4D4D"), hex("#C5CAE9"), hex("#EEF0FF"), hex("#1A237E"), hex("#7C4DFF"))
    ColorTheme.Mot -> Palette(hex("#607D8B"), hex("#FF4D4D"), hex("#80CBC4"), hex("#1A1F2E"), hex("#ECEFF1"), hex("#80CBC4"))
    ColorTheme.Default -> Palette(hex("#555555"), hex("#FF4D4D"), hex("#F97316"), hex("#F7F7F7"), hex("#111111"), hex("#85a818"))
    ColorTheme.MinimalistDark -> Palette(hex("#85a818"), hex("#FF4D4D"), hex("#8A2BE2"), hex("#111111"), hex("#FFFFFF"), hex("#85a818"))
    ColorTheme.Brutalist -> Palette(hex("#3b82f6"), hex("#ff003c"), hex("#ff003c"), hex("#050505"), hex("#fdfdfd"), hex("#ceff1c"))
    ColorTheme.Gojo -> Palette(hex("#8A2BE2"), hex("#FF4D4D"), hex("#00FFFF"), hex("#00001A"), hex("#FFFFFF"), hex("#00FFFF"))
    ColorTheme.Eren -> Palette(hex("#4B3621"), hex("#FF4D4D"), hex("#DAA520"), hex("#1A1A1A"), hex("#D2B48C"), hex("#8B0000"))
    ColorTheme.Israel -> Palette(hex("#0038B8"), hex("#FF4D4D"), hex("#4DA3FF"), hex("#0A1428"), hex("#EAF2FF"), hex("#4DA3FF"))
    // Yam has no [data-theme] block in globals.css, so it falls back to :root (= el).
    ColorTheme.Yam -> paletteFor(ColorTheme.El)
}

data class ParsedTheme(val uiStyle: UiStyle, val colorTheme: ColorTheme, val isDark: Boolean)

fun parseTheme(fullTheme: String): ParsedTheme {
    val parts = fullTheme.split("_")
    val ui = if (parts.firstOrNull() == "brutalist") UiStyle.Brutalist else UiStyle.Minimalist
    val color = ColorTheme.fromId(parts.drop(1).joinToString("_")) ?: ColorTheme.MinimalistDark
    return ParsedTheme(ui, color, color in DARK_COLOR_THEMES)
}

fun buildTheme(uiStyle: UiStyle, colorTheme: ColorTheme): String =
    "${if (uiStyle == UiStyle.Brutalist) "brutalist" else "minimalist"}_${colorTheme.id}"

fun migrateTheme(raw: String?): String {
    if (raw.isNullOrEmpty()) return "minimalist_minimalist-dark"
    if (raw == "brutalist") return "brutalist_brutalist"
    if (raw == "minimalist_dark") return "minimalist_minimalist-dark"
    if (raw == "minimalist_light") return "minimalist_default"
    if (raw.contains("_")) {
        val p = parseTheme(raw)
        return buildTheme(p.uiStyle, p.colorTheme)
    }
    return "minimalist_minimalist-dark"
}

fun getThemeDisplayName(fullTheme: String): String {
    val p = parseTheme(fullTheme)
    val meta = COLOR_THEMES.firstOrNull { it.id == p.colorTheme }
    val styleName = if (p.uiStyle == UiStyle.Brutalist) "Brutalist" else "Minimalist"
    return if (meta != null) "${meta.name} · $styleName" else styleName
}
