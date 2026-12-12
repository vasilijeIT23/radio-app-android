package com.app.radioapp.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.app.radioapp.R

// The web app's two fonts. Licences: assets/licenses/OFL_*.txt
@OptIn(ExperimentalTextApi::class)
private fun grotesk(weight: Int) = Font(
    R.font.space_grotesk,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight))
)

val SpaceGrotesk = FontFamily(grotesk(400), grotesk(500), grotesk(600), grotesk(700))

val SpaceMono = FontFamily(
    Font(R.font.space_mono_regular, FontWeight.Normal),
    Font(R.font.space_mono_bold, FontWeight.Bold),
)

private val base = Typography()

val Typography = Typography(
    displayLarge   = base.displayLarge.copy(fontFamily = SpaceGrotesk),
    displayMedium  = base.displayMedium.copy(fontFamily = SpaceGrotesk),
    displaySmall   = base.displaySmall.copy(fontFamily = SpaceGrotesk),
    headlineLarge  = base.headlineLarge.copy(fontFamily = SpaceGrotesk),
    headlineMedium = base.headlineMedium.copy(fontFamily = SpaceGrotesk),
    headlineSmall  = base.headlineSmall.copy(fontFamily = SpaceGrotesk),
    titleLarge     = base.titleLarge.copy(fontFamily = SpaceGrotesk),
    titleMedium    = base.titleMedium.copy(fontFamily = SpaceGrotesk),
    titleSmall     = base.titleSmall.copy(fontFamily = SpaceGrotesk),
    bodyLarge      = base.bodyLarge.copy(fontFamily = SpaceGrotesk),
    bodyMedium     = base.bodyMedium.copy(fontFamily = SpaceGrotesk),
    bodySmall      = base.bodySmall.copy(fontFamily = SpaceGrotesk),
    labelLarge     = base.labelLarge.copy(fontFamily = SpaceGrotesk),
    labelMedium    = base.labelMedium.copy(fontFamily = SpaceGrotesk),
    labelSmall     = base.labelSmall.copy(fontFamily = SpaceGrotesk),
)
