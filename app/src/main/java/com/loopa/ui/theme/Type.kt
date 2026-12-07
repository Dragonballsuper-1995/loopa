package com.loopa.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.loopa.app.R

/**
 * Unified Loopa Material 3 Expressive Typography System:
 * 1. [InstrumentSerifFamily] — Editorial italic & regular display serif (Spotlight / Detail wordmarks & synopsis)
 * 2. [SyneDisplayFamily] — Wide geometric bold display (Headers & section titles)
 * 3. [BigShouldersBlackFamily] & [BigShouldersThinFamily] — Tall weight-morphing numerals (Metrics & stickers)
 * 4. [JetBrainsMonoFamily] — Precision technical metadata labels, counts & timestamps
 * 5. [PlusJakartaSansFamily] — Clean readable geometric UI & body copy
 */

val InstrumentSerifFamily = FontFamily(
    Font(R.font.instrument_serif_regular, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.instrument_serif_regular, FontWeight.Medium, FontStyle.Normal),
    Font(R.font.instrument_serif_regular, FontWeight.SemiBold, FontStyle.Normal),
    Font(R.font.instrument_serif_regular, FontWeight.Bold, FontStyle.Normal),
    Font(R.font.instrument_serif_regular, FontWeight.Black, FontStyle.Normal),
    Font(R.font.instrument_serif_italic, FontWeight.Normal, FontStyle.Italic),
    Font(R.font.instrument_serif_italic, FontWeight.Bold, FontStyle.Italic),
    Font(R.font.instrument_serif_italic, FontWeight.Black, FontStyle.Italic),
)

val SyneDisplayFamily = FontFamily(
    Font(R.font.syne_bold, FontWeight.Normal),
    Font(R.font.syne_bold, FontWeight.Medium),
    Font(R.font.syne_bold, FontWeight.SemiBold),
    Font(R.font.syne_bold, FontWeight.Bold),
    Font(R.font.syne_extrabold, FontWeight.ExtraBold),
)

val PlusJakartaSansFamily = FontFamily(
    Font(R.font.plus_jakarta_sans_regular, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_medium, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_semibold, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold),
)

val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
    Font(R.font.jetbrains_mono_regular, FontWeight.Medium),
    Font(R.font.jetbrains_mono_regular, FontWeight.Bold),
)

val BigShouldersThinFamily = FontFamily(
    Font(R.font.big_shoulders_display, FontWeight.Thin),
    Font(R.font.big_shoulders_display, FontWeight.ExtraLight),
    Font(R.font.big_shoulders_display, FontWeight.Light),
)

val BigShouldersBlackFamily = FontFamily(
    Font(R.font.big_shoulders_display, FontWeight.Bold),
    Font(R.font.big_shoulders_display, FontWeight.ExtraBold),
    Font(R.font.big_shoulders_display, FontWeight.Black),
)

// Compatibility aliases preserving existing token references across components and tests
val PlayfairDisplayFamily: FontFamily = InstrumentSerifFamily
val DmSansFamily: FontFamily = PlusJakartaSansFamily
val SyneFamily: FontFamily = SyneDisplayFamily

val LoopaTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = InstrumentSerifFamily,
        fontWeight = FontWeight.Black,
        fontStyle = FontStyle.Italic,
        fontSize = 54.sp,
        lineHeight = 52.sp,
        letterSpacing = (-1.4).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = SyneDisplayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.8).sp,
    ),
    displaySmall = TextStyle(
        fontFamily = BigShouldersBlackFamily,
        fontWeight = FontWeight.Black,
        fontSize = 44.sp,
        lineHeight = 44.sp,
        letterSpacing = 0.2.sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = InstrumentSerifFamily,
        fontWeight = FontWeight.Black,
        fontStyle = FontStyle.Italic,
        fontSize = 34.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.6).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = SyneDisplayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.4).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = SyneDisplayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.15.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.1.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.4.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.5.sp,
    ),
)

object LoopaExpressiveText {
    val TallNumeralBold = TextStyle(
        fontFamily = BigShouldersBlackFamily,
        fontWeight = FontWeight.Black,
        fontSize = 54.sp,
        lineHeight = 52.sp,
        letterSpacing = 0.5.sp,
        fontFeatureSettings = "tnum",
    )

    val TallNumeralThin = TextStyle(
        fontFamily = BigShouldersThinFamily,
        fontWeight = FontWeight.Thin,
        fontSize = 54.sp,
        lineHeight = 52.sp,
        letterSpacing = 0.5.sp,
        fontFeatureSettings = "tnum",
    )

    val MonoMetaLabel = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.3.sp,
    )

    val MonoMetaValue = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum",
    )

    val WideCobaltTitle = TextStyle(
        fontFamily = SyneDisplayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 25.sp,
        letterSpacing = 1.4.sp,
    )

    val EditorialSynopsis = TextStyle(
        fontFamily = InstrumentSerifFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 18.sp,
        lineHeight = 25.sp,
        letterSpacing = 0.1.sp,
    )
}
