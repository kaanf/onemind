package com.onemind.core.designsystem.theme

import androidx.compose.ui.text.font.FontFamily
import kotlin.test.Test
import kotlin.test.assertEquals

class MaterialTypographyTest {
    @Test
    fun materialDefaultsKeepTheDesignFontsAndNumericFeatures() {
        // Different sentinels catch an accidental fallback or swapped UI/display family.
        val typography = oneMindTypography(inter = FontFamily.SansSerif, interTight = FontFamily.Serif).toMaterialTypography()
        val displayStyles =
            listOf(
                typography.displayLarge,
                typography.displayMedium,
                typography.displaySmall,
                typography.headlineLarge,
                typography.headlineMedium,
            )
        val uiStyles =
            listOf(
                typography.headlineSmall,
                typography.titleLarge,
                typography.titleMedium,
                typography.titleSmall,
                typography.bodyLarge,
                typography.bodyMedium,
                typography.bodySmall,
                typography.labelLarge,
                typography.labelMedium,
                typography.labelSmall,
            )
        displayStyles.forEach { assertEquals(FontFamily.Serif, it.fontFamily) }
        uiStyles.forEach { assertEquals(FontFamily.SansSerif, it.fontFamily) }
        (displayStyles + uiStyles).forEach { assertEquals(FONT_FEATURES, it.fontFeatureSettings) }
    }
}
