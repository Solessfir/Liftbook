package app.liftbook.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import app.liftbook.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The pattern is a string resource because the order of day and month depends on the language. */
@Composable
internal fun dateText(date: LocalDate, @StringRes patternRes: Int): String {
    val pattern = stringResource(patternRes)
    return remember(pattern, date) { date.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault())) }
}

@Composable
internal fun shortDate(date: LocalDate): String = dateText(date, R.string.date_short)
