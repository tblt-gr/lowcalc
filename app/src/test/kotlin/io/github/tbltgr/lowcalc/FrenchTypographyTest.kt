package io.github.tbltgr.lowcalc

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FrenchTypographyTest {
    @Test
    fun noLineCanBreakBeforeADoublePunctuationMark() {
        val application = ApplicationProvider.getApplicationContext<android.app.Application>()
        val texts =
            listOf(
                R.string::class.java,
                io.github.tbltgr.lowcalc.feature.day.R.string::class.java,
                io.github.tbltgr.lowcalc.feature.foods.R.string::class.java,
                io.github.tbltgr.lowcalc.feature.meals.R.string::class.java,
                io.github.tbltgr.lowcalc.feature.settings.R.string::class.java,
            ).flatMap { strings -> strings.fields.map { application.getString(it.getInt(null)) } }

        // A plain space before the mark, or none, where a non-breaking space belongs.
        val breakable = Regex("(^|[^\\u00A0\\u202F])[:;?!]")

        assertEquals(emptyList<String>(), texts.filter(breakable::containsMatchIn))
    }
}
