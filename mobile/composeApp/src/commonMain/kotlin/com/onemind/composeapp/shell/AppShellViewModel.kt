package com.onemind.composeapp.shell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.onemind.core.domain.profile.ProfileRepository
import com.onemind.core.domain.venue.VenueList
import com.onemind.core.domain.venue.VenueRepository
import com.onemind.core.domain.venue.VenueScope
import com.onemind.core.domain.venue.VenueScopeRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/**
 * The app shell's state behind every top bar: the selected scope's name, the account initials and the
 * venue switcher (P7 interim sheet). Selecting a venue changes [VenueScopeRepository] for every tab.
 */
class AppShellViewModel(
    private val venueScope: VenueScopeRepository,
    private val venueRepository: VenueRepository,
    profileRepository: ProfileRepository,
) : ViewModel() {
    private val venueSwitcherOpen = MutableStateFlow(false)

    val state: StateFlow<AppShellState> =
        combine(venueScope.selected, venueRepository.venues, profileRepository.profile, venueSwitcherOpen) { scope, list, profile, open ->
            val venues = (list as? VenueList.Loaded)?.venues.orEmpty()
            val options =
                buildList {
                    if (venues.size > 1 || (venues.isNotEmpty() && scope == VenueScope.All)) {
                        add(VenueOption(VenueScope.All, ScopeName.AllVenues, scope == VenueScope.All))
                    }
                    venues.forEach { venue ->
                        val optionScope = VenueScope.Venue(venue.id)
                        add(VenueOption(optionScope, ScopeName.Venue(venue.name), scope == optionScope))
                    }
                }
            val scopeName = scope?.let { scopeName(it, list) }
            AppShellState(
                scopeName = scopeName,
                // Loaded without venues (or failed): nothing to show, not loading.
                venueLoading = scopeName == null && (list == VenueList.Loading || venues.isNotEmpty()),
                initials = profile?.initials,
                venueOptions = options,
                venueSwitcherOpen = open && options.isNotEmpty(),
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), AppShellState())

    fun onAction(action: AppShellAction) {
        when (action) {
            AppShellAction.OpenVenueSwitcher -> {
                if (state.value.venueOptions.isNotEmpty()) venueSwitcherOpen.value = true
            }

            AppShellAction.DismissVenueSwitcher -> {
                venueSwitcherOpen.value = false
            }

            is AppShellAction.SelectVenue -> {
                // Validate against the current accessible list, not the list when the sheet opened.
                val venues = (venueRepository.venues.value as? VenueList.Loaded)?.venues.orEmpty()
                val valid =
                    when (val scope = action.scope) {
                        VenueScope.All -> venues.isNotEmpty()
                        is VenueScope.Venue -> venues.any { it.id == scope.venueId }
                    }
                if (valid) {
                    venueScope.select(action.scope)
                    venueSwitcherOpen.value = false
                }
            }
        }
    }
}

private fun scopeName(
    scope: VenueScope,
    list: VenueList,
): ScopeName? =
    when (scope) {
        VenueScope.All -> ScopeName.AllVenues
        is VenueScope.Venue -> (list as? VenueList.Loaded)?.venues?.firstOrNull { it.id == scope.venueId }?.let { ScopeName.Venue(it.name) }
    }

private const val STOP_TIMEOUT_MILLIS = 5_000L
