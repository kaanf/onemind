package com.onemind.core.domain.venue

import kotlinx.coroutines.flow.StateFlow

/**
 * Holds the selected [VenueScope]. `null` until a venue is chosen (after sign-in and the venue list
 * load). The app shell's interim venue switcher changes it for every dashboard. Selection lasts for the app
 * session; persistent selection and the final sheet design remain follow-ups (P7).
 */
interface VenueScopeRepository {
    val selected: StateFlow<VenueScope?>

    fun select(scope: VenueScope)

    /** Forgets the selection (sign-out). */
    fun clear()
}
