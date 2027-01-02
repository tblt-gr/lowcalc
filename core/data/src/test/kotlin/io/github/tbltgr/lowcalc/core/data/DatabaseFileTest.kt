package io.github.tbltgr.lowcalc.core.data

import androidx.room3.executeSQL
import androidx.room3.useReaderConnection
import androidx.room3.useWriterConnection
import androidx.sqlite.SQLiteException
import io.github.tbltgr.lowcalc.core.data.db.LowCalcDatabase
import io.github.tbltgr.lowcalc.core.data.di.DataModule
import io.github.tbltgr.lowcalc.core.domain.food.SaveFoodResult
import io.github.tbltgr.lowcalc.core.domain.goal.BodyProfile
import io.github.tbltgr.lowcalc.core.domain.meal.MealIngredient
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealDraft
import io.github.tbltgr.lowcalc.core.domain.settings.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

/** The database as the app opens it, on its file. */
@RunWith(RobolectricTestRunner::class)
class DatabaseFileTest {
    private val context = RuntimeEnvironment.getApplication()
    private val file = context.getDatabasePath("lowcalc.db")

    // In WAL mode, FULL is what makes a commit survive a power cut.
    @Test
    fun writesUseTheWalAndSurviveAPowerCut() =
        runTest {
            val database = DataModule.database(context)
            // The setting is per connection: a read that comes first must not be the only one to get it.
            database.number("PRAGMA user_version")
            DataModule.profileRepository(database, DataModule.today()).setThemeMode(ThemeMode.DARK)

            val pragmas =
                database.useWriterConnection { connection ->
                    listOf("journal_mode", "synchronous").map { name ->
                        connection.usePrepared("PRAGMA $name") {
                            it.step()
                            it.getText(0)
                        }
                    }
                }

            assertEquals(listOf("wal", "2"), pragmas)
            database.close()
        }

    // SQLite only enforces foreign keys on a connection that asks for it.
    @Test
    fun aFoodUsedByAMealCannotBeDeletedAndAMealTakesItsIngredientsAlong() =
        runTest {
            val database = DataModule.database(context)
            val foods = DataModule.foodRepository(database)
            val food = (foods.save(null, draft()) as SaveFoodResult.Saved).id
            val ingredient = MealIngredient(requireNotNull(foods.food(food)), 30.0)
            DataModule.savedMealRepository(database).save(null, SavedMealDraft("Porridge", listOf(ingredient)))

            val refused = runCatching { database.execute("DELETE FROM food") }.exceptionOrNull()

            assertTrue("$refused", refused is SQLiteException)
            assertEquals(1, database.number("SELECT COUNT(*) FROM food"))
            database.execute("DELETE FROM saved_meal")
            assertEquals(0, database.number("SELECT COUNT(*) FROM saved_meal_item"))
            database.execute("DELETE FROM food")
            database.close()
        }

    @Test
    fun aDamagedHeaderFailsAndKeepsTheFile() =
        runTest {
            listOf<Byte>(0, 0x5A).forEach { fill ->
                assertDamageIsKept(fill) { 0 until 100 }
                file.delete()
            }
        }

    @Test
    fun aDamagedProfilePageFailsAndKeepsTheFile() =
        runTest {
            assertDamageIsKept(0x5A) { database ->
                val size = database.number("PRAGMA page_size")
                val page = database.number("SELECT rootpage FROM sqlite_master WHERE name = 'profile'")
                (page - 1) * size until page * size
            }
        }

    private suspend fun assertDamageIsKept(
        fill: Byte,
        damagedBytes: suspend (LowCalcDatabase) -> IntRange,
    ) {
        val range =
            DataModule.database(context).let { database ->
                val repository = DataModule.profileRepository(database, DataModule.today())
                repository.setThemeMode(ThemeMode.DARK)
                repository.setBody(BodyProfile(weightKg = 80.0, bodyFat = 0.2, targetBodyFat = 0.15, activity = 1.4))
                damagedBytes(database).also { database.close() }
            }
        // Everything must be in the file itself, not in a log next to it.
        assertEquals(0L, File("${file.path}-wal").length())
        val damaged = file.readBytes().also { it.fill(fill, range.first, range.last + 1) }
        file.writeBytes(damaged)

        val database = DataModule.database(context)
        val repository = DataModule.profileRepository(database, DataModule.today())
        val read = runCatching { repository.themeMode.first() }
        val write = runCatching { repository.setThemeMode(ThemeMode.LIGHT) }
        database.close()

        assertTrue("$read", read.exceptionOrNull() is SQLiteException)
        assertTrue("$write", write.exceptionOrNull() is SQLiteException)
        assertTrue("file deleted", file.exists())
        assertArrayEquals(damaged, file.readBytes())
    }

    private suspend fun LowCalcDatabase.execute(sql: String) = useWriterConnection { it.executeSQL(sql) }

    private suspend fun LowCalcDatabase.number(sql: String): Int =
        useReaderConnection { connection ->
            connection.usePrepared(sql) {
                it.step()
                it.getLong(0).toInt()
            }
        }
}
