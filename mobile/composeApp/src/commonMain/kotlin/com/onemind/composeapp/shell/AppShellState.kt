package com.onemind.composeapp.shell

import com.onemind.core.domain.venue.VenueScope

/**
 * What the top bars show about the app on every tab (canvas: App shell architecture): the selected scope,
 * the account initials, and the venue switcher.
 */
data class AppShellState(
    /** `null` while [venueLoading], or when the account has no venue. */
    val scopeName: ScopeName? = null,
    /** The venue list or the scope isn't known yet: the bar shows a skeleton pill. */
    val venueLoading: Boolean = true,
    /** From `GET /me`; `null` draws a person glyph (no invented initials, rule 2). */
    val initials: String? = null,
    val venueOptions: List<VenueOption> = emptyList(),
    val venueSwitcherOpen: Boolean = false,
)

data class VenueOption(
    val scope: VenueScope,
    val name: ScopeName,
    val selected: Boolean,
)

sealed interface ScopeName {
    data class Venue(
        val name: String,
    ) : ScopeName

    data object AllVenues : ScopeName
}

sealed interface AppShellAction {
    data object OpenVenueSwitcher : AppShellAction

    data object DismissVenueSwitcher : AppShellAction

    data class SelectVenue(
        val scope: VenueScope,
    ) : AppShellAction
}
