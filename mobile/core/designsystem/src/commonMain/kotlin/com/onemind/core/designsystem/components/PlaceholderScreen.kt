package com.onemind.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.onemind.core.designsystem.theme.OneMindTheme

/**
 * Stand-in for a tab whose screen is not built yet, or that has nothing to show (no venue): the tab's
 * [RootTopBar] and one line of text, no figures. Don't use it for empty data states (those need designs, P7).
 */
@Composable
fun PlaceholderScreen(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
) {
    val spacing = OneMindTheme.spacing
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(OneMindTheme.colors.background)
                .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        RootTopBar(title = title)
        Text(
            text = message,
            style = OneMindTheme.typography.body,
            color = OneMindTheme.colors.textSecondary,
            modifier = Modifier.padding(horizontal = spacing.screenHorizontal, vertical = spacing.rowGap),
        )
    }
}
