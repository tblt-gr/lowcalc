package io.github.tbltgr.lowcalc.core.domain.day

import java.time.LocalDate

/** The date of today, as a parameter that a test can move. */
fun interface Today {
    fun date(): LocalDate
}

/** Today in the time zone of the phone, clock and zone read at each call. */
object SystemToday : Today {
    // Each call of now() reads the default zone: a Clock kept here would keep its own.
    override fun date(): LocalDate = LocalDate.now()
}
