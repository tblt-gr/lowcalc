package io.github.tbltgr.lowcalc.feature.settings

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class DataTextsTest {
    private val paris = ZoneId.of("Europe/Paris")

    private fun date(
        instant: String,
        zone: ZoneId = paris,
    ) = backupDate(Instant.parse(instant), zone, firstDay = "1er")

    @Test
    fun theDateIsWrittenInFrench() = assertEquals("5 janvier 2027", date("2027-01-05T09:00:00Z"))

    @Test
    fun theFirstOfAMonthIsAnOrdinal() = assertEquals("1er août 2027", date("2027-08-01T09:00:00Z"))

    @Test
    fun theDayIsThatOfTheZone() {
        assertEquals("6 janvier 2027", date("2027-01-05T23:30:00Z"))
        assertEquals("5 janvier 2027", date("2027-01-05T23:30:00Z", ZoneId.of("UTC")))
    }
}
