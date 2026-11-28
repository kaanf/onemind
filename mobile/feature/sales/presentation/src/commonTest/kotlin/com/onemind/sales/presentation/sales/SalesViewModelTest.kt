package com.onemind.sales.presentation.sales

import app.cash.turbine.Event
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.onemind.core.domain.money.Currency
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
import com.onemind.sales.domain.CachedSales
import com.onemind.sales.domain.SalesErrorCodes
import com.onemind.sales.domain.SalesPeriod
import com.onemind.sales.domain.SalesRepository
import com.onemind.sales.domain.SalesSummary
import com.onemind.sales.presentation.generated.resources.Res
import com.onemind.sales.presentation.generated.resources.sales_error_venues_differ
import com.onemind.sales.presentation.sales.SalesFixtures.VENUE_A
import com.onemind.sales.presentation.sales.SalesFixtures.VENUE_B
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class SalesViewModelTest {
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

    private class FakeRepository : SalesRepository {
        val dates = mutableListOf<LocalDate?>()
        val calls = mutableListOf<Pair<List<String>, SalesPeriod>>()
        val results = ArrayDeque<Result<SalesSummary, DataError>>()
        var fallback: Result<SalesSummary, DataError> = Result.Success(SalesFixtures.week)
        var cached: CachedSales? = null
        val cachedByPeriod = mutableMapOf<SalesPeriod, CachedSales>()
        var answerDelay: Duration = Duration.ZERO

        override suspend fun getSales(
            venueIds: List<String>,
            period: SalesPeriod,
            date: LocalDate?,
        ): Result<SalesSummary, DataError> {
            calls += venueIds to period
            dates += date
            delay(answerDelay)
            return results.removeFirstOrNull() ?: fallback
        }

        override suspend fun cachedSales(
            venueIds: List<String>,
            period: SalesPeriod,
            date: LocalDate?,
        ) = cachedByPeriod[period] ?: cached
    }

    private val barA = Venue(VENUE_A, "Main bar", Currency.CZK, followed = true)
    private val barB = Venue(VENUE_B, "Garden", Currency.CZK, followed = false)
    private val bothVenues = VenueList.Loaded(listOf(barA, barB))

    private fun viewModel(
        repository: SalesRepository,
        scope: VenueScope? = VenueScope.Venue(VENUE_A),
        venues: VenueList = bothVenues,
    ) = SalesViewModel(repository, FakeVenueScope(scope), FakeVenues(venues), SalesPollInterval.Default)

    private suspend fun ReceiveTurbine<SalesState>.awaitReady(): SalesState {
        while (true) {
            val item = awaitItem()
            if (item.content is SalesContent.Ready) return item
        }
    }

    @Test
    fun anEarlierDatesRequestNeverShowsTheCurrentPeriodsFiguresWhileLoading() =
        runTest(dispatcher) {
            val repository = FakeRepository()
            val viewModel = viewModel(repository)
            viewModel.state.test {
                awaitReady()
                repository.answerDelay = 2.seconds
                viewModel.onAction(SalesAction.SelectDate(LocalDate(2026, 10, 29)))
                runCurrent()
                val loading = expectMostRecentItem()
                assertEquals(LocalDate(2026, 10, 29), loading.dateSelection.date)
                assertEquals(SalesContent.Loading, loading.content)
                advanceTimeBy(2.seconds)
                runCurrent()
                assertIs<SalesContent.Ready>(expectMostRecentItem().content)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun selectingAnEarlierDateAndReturningToHourUseDifferentRequests() =
        runTest(dispatcher) {
            val repository = FakeRepository()
            val viewModel = viewModel(repository)
            val earlier = LocalDate(2026, 10, 29)
            viewModel.state.test {
                awaitReady()
                viewModel.onAction(SalesAction.OpenDatePicker)
                runCurrent()
                assertTrue(expectMostRecentItem().dateSelection.pickerOpen)
                viewModel.onAction(SalesAction.SelectDate(earlier))
                runCurrent()
                val selected = expectMostRecentItem()
                assertEquals(earlier, selected.dateSelection.date)
                assertEquals(false, selected.dateSelection.pickerOpen)
                assertEquals(listOf(null, earlier), repository.dates)
                viewModel.onAction(SalesAction.SelectPeriod(SalesPeriod.HOUR))
                runCurrent()
                assertEquals(null, expectMostRecentItem().dateSelection.date)
                assertEquals(SalesPeriod.HOUR, repository.calls.last().second)
                assertEquals(null, repository.dates.last())
                viewModel.onAction(SalesAction.SelectDate(earlier))
                runCurrent()
                assertEquals(SalesPeriod.DAY, expectMostRecentItem().period)
                assertEquals(SalesPeriod.DAY, repository.calls.last().second)
                assertEquals(earlier, repository.dates.last())
                viewModel.onAction(SalesAction.SelectDate(null))
                runCurrent()
                assertEquals(null, expectMostRecentItem().dateSelection.date)
                assertEquals(null, repository.dates.last())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun theServerBusinessDayLimitsDatesAndCancelDoesNotReload() =
        runTest(dispatcher) {
            val repository = FakeRepository()
            val viewModel = viewModel(repository)
            viewModel.state.test {
                val latest = awaitReady().dateSelection.latestDay!!
                viewModel.onAction(SalesAction.SelectDate(LocalDate(latest.year + 1, latest.month, latest.day)))
                runCurrent()
                assertEquals(null, viewModel.state.value.dateSelection.date)
                assertEquals(1, repository.calls.size)
                viewModel.onAction(SalesAction.OpenDatePicker)
                runCurrent()
                expectMostRecentItem()
                viewModel.onAction(SalesAction.DismissDatePicker)
                runCurrent()
                assertEquals(false, expectMostRecentItem().dateSelection.pickerOpen)
                assertEquals(1, repository.calls.size)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun loadsTheWeekOfTheSelectedVenueByDefault() =
        runTest(dispatcher) {
            val repository = FakeRepository()

            viewModel(repository).state.test {
                val state = awaitReady()
                assertEquals(SalesPeriod.WEEK, state.period)
                assertEquals("Main bar", state.venueName)
                assertEquals(SalesFixtures.week.toUi(), (state.content as SalesContent.Ready).sales)
                assertEquals(listOf(listOf(VENUE_A) to SalesPeriod.WEEK), repository.calls)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun allVenuesAsksForTheFollowedOnes() =
        runTest(dispatcher) {
            val repository = FakeRepository()

            viewModel(repository, scope = VenueScope.All).state.test {
                val state = awaitReady()
                assertTrue(state.isAllVenues)
                assertEquals(listOf(VENUE_A), repository.calls.single().first)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun anAccountWithoutVenuesHasNothingToLoad() =
        runTest(dispatcher) {
            val repository = FakeRepository()

            viewModel(repository, scope = null, venues = VenueList.Loaded(emptyList())).state.test {
                assertEquals(SalesContent.Loading, awaitItem().content)
                assertEquals(SalesContent.NoVenue, awaitItem().content)
                assertTrue(repository.calls.isEmpty())
            }
        }

    @Test
    fun choosingAPeriodLoadsIt() =
        runTest(dispatcher) {
            val repository = FakeRepository()
            val vm = viewModel(repository)

            vm.state.test {
                awaitReady()
                vm.onAction(SalesAction.SelectPeriod(SalesPeriod.MONTH))
                while (awaitItem().period != SalesPeriod.MONTH) Unit
                awaitReady()
                assertEquals(listOf(SalesPeriod.WEEK, SalesPeriod.MONTH), repository.calls.map { it.second })
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun pollsAgainAfterTheInterval() =
        runTest(dispatcher) {
            val repository = FakeRepository()

            viewModel(repository).state.test {
                awaitReady()
                advanceTimeBy(60.seconds)
                runCurrent()
                assertEquals(2, repository.calls.size)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun aFailedFirstLoadShowsTheMessage() =
        runTest(dispatcher) {
            val repository = FakeRepository().apply { fallback = Result.Failure(DataError.Api(422, SalesErrorCodes.CURRENCIES_DIFFER)) }

            viewModel(repository).state.test {
                var content = awaitItem().content
                while (content !is SalesContent.Failed) content = awaitItem().content
                assertEquals(UiText.Resource(Res.string.sales_error_venues_differ), content.message)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun aFailedPollKeepsTheFiguresWithANote() =
        runTest(dispatcher) {
            val repository = FakeRepository()
            repository.results += Result.Success(SalesFixtures.week)
            repository.results += Result.Failure(DataError.Api(422, SalesErrorCodes.BUSINESS_DAYS_DIFFER))

            viewModel(repository).state.test {
                awaitReady()
                advanceTimeBy(60.seconds)
                runCurrent()
                val ready = assertIs<SalesContent.Ready>(expectMostRecentItem().content)
                assertEquals(SalesFixtures.week.toUi(), ready.sales)
                assertEquals(UiText.Resource(Res.string.sales_error_venues_differ), ready.refreshError)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun offlineTheCachedFiguresShowWithTheirAgeMarkedOffline() =
        runTest(dispatcher) {
            val repository =
                FakeRepository().apply {
                    cached = CachedSales(SalesFixtures.week, Instant.parse("2026-11-06T20:40:00Z"))
                    fallback = Result.Failure(DataError.Network.NO_INTERNET)
                }

            viewModel(repository).state.test {
                // Skeletons until the request fails, then the cached figures: never shown as if fresh.
                val offline = assertIs<SalesContent.Ready>(awaitReady().content)
                assertEquals(SalesCachedMarker(time = "21:40", offline = true), offline.cached)
                assertNull(offline.refreshError)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun withCachedFiguresAFastAnswerShowsOnlyTheFreshOnes() =
        runTest(dispatcher) {
            val repository =
                FakeRepository().apply {
                    cached = CachedSales(SalesFixtures.week, Instant.parse("2026-11-06T20:40:00Z"))
                    answerDelay = CachedFallbackDelay - 1.seconds
                }

            viewModel(repository).state.test {
                assertNull(assertIs<SalesContent.Ready>(awaitReady().content).cached)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun aSlowAnswerShowsTheCachedFiguresAfterTheDelayThenTheFreshOnes() =
        runTest(dispatcher) {
            val repository =
                FakeRepository().apply {
                    cached = CachedSales(SalesFixtures.week, Instant.parse("2026-11-06T20:40:00Z"))
                    answerDelay = 8.seconds
                }

            viewModel(repository).state.test {
                val cached = assertIs<SalesContent.Ready>(awaitReady().content)
                assertEquals(CachedFallbackDelay.inWholeMilliseconds, testScheduler.currentTime)
                assertEquals(SalesCachedMarker(time = "21:40", offline = false), cached.cached)

                val fresh = assertIs<SalesContent.Ready>(awaitReady().content)
                assertEquals(8.seconds.inWholeMilliseconds, testScheduler.currentTime)
                assertNull(fresh.cached)
                assertEquals(1, repository.calls.size)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun choosingAPeriodWhileTheFirstAnswerIsSlowNeverShowsTheOldPeriodsCache() =
        runTest(dispatcher) {
            val repository =
                FakeRepository().apply {
                    cachedByPeriod[SalesPeriod.WEEK] = CachedSales(SalesFixtures.week, Instant.parse("2026-11-06T20:40:00Z"))
                    answerDelay = 8.seconds
                }
            val vm = viewModel(repository)

            vm.state.test {
                advanceTimeBy(2.seconds)
                vm.onAction(SalesAction.SelectPeriod(SalesPeriod.MONTH))
                // The week's request is cancelled with its fallback; the month has no cache: skeletons until its answer.
                val fresh = awaitReady()
                assertEquals(10.seconds.inWholeMilliseconds, testScheduler.currentTime)
                assertEquals(SalesPeriod.MONTH, fresh.period)
                assertNull(assertIs<SalesContent.Ready>(fresh.content).cached)
                assertEquals(listOf(SalesPeriod.WEEK, SalesPeriod.MONTH), repository.calls.map { it.second })
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun aRefreshOnTheCachedFiguresIsServedByTheAnswerOnTheWay() =
        runTest(dispatcher) {
            val repository =
                FakeRepository().apply {
                    cached = CachedSales(SalesFixtures.week, Instant.parse("2026-11-06T20:40:00Z"))
                    answerDelay = 8.seconds
                }
            val vm = viewModel(repository)

            vm.state.test {
                awaitReady()
                vm.onAction(SalesAction.Refresh)
                // The cached figures stay (refreshing) until the answer on the way arrives at 8 s.
                while (assertIs<SalesContent.Ready>(awaitReady().content).cached != null) Unit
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
                awaitReady()
                cancelAndIgnoreRemainingEvents()
            }
            // Away longer than WhileSubscribed's stop timeout (tab switch, lock): the poll stops.
            advanceTimeBy(6.seconds)
            repository.answerDelay = 2.seconds

            vm.state.test {
                advanceTimeBy(3.seconds)
                val states =
                    listOf(awaitItem()) + cancelAndConsumeRemainingEvents().filterIsInstance<Event.Item<SalesState>>().map { it.value }
                // No skeletons on the way: the last figures stay while the silent refresh runs.
                states.forEach { assertIs<SalesContent.Ready>(it.content) }
                assertEquals(2, repository.calls.size)
            }
        }

    @Test
    fun aSlowAnswerWithoutCachedFiguresKeepsTheSkeletons() =
        runTest(dispatcher) {
            val repository = FakeRepository().apply { answerDelay = 8.seconds }

            viewModel(repository).state.test {
                awaitReady()
                assertEquals(8.seconds.inWholeMilliseconds, testScheduler.currentTime)
                cancelAndIgnoreRemainingEvents()
            }
        }
}
