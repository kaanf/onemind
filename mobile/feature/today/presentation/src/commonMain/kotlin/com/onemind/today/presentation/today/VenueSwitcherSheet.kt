package com.onemind.today.presentation.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.onemind.core.designsystem.components.OutlineButton
import com.onemind.core.designsystem.theme.OneMindTheme
import com.onemind.core.domain.venue.VenueScope
import com.onemind.today.presentation.generated.resources.Res
import com.onemind.today.presentation.generated.resources.today_all_venues
import com.onemind.today.presentation.generated.resources.today_switcher_close
import com.onemind.today.presentation.generated.resources.today_switcher_hint
import com.onemind.today.presentation.generated.resources.today_switcher_title
import org.jetbrains.compose.resources.stringResource

/** P7 interim sheet: existing tokens and controls, isolated until the final canvas design exists. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VenueSwitcherSheet(
    options: List<VenueOption>,
    onSelect: (VenueScope) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = OneMindTheme.colors
    val spacing = OneMindTheme.spacing
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.rowGap),
            modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.screenHorizontal).padding(bottom = spacing.cardPadding),
        ) {
            Text(
                text = stringResource(Res.string.today_switcher_title),
                style = OneMindTheme.typography.headline,
                modifier = Modifier.semantics { heading() },
            )
            if (options.any { it.scope == VenueScope.All }) {
                Text(
                    text = stringResource(Res.string.today_switcher_hint),
                    style = OneMindTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
            LazyColumn(modifier = Modifier.weight(1f, fill = false).selectableGroup()) {
                items(options, key = { option ->
                    when (val scope = option.scope) {
                        VenueScope.All -> "all"
                        is VenueScope.Venue -> "venue:${scope.venueId}"
                    }
                }) { option ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.rowGap),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = spacing.listRowHeight)
                                .selectable(selected = option.selected, role = Role.RadioButton, onClick = { onSelect(option.scope) })
                                .padding(vertical = spacing.tileGap),
                    ) {
                        RadioButton(
                            selected = option.selected,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = colors.accent, unselectedColor = colors.textSecondary),
                        )
                        Text(
                            text =
                                when (val name = option.name) {
                                    ScopeName.AllVenues -> stringResource(Res.string.today_all_venues)
                                    is ScopeName.Venue -> name.name
                                },
                            style = OneMindTheme.typography.body,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            OutlineButton(text = stringResource(Res.string.today_switcher_close), onClick = onDismiss)
        }
    }
}
