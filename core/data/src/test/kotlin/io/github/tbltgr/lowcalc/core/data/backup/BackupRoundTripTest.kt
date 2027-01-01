package io.github.tbltgr.lowcalc.core.data.backup

import io.github.tbltgr.lowcalc.core.data.FIRST_DAY
import io.github.tbltgr.lowcalc.core.data.FoodStore
import io.github.tbltgr.lowcalc.core.data.REQUIRED_VALUES
import io.github.tbltgr.lowcalc.core.data.SECOND_DAY
import io.github.tbltgr.lowcalc.core.data.THIRD_DAY
import io.github.tbltgr.lowcalc.core.data.draft
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.goal.BodyProfile
import io.github.tbltgr.lowcalc.core.domain.meal.MAX_QUANTITY
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealDraft
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.settings.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant

/** What the repositories write, exported, restored into an empty database and exported again. */
@RunWith(RobolectricTestRunner::class)
class BackupRoundTripTest {
    @get:Rule
    internal val source = FoodStore()

    @get:Rule
    internal val target = FoodStore()

    private suspend fun FoodStore.foodsById() =
        (repository.foods().first() + repository.archivedFoods().first()).sortedBy { it.id }

    private suspend fun FoodStore.mealsById() =
        (meals.meals().first() + meals.archivedMeals().first()).sortedBy { it.id }

    private suspend fun assertRoundTrip() {
        val first = source.backups.bytes()
        target.clock.now = THIRD_DAY
        target.backups.restore(target.backups.valid(first))
        val second = target.backups.bytes()

        assertNotEquals(first.json()["createdAt"], second.json()["createdAt"])
        assertEquals(
            JsonObject(first.json() - "createdAt"),
            JsonObject(second.json() - "createdAt"),
        )
        assertEquals(source.everything(), target.everything())
        target.assertNamesAreNormalized()
        // By id: the lists sort by normalized name, which a restore computes again.
        assertEquals(source.foodsById(), target.foodsById())
        assertEquals(source.mealsById(), target.mealsById())
        assertEquals(source.profile.themeMode.first(), target.profile.themeMode.first())
        assertEquals(source.profile.body.first(), target.profile.body.first())
    }

    @Test
    fun aDatabaseNeverWrittenToHasADefaultProfileAndNothingElse() =
        runTest {
            val file = source.backups.bytes().json()

            assertEquals("lowcalc-backup", file.getValue("format").jsonPrimitive.content)
            assertEquals("1", file.getValue("version").jsonPrimitive.content)
            assertEquals(APP_VERSION, file.getValue("appVersion").jsonPrimitive.content)
            assertEquals("2027-01-01T08:00:00Z", file.getValue("createdAt").jsonPrimitive.content)
            assertEquals(
                """{"weightKg":null,"bodyFat":null,"targetBodyFat":null,"activity":null,"themeMode":"SYSTEM"}""",
                file.getValue("profile").toString(),
            )
            assertEquals("[]", file.getValue("foods").toString())
            assertEquals("[]", file.getValue("meals").toString())
            assertRoundTrip()
        }

    @Test
    fun everyValueTheRepositoriesCanStoreComesBack() =
        runTest {
            source.profile.setThemeMode(ThemeMode.DARK)
            source.profile.setBody(BodyProfile(250.0, 0.05, 0.4, 1.15))
            source.clock.now = FIRST_DAY.plusMillis(1)
            val oats = source.create(draft("  Flocons d’avoine « complets »  ", "2000000000008"))
            // Quotes, a backslash, a line break, the character 0 and a character outside the first plane.
            val odd = source.create(draft("Crème \"maison\" \\ 🍮\nsuite\u0000fin", "00000000000017"))
            // The database drops a leading byte order mark, which leaves the space after it.
            source.create(draft("\uFEFF Œuf", base = FoodBase.PIECE))
            source.create(draft("\u200B"))
            source.create(draft("Cafe\u0301", values = mapOf(Nutrient.PROTEIN to 1.0), origin = FoodOrigin.IMPORT))
            source.create(draft("Rien", values = emptyMap(), origin = FoodOrigin.IMPORT))
            // A rounding error above the limits of the base and above the total sugar.
            val nearlyAbove =
                source.create(
                    draft(
                        "Limites",
                        values =
                            mapOf(
                                Nutrient.ENERGY to 900.0000000001,
                                Nutrient.PROTEIN to 94.9 + 0.2 + 4.9,
                                Nutrient.CARBS to 0.0,
                                Nutrient.FAT to -0.0,
                                Nutrient.SUGAR to 0.3,
                                Nutrient.FREE_SUGAR to 0.1 + 0.2,
                            ),
                        base = FoodBase.ML100,
                        origin = FoodOrigin.OFF,
                    ),
                )
            val tiny =
                source.create(
                    draft(
                        "Extrêmes",
                        values = REQUIRED_VALUES + (Nutrient.ENERGY to 100_000.0) + (Nutrient.SALT to Double.MIN_VALUE),
                        base = FoodBase.PIECE,
                    ),
                )
            // The clock of the phone went back, before 1970 and far after year 9999.
            source.clock.now = Instant.parse("1969-07-20T20:17:40.999Z")
            source.repository.save(oats, draft("Flocons", "2000000000008"))
            source.clock.now = Instant.ofEpochMilli(253_402_300_800_000)
            source.repository.archive(nearlyAbove)
            source.clock.now = SECOND_DAY
            val meal =
                source.meals.save(
                    null,
                    SavedMealDraft(
                        "  Porridge d’été ",
                        listOf(
                            source.ingredient(tiny, Double.MIN_VALUE),
                            source.ingredient(oats, 70.1 - 10),
                            source.ingredient(nearlyAbove, MAX_QUANTITY),
                            source.ingredient(oats, 30.0),
                        ),
                    ),
                )
            source.meals.archive(meal)
            source.createMeal("\uFEFF Bol", odd)

            assertRoundTrip()
        }

    @Test
    fun theIdsAreKeptAndNotGivenAgain() =
        runTest {
            val removed = source.create(draft("Son"))
            val kept = source.create(draft("Lait"))
            source.createMeal("Bol", kept)
            source.execute("DELETE FROM food WHERE id = $removed")
            target.create(draft("Autre"))

            target.backups.restore(target.backups.valid(source.backups.bytes()))

            assertEquals(
                listOf(kept),
                target.repository
                    .foods()
                    .first()
                    .map { it.id },
            )
            assertEquals(kept + 1, target.create(draft("Riz")))
        }
}
