package io.github.tbltgr.lowcalc.core.domain.day

import org.junit.After
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.util.TimeZone

class TodayTest {
    private val zoneBefore = TimeZone.getDefault()

    @After
    fun restoreZone() = TimeZone.setDefault(zoneBefore)

    /** Today in [zone], once the phone is set to it. The dates around it allow for a midnight in between. */
    private fun todayIn(zone: String): LocalDate {
        TimeZone.setDefault(TimeZone.getTimeZone(zone))
        val before = LocalDate.now(ZoneId.of(zone))
        val date = SystemToday.date()
        val after = LocalDate.now(ZoneId.of(zone))
        assertTrue("$date in $zone, expected $before", date in before..after)
        return date
    }

    @Test
    fun `today follows a change of the time zone made after a first call`() {
        // 25 hours apart: the two never have the same date.
        val east = todayIn("Pacific/Kiritimati")
        val west = todayIn("Pacific/Pago_Pago")

        assertNotEquals(east, west)
    }
}
