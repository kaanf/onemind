package com.onemind.core.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.onemind.core.designsystem.generated.resources.Res
import com.onemind.core.designsystem.generated.resources.inter_medium
import com.onemind.core.designsystem.generated.resources.inter_regular
import com.onemind.core.designsystem.generated.resources.inter_semibold
import com.onemind.core.designsystem.generated.resources.inter_tight_bold
import com.onemind.core.designsystem.generated.resources.inter_tight_medium
import com.onemind.core.designsystem.generated.resources.inter_tight_semibold
import org.jetbrains.compose.resources.Font

/** Tabular numerals everywhere (numbers align in rows and tiles) plus Inter's open digits. */
internal const val FONT_FEATURES = "tnum, cv11"

/**
 * Text styles from `docs/design/DESIGN_SYSTEM.md`. Inter for UI, Inter Tight for screen titles and
 * large figures. Vary the weight with `copy(fontWeight = …)` where the design does (e.g. active tab).
 */
@Immutable
data class OneMindTypography(
    /** Hero figure on Today (*48 320 Kč*). */
    val displayLarge: TextStyle,
    /** Hero figure on Sales, Discounts & losses. */
    val display: TextStyle,
    /** Figure in a detail card (*42 sold*). */
    val displaySmall: TextStyle,
    /** Screen title on a tab (*Today*). */
    val title: TextStyle,
    /** Figure in a stat tile (*18:40*, *3 940*). */
    val figure: TextStyle,
    /** Detail screen titles, card values. */
    val headline: TextStyle,
    /** Lead paragraphs and input text on sign-in (16). */
    val bodyLarge: TextStyle,
    /** Rows and single-line text. */
    val body: TextStyle,
    /** 15 with line height 1.5: paragraphs that wrap (sign-in supporting text, chat text). */
    val paragraph: TextStyle,
    /** Secondary rows, buttons in chips, date lines. */
    val bodySmall: TextStyle,
    /** 13 with line height 1.45: callouts and hints that wrap. */
    val note: TextStyle,
    /** Meta lines. */
    val caption: TextStyle,
    /** Section labels; pass UPPERCASE text (*PAID SO FAR*). */
    val overline: TextStyle,
    /** Tab bar labels; active tab uses SemiBold. */
    val tabLabel: TextStyle,
    /** Chart axis and value labels (bar values, heatmap hours). */
    val chartLabel: TextStyle,
    /** Field and group labels (*Work email*, *Code*). */
    val label: TextStyle,
    /** 14/500: row amounts (02a gross), the venue pill name (as 600). */
    val labelLarge: TextStyle,
    /** Button text (16 SemiBold). */
    val button: TextStyle,
    /** The *OneMind* wordmark next to the brand mark. */
    val brand: TextStyle,
)

@Composable
internal fun oneMindTypography(): OneMindTypography {
    val inter =
        FontFamily(
            Font(Res.font.inter_regular, FontWeight.Normal),
            Font(Res.font.inter_medium, FontWeight.Medium),
            Font(Res.font.inter_semibold, FontWeight.SemiBold),
        )
    val interTight =
        FontFamily(
            Font(Res.font.inter_tight_medium, FontWeight.Medium),
            Font(Res.font.inter_tight_semibold, FontWeight.SemiBold),
            Font(Res.font.inter_tight_bold, FontWeight.Bold),
        )
    return oneMindTypography(inter = inter, interTight = interTight)
}

internal fun oneMindTypography(
    inter: FontFamily,
    interTight: FontFamily,
): OneMindTypography {
    // The canvas leaves most text at the browser's `line-height: normal`, which for Inter and Inter Tight
    // is their own ascent + descent: 1.21 of the font size. Only figures and paragraphs set their own.
    val normal = NORMAL_LINE_HEIGHT

    fun style(
        family: FontFamily,
        size: Int,
        weight: FontWeight,
        lineHeight: Double? = null,
        letterSpacing: Double? = null,
    ) = TextStyle(
        fontFamily = family,
        fontSize = size.sp,
        fontWeight = weight,
        lineHeight = lineHeight?.em ?: TextStyle.Default.lineHeight,
        letterSpacing = letterSpacing?.em ?: TextStyle.Default.letterSpacing,
        fontFeatureSettings = FONT_FEATURES,
    )

    return OneMindTypography(
        displayLarge = style(interTight, 40, FontWeight.SemiBold, lineHeight = 1.0, letterSpacing = -0.03),
        display = style(interTight, 36, FontWeight.SemiBold, lineHeight = 1.05, letterSpacing = -0.03),
        displaySmall = style(interTight, 30, FontWeight.SemiBold, lineHeight = 1.0, letterSpacing = -0.02),
        title = style(interTight, 28, FontWeight.SemiBold, lineHeight = normal, letterSpacing = -0.02),
        figure = style(interTight, 22, FontWeight.SemiBold, lineHeight = normal),
        headline = style(inter, 17, FontWeight.SemiBold, lineHeight = normal),
        bodyLarge = style(inter, 16, FontWeight.Normal, lineHeight = 1.5),
        body = style(inter, 15, FontWeight.Normal, lineHeight = normal),
        paragraph = style(inter, 15, FontWeight.Normal, lineHeight = 1.5),
        bodySmall = style(inter, 13, FontWeight.Normal, lineHeight = normal),
        note = style(inter, 13, FontWeight.Normal, lineHeight = 1.45),
        caption = style(inter, 12, FontWeight.Normal, lineHeight = normal),
        overline = style(inter, 11, FontWeight.SemiBold, lineHeight = normal, letterSpacing = 0.08),
        tabLabel = style(inter, 11, FontWeight.Medium, lineHeight = 1.3),
        chartLabel = style(inter, 10, FontWeight.Normal, lineHeight = normal),
        label = style(inter, 13, FontWeight.Medium, lineHeight = normal),
        labelLarge = style(inter, 14, FontWeight.Medium, lineHeight = normal),
        button = style(inter, 16, FontWeight.SemiBold, lineHeight = normal),
        brand = style(interTight, 20, FontWeight.Bold, lineHeight = 1.2, letterSpacing = -0.02),
    )
}

/** CSS `line-height: normal` for Inter / Inter Tight: (ascender 1984 + descender 494) / 2048 units per em. */
private const val NORMAL_LINE_HEIGHT = 1.21
