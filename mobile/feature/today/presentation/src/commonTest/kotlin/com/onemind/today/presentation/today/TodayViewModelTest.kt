package com.onemind.today.presentation.today

import app.cash.turbine.Event
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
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
import com.onemind.core.presentation.util.CachedFallbackDelay
import com.onemind.core.presentation.util.UiText
import com.onemind.today.domain.CachedToday
import com.onemind.today.domain.TodayErrorCodes
import com.onemind.today.domain.TodayRepository
import com.onemind.today.domain.TodaySummary
import com.onemind.today.presentation.TodayFixtures
import com.onemind.today.presentation.TodayFixtures.VENUE_A
import com.onemind.today.presentation.TodayFixtures.VENUE_B
import com.onemind.today.presentation.generated.resources.Res
import com.onemind.today.presentation.generated.resources.today_error_venues_differ
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModelTest {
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
        var refreshes = 0
        var onRefresh: () -> VenueList = { state.value }

        override suspend fun refresh(): EmptyResult<DataError> {
            refreshes++
            state.value = onRefresh()
            return Result.Success(Unit)
        }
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

    private class FakeRepository : TodayRepository {
        val calls = mutableListOf<List<String>>()
        val results = ArrayDeque<Result<TodaySummary, DataError>>()
        var fallback: Result<TodaySummary, DataError> = Result.Success(TodayFixtures.ready)

        var cached: CachedToday? = null
        val cachedByVenues = mutableMapOf<List<String>, CachedToday>()
        var answerDelay: Duration = Duration.ZERO

        override suspend fun getToday(venueIds: List<String>): Result<TodaySummary, DataError> {
            calls += venueIds
            delay(answerDelay)
            return results.removeFirstOrNull() ?: fallback
        }

        override suspend fun cachedToday(venueIds: List<String>) = cachedByVenues[venueIds] ?: cached
    }

    /** Virtual time from 21:40:00 Prague on the fixture's Friday. */
    private fun TestScope.clock() =
        object : Clock {
            override fun now() = Instant.parse("2026-11-06T20:40:00Z") + testScheduler.currentTime.milliseconds
        }

    private fun TestScope.viewModel(
        repository: TodayRepository,
        scope: VenueScope? = VenueScope.Venue(VENUE_A),
        venues: VenueRepository = FakeVenues(bothVenues),
        profile: ProfileRepository = FakeProfile(),
        pollInterval: TodayPollInterval = TodayPollInterval.Default,
        venueScope: VenueScopeRepository = FakeVenueScope(scope),
    ) = TodayViewModel(repository, venueScope, venues, profile, clock(), pollInterval)

    @Test
    fun theSwitcherListsAccessibleVenuesIncludingUnfollowedAndSelectingOneReloadsItsFigures() =
        runTest(dispatcher) {
            val repository = FakeRepository()
            val scope = FakeVenueScope(VenueScope.All)
            val viewModel = viewModel(repository, venueScope = scope)
            viewModel.state.test {
                runCurrent()
                assertEquals(
                    listOf(
                        VenueOption(VenueScope.All, ScopeName.AllVenues, true),
                        VenueOption(VenueScope.Venue(VENUE_A), ScopeName.Venue("Main bar"), false),
                        VenueOption(VenueScope.Venue(VENUE_B), ScopeName.Venue("Garden"), false),
                    ),
                    expectMostRecentItem().header.venueOptions,
                )
                viewModel.onAction(TodayAction.OpenVenueSwitcher)
                runCurrent()
                assertTrue(expectMostRecentItem().venueSwitcherOpen)
                assertEquals(listOf(listOf(VENUE_A)), repository.calls)

                viewModel.onAction(TodayAction.SelectVenue(VenueScope.Venue(VENUE_B)))
                runCurrent()
                val selected = expectMostRecentItem()
                assertEquals(false, selected.venueSwitcherOpen)
                assertEquals(ScopeName.Venue("Garden"), selected.header.scopeName)
                assertEquals(VenueScope.Venue(VENUE_B), scope.selected.value)
                assertEquals(listOf(listOf(VENUE_A), listOf(VENUE_B)), repository.calls)
                assertTrue(
                    selected.header.venueOptions
                        .single { it.scope == VenueScope.Venue(VENUE_B) }
                        .selected,
                )

                viewModel.onAction(TodayAction.OpenVenueSwitcher)
                runCurrent()
                viewModel.onAction(TodayAction.SelectVenue(VenueScope.All))
                runCurrent()
                assertEquals(ScopeName.AllVenues, expectMostRecentItem().header.scopeName)
                assertEquals(listOf(VENUE_A), repository.calls.last())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun dismissingTheSwitcherDoesNotChangeScopeOrReload() =
        runTest(dispatcher) {
            val repository = FakeRepository()
            val scope = FakeVenueScope(VenueScope.Venue(VENUE_A))
            val viewModel = viewModel(repository, venueScope = scope)
            viewModel.state.test {
                runCurrent()
                expectMostRecentItem()
                viewModel.onAction(TodayAction.OpenVenueSwitcher)
                runCurrent()
                assertTrue(expectMostRecentItem().venueSwitcherOpen)
                viewModel.onAction(TodayAction.DismissVenueSwitcher)
                runCurrent()
                assertEquals(false, expectMostRecentItem().venueSwitcherOpen)
                assertEquals(VenueScope.Venue(VENUE_A), scope.selected.value)
                assertEquals(1, repository.calls.size)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun selectingAVenueRemovedWhileTheSheetWasOpenIsIgnored() =
        runTest(dispatcher) {
            val repository = FakeRepository()
            val scope = FakeVenueScope(VenueScope.Venue(VENUE_A))
            val venues = FakeVenues(bothVenues)
            val viewModel = viewModel(repository, venueScope = scope, venues = venues)
            viewModel.state.test {
                runCurrent()
                expectMostRecentItem()
                viewModel.onAction(TodayAction.OpenVenueSwitcher)
                runCurrent()
                expectMostRecentItem()
                venues.state.value = VenueList.Loaded(listOf(barA))
                viewModel.onAction(TodayAction.SelectVenue(VenueScope.Venue(VENUE_B)))
                runCurrent()
                assertEquals(listOf(VenueScope.Venue(VENUE_A)), expectMostRecentItem().header.venueOptions.map { it.scope })
                assertEquals(VenueScope.Venue(VENUE_A), scope.selected.value)
                assertEquals(listOf(listOf(VENUE_A)), repository.calls)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun anAggregateErrorStillLetsTheOwnerChooseOneVenue() =
        runTest(dispatcher) {
            val repository = FakeRepository()
            repository.results += Result.Failure(DataError.Api(422, TodayErrorCodes.CURRENCIES_DIFFER, "Different currencies"))
            val viewModel = viewModel(repository, scope = VenueScope.All)
            viewModel.state.test {
                runCurrent()
                assertIs<TodayContent.Failed>(expectMostRecentItem().content)
                viewModel.onAction(TodayAction.OpenVenueSwitcher)
                runCurrent()
                assertTrue(expectMostRecentItem().venueSwitcherOpen)
                viewModel.onAction(TodayAction.SelectVenue(VenueScope.Venue(VENUE_B)))
                runCurrent()
                assertIs<TodayContent.Ready>(expectMostRecentItem().content)
                assertEquals(listOf(VENUE_B), repository.calls.last())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun allVenuesRemainsMarkedWhenOnlyOneVenueIsLeft() =
        runTest(dispatcher) {
            val venues = FakeVenues(bothVenues)
            val viewModel = viewModel(FakeRepository(), scope = VenueScope.All, venues = venues)
            viewModel.state.test {
                runCurrent()
                expectMostRecentItem()
                viewModel.onAction(TodayAction.OpenVenueSwitcher)
                runCurrent()
                expectMostRecentItem()
                venues.state.value = VenueList.Loaded(listOf(barA))
                runCurrent()
                assertTrue(
                    expectMostRecentItem()
                        .header.venueOptions
                        .single { it.scope == VenueScope.All }
                        .selected,
                )
                viewModel.onAction(TodayAction.SelectVenue(VenueScope.All))
                runCurrent()
                assertEquals(false, expectMostRecentItem().venueSwitcherOpen)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun aVenueListThatHasNotLoadedCannotOpenTheSwitcher() =
        runTest(dispatcher) {
            val viewModel = viewModel(FakeRepository(), venues = FakeVenues(VenueList.Loading))
            viewModel.state.test {
                runCurrent()
                expectMostRecentItem()
                viewModel.onAction(TodayAction.OpenVenueSwitcher)
                runCurrent()
                assertEquals(false, viewModel.state.value.venueSwitcherOpen)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun anAccountWithoutVenuesHasNothingToLoad() =
        runTest(dispatcher) {
            val repository = FakeRepository()

            viewModel(repository, scope = null, venues = FakeVenues(VenueList.Loaded(emptyList()))).state.test {
                assertEquals(TodayContent.Loading, awaitItem().content)
                assertEquals(TodayContent.NoVenue, awaitItem().content)
            }
            assertTrue(repository.calls.isEmpty())
        }

    @Test
    fun itWaitsForTheVenueListBeforeLoading() =
        runTest(dispatcher) {
            val repository = FakeRepository()
            val venues = FakeVenues(VenueList.Loading)

            viewModel(repository, venues = venues).state.test {
                assertEquals(TodayContent.Loading, awaitItem().content)
                runCurrent()
                assertTrue(repository.calls.isEmpty())

                venues.state.value = bothVenues
                assertIs<TodayContent.Ready>(awaitNonLoading().content)
                cancelAndIgnoreRemainingEvents()
            }
            assertEquals(listOf(listOf(VENUE_A)), repository.calls)
        }

    @Test
    fun allVenuesLoadsTheFollowedVenues() =
        runTest(dispatcher) {
            val repository = FakeRepository()

            viewModel(repository, scope = VenueScope.All).state.test {
                assertIs<TodayContent.Ready>(awaitNonLoading().content)
                cancelAndIgnoreRemainingEvents()
            }
            assertEquals(listOf(listOf(VENUE_A)), repository.calls)
        }

    @Test
    fun aFailedVenueListShowsTheErrorAndRefreshLoadsItAgain() =
        runTest(dispatcher) {
            val repository = FakeRepository()
            val venues = FakeVenues(VenueList.Failed(DataError.Network.NO_INTERNET))
            venues.onRefresh = { bothVenues }
            val viewModel = viewModel(repository, venues = venues)

            viewModel.state.test {
                assertIs<TodayContent.Failed>(awaitNonLoading().content)

                viewModel.onAction(TodayAction.Refresh)
                runCurrent()
                assertEquals(1, venues.refreshes)
                assertIs<TodayContent.Ready>(expectMostRecentItem().content)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun theHeaderNamesTheScopeAndShowsTheInitials() =
        runTest(dispatcher) {
            val repository = FakeRepository()

            viewModel(repository, profile = FakeProfile(Profile("Kaan Fırat"))).state.test {
                runCurrent()
                val header = expectMostRecentItem().header
                assertEquals(ScopeName.Venue("Main bar"), header.scopeName)
                assertEquals("KF", header.initials)
                cancelAndIgnoreRemainingEvents()
            }
            viewModel(repository, scope = VenueScope.All, profile = FakeProfile(Profile(null))).state.test {
                runCurrent()
                val header = expectMostRecentItem().header
                assertEquals(ScopeName.AllVenues, header.scopeName)
                // No name given: no invented initials.
                assertNull(header.initials)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun loadsTheSelectedVenue() =
        runTest(dispatcher) {
            val repository = FakeRepository()

            viewModel(repository).state.test {
                assertEquals(TodayContent.Loading, awaitItem().content)
                val ready = assertIs<TodayContent.Ready>(awaitNonLoading().content)
                assertEquals(TodayFixtures.shown("48·320_Kč"), ready.today.paidSoFar)
                assertEquals("21:40", ready.today.clockTime)
                cancelAndIgnoreRemainingEvents()
            }
            assertEquals(listOf(listOf(VENUE_A)), repository.calls)
        }

    @Test
    fun pollsEvery30SecondsWhileCollected() =
        runTest(dispatcher) {
            val repository = FakeRepository()
            val viewModel = viewModel(repository)

            viewModel.state.test {
                runCurrent()
                assertEquals(1, repository.calls.size)
                advanceTimeBy(29.seconds)
                runCurrent()
                assertEquals(1, repository.calls.size)
                advanceTimeBy(1.seconds)
                runCurrent()
                assertEquals(2, repository.calls.size)
                advanceTimeBy(60.seconds)
                runCurrent()
                assertEquals(4, repository.calls.size)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun stopsPollingSoonAfterTheScreenStopsCollecting() =
        runTest(dispatcher) {
            val repository = FakeRepository()
            val viewModel = viewModel(repository)

            viewModel.state.test {
                runCurrent()
                cancelAndIgnoreRemainingEvents()
            }
            advanceTimeBy(10.minutes())
            runCurrent()

            assertEquals(1, repository.calls.size)
        }

    @Test
    fun theClockMovesEachMinuteBetweenPolls() =
        runTest(dispatcher) {
            val repository = FakeRepository()
            val viewModel = viewModel(repository, pollInterval = { 5.minutes() })

            viewModel.state.test {
                assertEquals("21:40", assertIs<TodayContent.Ready>(awaitNonLoading().content).today.clockTime)
                advanceTimeBy(60.seconds)
                assertEquals("21:41", assertIs<TodayContent.Ready>(awaitItem().content).today.clockTime)
                assertEquals(1, repository.calls.size)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun aFailedFirstLoadShowsTheErrorAndRefreshRetries() =
        runTest(dispatcher) {
            val repository = FakeRepository()
            repository.results += Result.Failure(DataError.Network.NO_INTERNET)
            val viewModel = viewModel(repository)

            viewModel.state.test {
                assertIs<TodayContent.Failed>(awaitNonLoading().content)

                viewModel.onAction(TodayAction.Refresh)
                assertTrue(awaitItem().isRefreshing)
                val after = awaitItem()
                assertIs<TodayContent.Ready>(after.content)
                assertEquals(false, after.isRefreshing)
                cancelAndIgnoreRemainingEvents()
            }
            assertEquals(2, repository.calls.size)
        }

    @Test
    fun aFailedPollKeepsTheLastFiguresWithANote() =
        runTest(dispatcher) {
            val repository = FakeRepository()
            repository.results += Result.Success(TodayFixtures.ready)
            repository.results += Result.Failure(DataError.Network.TIMEOUT)
            val viewModel = viewModel(repository)

            viewModel.state.test {
                assertIs<TodayContent.Ready>(awaitNonLoading().content)
                advanceTimeBy(30.seconds)
                val stale = assertIs<TodayContent.Ready>(awaitItem().content)
                assertEquals(TodayFixtures.shown("48·320_Kč"), stale.today.paidSoFar)
                assertIs<UiText>(stale.refreshError)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun venuesThatCantBeCombinedGetTheirOwnMessage() =
        runTest(dispatcher) {
            val repository = FakeRepository()
            repository.fallback = Result.Failure(DataError.Api(422, TodayErrorCodes.BUSINESS_DAYS_DIFFER))

            viewModel(repository).state.test {
                val failed = assertIs<TodayContent.Failed>(awaitNonLoading().content)
                assertEquals(UiText.Resource(Res.string.today_error_venues_differ), failed.message)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun noDataYetIsShownAsWaitingNotAsAnError() =
        runTest(dispatcher) {
            val repository = FakeRepository()
            repository.fallback = Result.Success(TodayFixtures.noDataYet)

            viewModel(repository).state.test {
                assertTrue(assertIs<TodayContent.Ready>(awaitNonLoading().content).today.waitingForFirstSync)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun withCachedFiguresAFastAnswerShowsOnlyTheFreshOnes() =
        runTest(dispatcher) {
            val repository = FakeRepository()
            repository.cached = CachedToday(TodayFixtures.ready.copy(guests = 100), Instant.parse("2026-11-06T20:12:00Z"))
            // Just inside the fallback delay: skeletons until the answer, the cache is never drawn.
            repository.answerDelay = CachedFallbackDelay - 1.seconds

            viewModel(repository).state.test {
                val fresh = assertIs<TodayContent.Ready>(awaitNonLoading().content)
                assertNull(fresh.cached)
                assertEquals("286", fresh.today.guests)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun aSlowAnswerShowsTheCachedFiguresWithTheirAgeAfterTheDelayThenTheFreshOnes() =
        runTest(dispatcher) {
            val repository = FakeRepository()
            // Received at 21:12 Prague.
            repository.cached = CachedToday(TodayFixtures.ready.copy(guests = 100), Instant.parse("2026-11-06T20:12:00Z"))
            repository.answerDelay = 8.seconds

            viewModel(repository).state.test {
                val cached = assertIs<TodayContent.Ready>(awaitNonLoading().content)
                assertEquals(CachedFallbackDelay.inWholeMilliseconds, testScheduler.currentTime)
                assertEquals(CachedMarker(time = "21:12", day = CachedDay.Today, offline = false), cached.cached)
                assertEquals("100", cached.today.guests)

                // The request kept going: its answer replaces the cached figures.
                val fresh = assertIs<TodayContent.Ready>(awaitNonLoading().content)
                assertEquals(8.seconds.inWholeMilliseconds, testScheduler.currentTime)
                assertNull(fresh.cached)
                assertEquals("286", fresh.today.guests)
                assertEquals(1, repository.calls.size)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun switchingTheScopeWhileTheFirstAnswerIsSlowNeverShowsTheOldScopesCache() =
        runTest(dispatcher) {
            val repository = FakeRepository()
            repository.cachedByVenues[listOf(VENUE_A)] =
                CachedToday(TodayFixtures.ready.copy(guests = 100), Instant.parse("2026-11-06T20:12:00Z"))
            repository.answerDelay = 8.seconds
            val venueScope = FakeVenueScope(VenueScope.Venue(VENUE_A))

            viewModel(repository, venueScope = venueScope).state.test {
                advanceTimeBy(2.seconds)
                venueScope.select(VenueScope.Venue(VENUE_B))
                // A's request is cancelled with its fallback (due at 5 s); B has no cache, so skeletons until its answer.
                val fresh = assertIs<TodayContent.Ready>(awaitNonLoading().content)
                assertEquals(10.seconds.inWholeMilliseconds, testScheduler.currentTime)
                assertNull(fresh.cached)
                assertEquals(listOf(listOf(VENUE_A), listOf(VENUE_B)), repository.calls)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun aRefreshOnTheCachedFiguresIsServedByTheAnswerOnTheWay() =
        runTest(dispatcher) {
            val repository = FakeRepository()
            repository.cached = CachedToday(TodayFixtures.ready.copy(guests = 100), Instant.parse("2026-11-06T20:12:00Z"))
            repository.answerDelay = 8.seconds
            val vm = viewModel(repository)

            vm.state.test {
                assertIs<TodayContent.Ready>(awaitNonLoading().content)
                vm.onAction(TodayAction.Refresh)
                // The cached figures stay (refreshing) until the answer on the way arrives at 8 s.
                while (assertIs<TodayContent.Ready>(awaitNonLoading().content).cached != null) Unit
                assertEquals(8.seconds.inWholeMilliseconds, testScheduler.currentTime)
                advanceTimeBy(10.seconds)
                assertEquals(1, repository.calls.size)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun comingBackToTheScreenKeepsTheFiguresAndRefreshesThemSilently() =
        runTest(dispatcher) {
            val repository = FakeRepository()
            val vm = viewModel(repository)
            vm.state.test {
                assertIs<TodayContent.Ready>(awaitNonLoading().content)
                cancelAndIgnoreRemainingEvents()
            }
            // Away longer than WhileSubscribed's stop timeout (tab switch, lock): the poll stops.
            advanceTimeBy(6.seconds)
            repository.answerDelay = 2.seconds
            repository.fallback = Result.Success(TodayFixtures.ready.copy(guests = 300))

            vm.state.test {
                advanceTimeBy(3.seconds)
                val states =
                    listOf(awaitItem()) + cancelAndConsumeRemainingEvents().filterIsInstance<Event.Item<TodayState>>().map { it.value }
                // No skeletons on the way: the last figures stay until the new ones replace them.
                states.forEach { assertIs<TodayContent.Ready>(it.content) }
                assertEquals("300", assertIs<TodayContent.Ready>(states.last().content).today.guests)
                assertEquals(2, repository.calls.size)
            }
        }

    @Test
    fun aSlowAnswerWithoutCachedFiguresKeepsTheSkeletons() =
        runTest(dispatcher) {
            val repository = FakeRepository()
            repository.answerDelay = 8.seconds

            viewModel(repository).state.test {
                assertIs<TodayContent.Ready>(awaitNonLoading().content)
                assertEquals(8.seconds.inWholeMilliseconds, testScheduler.currentTime)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun offlineTheCachedFiguresShowMarkedOffline() =
        runTest(dispatcher) {
            val repository = FakeRepository()
            repository.cached = CachedToday(TodayFixtures.ready, Instant.parse("2026-11-06T20:12:00Z"))
            repository.fallback = Result.Failure(DataError.Network.NO_INTERNET)

            viewModel(repository).state.test {
                val offline = assertIs<TodayContent.Ready>(awaitNonLoading().content)
                assertEquals(CachedMarker("21:12", CachedDay.Today, offline = true), offline.cached)
                // The offline marker says it; no second error line.
                assertNull(offline.refreshError)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun aServerErrorWithCachedFiguresKeepsTheAgeAndShowsTheError() =
        runTest(dispatcher) {
            val repository = FakeRepository()
            repository.cached = CachedToday(TodayFixtures.ready, Instant.parse("2026-11-06T20:12:00Z"))
            repository.fallback = Result.Failure(DataError.Api(422, TodayErrorCodes.BUSINESS_DAYS_DIFFER))

            viewModel(repository).state.test {
                val failed = assertIs<TodayContent.Ready>(awaitNonLoading().content)
                assertEquals(CachedMarker("21:12", CachedDay.Today, offline = false), failed.cached)
                assertEquals(UiText.Resource(Res.string.today_error_venues_differ), failed.refreshError)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun cachedFiguresFromAnEarlierDayNameTheDay() =
        runTest(dispatcher) {
            val repository = FakeRepository()
            // Thursday 23:50 Prague; now is Friday 21:40.
            repository.cached = CachedToday(TodayFixtures.ready, Instant.parse("2026-11-05T22:50:00Z"))
            repository.answerDelay = 8.seconds

            viewModel(repository).state.test {
                val cached = assertIs<TodayContent.Ready>(awaitNonLoading().content)
                assertEquals(CachedMarker("23:50", CachedDay.Weekday(DayOfWeek.THURSDAY), offline = false), cached.cached)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun cachedFiguresWithoutAVenueZoneAreStillMarkedNeverBare() =
        runTest(dispatcher) {
            val repository = FakeRepository()
            repository.cached = CachedToday(TodayFixtures.ready.copy(venues = emptyList()), Instant.parse("2026-11-06T20:12:00Z"))
            repository.answerDelay = 8.seconds

            viewModel(repository).state.test {
                val cached = assertIs<TodayContent.Ready>(awaitNonLoading().content)
                // No time to show: the screen says "Saved figures" instead of an empty "Last updated ".
                assertEquals(CachedMarker(time = null, day = CachedDay.Today, offline = false), cached.cached)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun theCachedDayIsTodayAWeekdayOrTheDate() {
        val friday = LocalDate(2026, 11, 6)
        assertEquals(CachedDay.Today, cachedDay(friday, friday))
        assertEquals(CachedDay.Weekday(DayOfWeek.THURSDAY), cachedDay(LocalDate(2026, 11, 5), friday))
        assertEquals(CachedDay.Weekday(DayOfWeek.SATURDAY), cachedDay(LocalDate(2026, 10, 31), friday))
        assertEquals(CachedDay.Date(LocalDate(2026, 10, 30)), cachedDay(LocalDate(2026, 10, 30), friday))
    }

    private fun Int.minutes() = (this * 60).seconds

    /** The next state past loading (the header can change while Today still loads). */
    private suspend fun ReceiveTurbine<TodayState>.awaitNonLoading(): TodayState {
        while (true) {
            val state = awaitItem()
            if (state.content != TodayContent.Loading) return state
        }
    }
}
