package com.example.ui.theme

import android.os.Build
import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

/**
 * 5-Voice Material 3 Expressive Typography System:
 * 1. [PlayfairDisplayFamily] — Giant compressed italic editorial serif (ELENA / ELECTRIC SURGE)
 * 2. [SyneDisplayFamily] — Wide geometric & hollow-stroked display (ODETTE / Cardfolio Lime Rewards)
 * 3. [BigShouldersBlackFamily] & [BigShouldersThinFamily] — Ultra-tall weight-morphing numerals (Feeding times)
 * 4. [JetBrainsMonoFamily] — Precision 2-column technical metadata grids & timestamps
 * 5. [DmSansFamily] — Clean readable UI & body copy
 */

@OptIn(ExperimentalTextApi::class)
private fun variableFont(
    resId: Int,
    weight: FontWeight,
    variationWeight: Int,
    style: FontStyle = FontStyle.Normal,
): Font = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
    Font(
        resId = resId,
        weight = weight,
        style = style,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(variationWeight),
        ),
    )
} else {
    Font(resId = resId, weight = weight, style = style)
}

val PlayfairDisplayFamily = FontFamily(
    variableFont(R.font.playfair_display, FontWeight.Normal, 400, FontStyle.Normal),
    variableFont(R.font.playfair_display, FontWeight.Bold, 700, FontStyle.Normal),
    variableFont(R.font.playfair_display, FontWeight.Black, 900, FontStyle.Normal),
    variableFont(R.font.playfair_display, FontWeight.Bold, 700, FontStyle.Italic),
    variableFont(R.font.playfair_display, FontWeight.Black, 900, FontStyle.Italic),
)

val SyneDisplayFamily = FontFamily(
    variableFont(R.font.syne, FontWeight.Bold, 700),
    variableFont(R.font.syne, FontWeight.ExtraBold, 800),
)

val BigShouldersThinFamily = FontFamily(
    variableFont(R.font.big_shoulders_display, FontWeight.Thin, 200),
    variableFont(R.font.big_shoulders_display, FontWeight.ExtraLight, 250),
    variableFont(R.font.big_shoulders_display, FontWeight.Light, 300),
)

val BigShouldersBlackFamily = FontFamily(
    variableFont(R.font.big_shoulders_display, FontWeight.Bold, 700),
    variableFont(R.font.big_shoulders_display, FontWeight.ExtraBold, 800),
    variableFont(R.font.big_shoulders_display, FontWeight.Black, 900),
)

val JetBrainsMonoFamily = FontFamily(
    variableFont(R.font.jetbrains_mono, FontWeight.Normal, 400),
    variableFont(R.font.jetbrains_mono, FontWeight.Medium, 500),
    variableFont(R.font.jetbrains_mono, FontWeight.Bold, 700),
)

val DmSansFamily = FontFamily(
    variableFont(R.font.dm_sans, FontWeight.Normal, 400),
    variableFont(R.font.dm_sans, FontWeight.Medium, 500),
    variableFont(R.font.dm_sans, FontWeight.SemiBold, 600),
    variableFont(R.font.dm_sans, FontWeight.Bold, 700),
)

val LoopaTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = PlayfairDisplayFamily,
        fontWeight = FontWeight.Black,
        fontStyle = FontStyle.Italic,
        fontSize = 54.sp,
        lineHeight = 52.sp,
        letterSpacing = (-1.8).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = SyneDisplayFamily,
        fontWeight = FontWeight.ExtraBold,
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
        fontFamily = PlayfairDisplayFamily,
        fontWeight = FontWeight.Black,
        fontStyle = FontStyle.Italic,
        fontSize = 34.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.8).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = SyneDisplayFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 24.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.4).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = DmSansFamily,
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
        fontFamily = DmSansFamily,
        fontWeight = FontWeight.Bold,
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
        fontFamily = DmSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = DmSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.15.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.1.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = DmSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.3.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.4.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Medium,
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
        fontWeight = FontWeight.Medium,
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
        fontWeight = FontWeight.ExtraBold,
        fontSize = 24.sp,
        lineHeight = 25.sp,
        letterSpacing = 1.4.sp,
    )

    val EditorialSynopsis = TextStyle(
        fontFamily = PlayfairDisplayFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.1.sp,
    )
}
