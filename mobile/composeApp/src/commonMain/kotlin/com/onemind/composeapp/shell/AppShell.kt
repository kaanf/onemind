package com.onemind.composeapp.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.onemind.composeapp.generated.resources.Res
import com.onemind.composeapp.generated.resources.shell_account_description
import com.onemind.composeapp.generated.resources.shell_all_venues
import com.onemind.composeapp.generated.resources.shell_venue_description
import com.onemind.core.designsystem.components.LocalTopBarShell
import com.onemind.core.designsystem.components.TopBarAccount
import com.onemind.core.designsystem.components.TopBarShell
import com.onemind.core.designsystem.components.TopBarVenue
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * Gives every top bar inside [content] the selected venue and the account ([LocalTopBarShell]) and shows
 * the venue switcher sheet. Screens never pass the venue themselves.
 */
@Composable
fun AppShell(
    viewModel: AppShellViewModel = koinViewModel(),
    content: @Composable () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (state.venueSwitcherOpen) {
        VenueSwitcherSheet(
            options = state.venueOptions,
            onSelect = { viewModel.onAction(AppShellAction.SelectVenue(it)) },
            onDismiss = { viewModel.onAction(AppShellAction.DismissVenueSwitcher) },
        )
    }
    val venue =
        state.scopeName?.let { scope ->
            val name =
                when (scope) {
                    is ScopeName.Venue -> scope.name
                    ScopeName.AllVenues -> stringResource(Res.string.shell_all_venues)
                }
            TopBarVenue(
                name = name,
                switchDescription = stringResource(Res.string.shell_venue_description, name),
                // No open/closed status from the API yet: no dot rather than an invented one (rule 2).
                open = null,
                onSwitch = if (state.venueOptions.isNotEmpty()) ({ viewModel.onAction(AppShellAction.OpenVenueSwitcher) }) else null,
            )
        }
    val shell =
        TopBarShell(
            venue = venue,
            venueLoading = state.venueLoading,
            // The account screen is still awaiting design (P7): a label, not a button.
            account = TopBarAccount(initials = state.initials, contentDescription = stringResource(Res.string.shell_account_description)),
        )
    CompositionLocalProvider(LocalTopBarShell provides shell, content = content)
}
