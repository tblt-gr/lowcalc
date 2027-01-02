package io.github.tbltgr.lowcalc.core.data

import app.cash.turbine.TurbineTestContext
import app.cash.turbine.test
import io.github.tbltgr.lowcalc.core.domain.day.DayView
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealDraft
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What a day emits while it is read, and what a stored one is safe from. */
@RunWith(RobolectricTestRunner::class)
class DayViewTest {
    @get:Rule
    internal val days = DayFixture()

    private val repository get() = days.repository

    @Test
    fun aPreviewFollowsTheSchemaItsMealsTheirFoodsAndTheGoalAndAStoredDayDoesNot() =
        runTest {
            days.setUp()
            repository.openToday()
            val today = days.stored(DAY_TODAY)
            val rows = days.tables()

            repository.day(DAY_TOMORROW).test {
                var preview = preview()
                assertEquals(today.slots, preview.slots)

                days.store.repository.save(
                    days.oats,
                    draft("Avoine", values = REQUIRED_VALUES + (Nutrient.SALT to 1.0)),
                )
                preview = preview()
                assertEquals(
                    "Avoine",
                    preview.slots[0]
                        .meal!!
                        .items[0]
                        .name,
                )
                assertEquals(
                    1.0,
                    preview.slots[0]
                        .meal!!
                        .items[0]
                        .nutrients[Nutrient.SALT],
                )

                days.store.repository.archive(days.oats)
                expectNoEvents()

                days.store.meals.save(days.porridge, SavedMealDraft("Bol", listOf(days.store.ingredient(days.milk))))
                preview = preview()
                assertEquals("Bol", preview.slots[0].meal!!.name)

                days.database.write("UPDATE schema_slot SET default_meal_id = ${days.porridge} WHERE name = '$DINNER'")
                preview = preview()
                assertEquals("Bol", preview.slots[2].meal?.name)

                days.database.write("UPDATE schema_slot SET name = 'Souper' WHERE name = '$DINNER'")
                assertEquals("Souper", preview().slots[2].name)

                // As an archive of a default meal does.
                days.store.meals.archive(days.porridge)
                days.database.write("UPDATE schema_slot SET default_meal_id = NULL WHERE name = 'Souper'")
                assertEquals(null, preview().slots[2].meal)

                days.database.write("UPDATE goal SET name = 'Coupe'")
                assertEquals("Coupe", preview().targets.goalName)

                days.database.write("UPDATE profile SET followed_goal_id = NULL")
                assertEquals(DayView.NoGoal, awaitItem())
            }

            assertEquals(today, days.stored(DAY_TODAY))
            assertEquals(rows, days.tables())
        }

    @Test
    fun aDayEmitsWhenItIsStoredChangedAndPutBack() =
        runTest {
            days.setUp()

            repository.day(DAY_TOMORROW).test {
                val preview = preview()

                repository.clear(DAY_TOMORROW, BREAKFAST)
                val cleared = (awaitItem() as DayView.Stored).day
                assertEquals(null, cleared.slots[0].meal)

                repository.addSlot(DAY_TOMORROW, "Goûter")
                assertEquals(4, (awaitItem() as DayView.Stored).day.slots.size)

                days.database.write("UPDATE day SET energy = 2000")
                assertEquals(2000, (awaitItem() as DayView.Stored).day.targets.energyKcal)

                // Another day is not this one.
                repository.openToday()
                days.store.repository.save(days.milk, draft("Lait entier"))
                expectNoEvents()
                assertEquals(
                    "Lait",
                    days
                        .stored(DAY_TOMORROW)
                        .slots[1]
                        .meal!!
                        .items[0]
                        .name,
                )
                assertEquals(preview.slots[1], cleared.slots[1])
            }
        }

    @Test
    fun aDayThatGoesAwayEmitsItsPreviewAgain() =
        runTest {
            days.setUp()

            repository.day(DAY_TOMORROW).test {
                val preview = awaitItem()
                repository.clear(DAY_TOMORROW, BREAKFAST)
                assertTrue(awaitItem() is DayView.Stored)

                repository.undo(days.lastChange())

                assertEquals(preview, awaitItem())
            }
        }

    @Test
    fun todayIsReadWhenTheCollectionStarts() =
        runTest {
            days.setUp()
            val day = repository.day(DAY_TODAY)
            day.test {
                assertTrue(awaitItem() is DayView.Preview)
                days.today = DAY_TOMORROW
                days.database.write("UPDATE goal SET name = 'Coupe'")
                assertTrue("still that of its start", awaitItem() is DayView.Preview)
            }

            day.test { assertEquals(DayView.Untracked(DAY_TODAY), awaitItem()) }
        }

    private suspend fun TurbineTestContext<DayView>.preview() = (awaitItem() as DayView.Preview).day
}
