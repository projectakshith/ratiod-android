package com.ratiod.portalprobe.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.ratiod.portalprobe.R

/** The font families next/font loads in app/layout.tsx. */
object Fonts {
    val Afacad = FontFamily(
        Font(R.font.afacad_400, FontWeight.Normal),
        Font(R.font.afacad_500, FontWeight.Medium),
        Font(R.font.afacad_600, FontWeight.SemiBold),
        Font(R.font.afacad_700, FontWeight.Bold),
    )
    val Montserrat = FontFamily(
        Font(R.font.montserrat_300, FontWeight.Light),
        Font(R.font.montserrat_400, FontWeight.Normal),
        Font(R.font.montserrat_500, FontWeight.Medium),
        Font(R.font.montserrat_600, FontWeight.SemiBold),
        Font(R.font.montserrat_700, FontWeight.Bold),
        Font(R.font.montserrat_800, FontWeight.ExtraBold),
        Font(R.font.montserrat_900, FontWeight.Black),
    )
    val FrankRuhl = FontFamily(
        Font(R.font.frankruhl_300, FontWeight.Light),
        Font(R.font.frankruhl_400, FontWeight.Normal),
        Font(R.font.frankruhl_500, FontWeight.Medium),
        Font(R.font.frankruhl_600, FontWeight.SemiBold),
        Font(R.font.frankruhl_700, FontWeight.Bold),
        Font(R.font.frankruhl_800, FontWeight.ExtraBold),
        Font(R.font.frankruhl_900, FontWeight.Black),
    )
    val Akira = FontFamily(Font(R.font.akira))
    val Aonic = FontFamily(Font(R.font.aonic))
    val Urbanosta = FontFamily(Font(R.font.urbanosta))
    val Mono = FontFamily.Monospace
    val Sans = FontFamily.SansSerif
}

/**
 * Font roles used by the web components. The theme decides the concrete
 * family: israel swaps body/heading for Frank Ruhl.
 */
enum class FontRole { Body, Heading, Akira, Aonic, Urbanosta, Mono, Sans }
