package com.onemind.composeapp.shell

import com.onemind.core.domain.money.Currency
import com.onemind.core.domain.profile.Profile
import com.onemind.core.domain.profile.ProfileRepository
import com.onemind.core.domain.util.DataError
import com.onemind.core.domain.util.EmptyResult
import com.onemind.core.domain.util.Result
import com.onemind.core.domain.venue.Venue
import com.onemind.core.domain.venue.VenueList
import com.onemind.core.domain.venue.VenueRepository
import com.onemind.core.domain.venue.VenueScope
import com.onemind.core.domain.venue.VenueScopeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The venue and account behind every top bar, and the venue switcher that changes the scope for every tab. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppShellViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setMain() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun resetMain() = Dispatchers.resetMain()

    private class FakeVenueScope(
        initial: VenueScope?,
    ) : VenueScopeRepository {
        private val state = MutableStateFlow(initial)
        override val selected: StateFlow<VenueScope?> = state

        override fun select(scope: VenueScope) {
            state.value = scope
        }

        override fun clear() {
            state.value = null
        }
    }

    private class FakeVenues(
        initial: VenueList,
    ) : VenueRepository {
        val state = MutableStateFlow(initial)
        override val venues: StateFlow<VenueList> = state

        override suspend fun refresh(): EmptyResult<DataError> = Result.Success(Unit)
    }

    private class FakeProfile(
        initial: Profile? = null,
    ) : ProfileRepository {
        override val profile = MutableStateFlow(initial)

        override suspend fun refresh() = Unit
    }

    private val barA = Venue(VENUE_A, "Main bar", Currency.CZK, followed = true)
    private val barB = Venue(VENUE_B, "Garden", Currency.CZK, followed = false)
    private val bothVenues = VenueList.Loaded(listOf(barA, barB))

    /** A ViewModel whose state is collected for the whole test, as the shell collects it on screen. */
    private fun TestScope.viewModel(
        scope: VenueScopeRepository = FakeVenueScope(VenueScope.Venue(VENUE_A)),
        venues: VenueRepository = FakeVenues(bothVenues),
        profile: ProfileRepository = FakeProfile(),
    ): AppShellViewModel {
        val viewModel = AppShellViewModel(scope, venues, profile)
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }

    @Test
    fun theBarNamesTheScopeAndShowsTheInitials() =
        runTest(dispatcher) {
            val named = viewModel(profile = FakeProfile(Profile("Kaan Fırat"))).state.value
            assertEquals(ScopeName.Venue("Main bar"), named.scopeName)
            assertEquals("KF", named.initials)
            assertFalse(named.venueLoading)

            val all = viewModel(scope = FakeVenueScope(VenueScope.All), profile = FakeProfile(Profile(null))).state.value
            assertEquals(ScopeName.AllVenues, all.scopeName)
            // No name given: no invented initials.
            assertNull(all.initials)
        }

    @Test
    fun theVenueIsLoadingUntilTheListArrivesAndAbsentWithoutVenues() =
        runTest(dispatcher) {
            val venues = FakeVenues(VenueList.Loading)
            val viewModel = viewModel(scope = FakeVenueScope(null), venues = venues)
            assertTrue(viewModel.state.value.venueLoading)

            venues.state.value = VenueList.Loaded(emptyList())
            runCurrent()
            assertNull(viewModel.state.value.scopeName)
            assertFalse(viewModel.state.value.venueLoading)
        }

    @Test
    fun theSwitcherListsAccessibleVenuesIncludingUnfollowedAndSelectingOneChangesTheSharedScope() =
        runTest(dispatcher) {
            val scope = FakeVenueScope(VenueScope.All)
            val viewModel = viewModel(scope = scope)
            assertEquals(
                listOf(
                    VenueOption(VenueScope.All, ScopeName.AllVenues, true),
                    VenueOption(VenueScope.Venue(VENUE_A), ScopeName.Venue("Main bar"), false),
                    VenueOption(VenueScope.Venue(VENUE_B), ScopeName.Venue("Garden"), false),
                ),
                viewModel.state.value.venueOptions,
            )
            viewModel.onAction(AppShellAction.OpenVenueSwitcher)
            runCurrent()
            assertTrue(viewModel.state.value.venueSwitcherOpen)

            viewModel.onAction(AppShellAction.SelectVenue(VenueScope.Venue(VENUE_B)))
            runCurrent()
            val selected = viewModel.state.value
            assertFalse(selected.venueSwitcherOpen)
            assertEquals(ScopeName.Venue("Garden"), selected.scopeName)
            assertEquals(VenueScope.Venue(VENUE_B), scope.selected.value)
            assertTrue(selected.venueOptions.single { it.scope == VenueScope.Venue(VENUE_B) }.selected)
        }

    @Test
    fun dismissingTheSwitcherDoesNotChangeTheScope() =
        runTest(dispatcher) {
            val scope = FakeVenueScope(VenueScope.Venue(VENUE_A))
            val viewModel = viewModel(scope = scope)
            viewModel.onAction(AppShellAction.OpenVenueSwitcher)
            runCurrent()
            viewModel.onAction(AppShellAction.DismissVenueSwitcher)
            runCurrent()
            assertFalse(viewModel.state.value.venueSwitcherOpen)
            assertEquals(VenueScope.Venue(VENUE_A), scope.selected.value)
        }

    @Test
    fun selectingAVenueRemovedWhileTheSheetWasOpenIsIgnored() =
        runTest(dispatcher) {
            val scope = FakeVenueScope(VenueScope.Venue(VENUE_A))
            val venues = FakeVenues(bothVenues)
            val viewModel = viewModel(scope = scope, venues = venues)
            viewModel.onAction(AppShellAction.OpenVenueSwitcher)
            runCurrent()
            venues.state.value = VenueList.Loaded(listOf(barA))
            viewModel.onAction(AppShellAction.SelectVenue(VenueScope.Venue(VENUE_B)))
            runCurrent()
            assertEquals(
                listOf(VenueScope.Venue(VENUE_A)),
                viewModel.state.value.venueOptions
                    .map { it.scope },
            )
            assertEquals(VenueScope.Venue(VENUE_A), scope.selected.value)
        }

    @Test
    fun allVenuesRemainsMarkedWhenOnlyOneVenueIsLeft() =
        runTest(dispatcher) {
            val venues = FakeVenues(bothVenues)
            val viewModel = viewModel(scope = FakeVenueScope(VenueScope.All), venues = venues)
            viewModel.onAction(AppShellAction.OpenVenueSwitcher)
            runCurrent()
            venues.state.value = VenueList.Loaded(listOf(barA))
            runCurrent()
            assertTrue(
                viewModel.state.value.venueOptions
                    .single { it.scope == VenueScope.All }
                    .selected,
            )
            viewModel.onAction(AppShellAction.SelectVenue(VenueScope.All))
            runCurrent()
            assertFalse(viewModel.state.value.venueSwitcherOpen)
        }

    @Test
    fun aVenueListThatHasNotLoadedCannotOpenTheSwitcher() =
        runTest(dispatcher) {
            val viewModel = viewModel(venues = FakeVenues(VenueList.Loading))
            viewModel.onAction(AppShellAction.OpenVenueSwitcher)
            runCurrent()
            assertFalse(viewModel.state.value.venueSwitcherOpen)
        }

    private companion object {
        const val VENUE_A = "venue-a"
        const val VENUE_B = "venue-b"
    }
}
