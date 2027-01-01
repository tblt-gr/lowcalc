package io.github.tbltgr.lowcalc.feature.settings

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val MonthAndYear = DateTimeFormatter.ofPattern("MMMM uuuu", Locale.FRENCH)

/** The day of [createdAt] in [zone], written in French. [firstDay] is that of the first of a month. */
internal fun backupDate(
    createdAt: Instant,
    zone: ZoneId,
    firstDay: String,
): String {
    val date = createdAt.atZone(zone).toLocalDate()
    val day = if (date.dayOfMonth == 1) firstDay else date.dayOfMonth.toString()
    return "$day ${date.format(MonthAndYear)}"
}

/** The name proposed to the file picker, for a backup made [today]. */
internal fun backupFileName(today: LocalDate): String = "lowcalc-$today.json"
