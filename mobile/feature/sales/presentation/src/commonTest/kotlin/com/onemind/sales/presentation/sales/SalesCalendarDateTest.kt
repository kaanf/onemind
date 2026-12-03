package com.onemind.sales.presentation.sales

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class SalesCalendarDateTest {
    @Test
    fun calendarDatesRoundTripWithoutTimezoneOrDstShifts() {
        listOf(LocalDate(2026, 3, 29), LocalDate(2026, 10, 25), LocalDate(2026, 12, 31)).forEach { day ->
            assertEquals(day, calendarDate(day.calendarMillis()))
        }
    }
}
