package com.onemind.sales.presentation.sales

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.onemind.core.designsystem.theme.OneMindTheme
import com.onemind.sales.presentation.generated.resources.Res
import com.onemind.sales.presentation.generated.resources.sales_date_apply
import com.onemind.sales.presentation.generated.resources.sales_date_cancel
import com.onemind.sales.presentation.generated.resources.sales_date_current
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

/** The calendar's UTC millis encode a date only; they never define the venue's business day. */
internal fun LocalDate.calendarMillis(): Long = atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()

internal fun calendarDate(millis: Long): LocalDate = Instant.fromEpochMilliseconds(millis).toLocalDateTime(TimeZone.UTC).date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SalesDatePicker(
    selection: SalesDateSelection,
    onAction: (SalesAction) -> Unit,
) {
    val latest = selection.latestDay ?: return
    val initial = (selection.date ?: latest).coerceAtMost(latest)
    val selectable =
        remember(latest) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = calendarDate(utcTimeMillis) <= latest

                override fun isSelectableYear(year: Int) = year <= latest.year
            }
        }
    val picker =
        rememberDatePickerState(
            initialSelectedDateMillis = initial.calendarMillis(),
            initialDisplayedMonthMillis = initial.calendarMillis(),
            yearRange = minOf(1970, initial.year)..latest.year,
            selectableDates = selectable,
        )
    DatePickerDialog(
        onDismissRequest = { onAction(SalesAction.DismissDatePicker) },
        confirmButton = {
            TextButton(
                enabled = picker.selectedDateMillis?.let { calendarDate(it) <= latest } == true,
                onClick = { picker.selectedDateMillis?.let { onAction(SalesAction.SelectDate(calendarDate(it))) } },
            ) {
                Text(stringResource(Res.string.sales_date_apply), style = OneMindTheme.typography.label)
            }
        },
        dismissButton = {
            Column {
                TextButton(onClick = { onAction(SalesAction.SelectDate(null)) }) {
                    Text(stringResource(Res.string.sales_date_current), style = OneMindTheme.typography.label)
                }
                TextButton(onClick = { onAction(SalesAction.DismissDatePicker) }) {
                    Text(stringResource(Res.string.sales_date_cancel), style = OneMindTheme.typography.label)
                }
            }
        },
    ) {
        DatePicker(state = picker)
    }
}
