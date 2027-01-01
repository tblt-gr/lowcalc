package io.github.tbltgr.lowcalc.core.data.di

import io.github.tbltgr.lowcalc.core.data.draft
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ImportModuleTest {
    @Test
    fun theImporterWritesToTheDatabaseOfTheFoods() =
        runTest {
            val database = DataModule.database(RuntimeEnvironment.getApplication())

            ImportModule.foodImporter(database).import(listOf(draft("Pain")))

            val foods = DataModule.foodRepository(database).foods().first()
            database.close()
            assertEquals(listOf("Pain"), foods.map { it.name })
        }
}
