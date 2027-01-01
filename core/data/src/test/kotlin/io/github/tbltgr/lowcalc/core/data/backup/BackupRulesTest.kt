package io.github.tbltgr.lowcalc.core.data.backup

import io.github.tbltgr.lowcalc.core.data.FoodStore
import io.github.tbltgr.lowcalc.core.data.draft
import io.github.tbltgr.lowcalc.core.domain.backup.BackupCheck
import io.github.tbltgr.lowcalc.core.domain.settings.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant

/** One file per rule: a value that the app could not have written. */
@RunWith(RobolectricTestRunner::class)
class BackupRulesTest {
    @get:Rule
    internal val store = FoodStore()

    private suspend fun assertAll(
        expected: BackupCheck,
        files: List<String>,
    ) {
        store.create(draft("Riz"))
        val before = store.everything()

        val wrong = files.filter { store.backups.check(it) != expected }

        assertEquals("of ${files.size}", emptyList<String>(), wrong)
        assertEquals(before, store.everything())
    }

    private suspend fun assertInvalid(vararg changes: Pair<String, String>) =
        assertAll(BackupCheck.Invalid, changes.map { (old, new) -> broken(old, new) })

    @Test
    fun theSampleIsValid() =
        runTest {
            store.backups.valid(SAMPLE.encodeToByteArray())
        }

    @Test
    fun anotherFormatOrVersion() =
        runTest {
            assertInvalid(
                "lowcalc-backup" to "lowcalc",
                "\"format\":\"lowcalc-backup\"," to "",
                "\"version\":1," to "",
                "\"version\":1," to "\"version\":\"1\",",
                "\"version\":1," to "\"version\":\"2\",",
                "\"version\":1," to "\"version\":0,",
                "\"version\":1," to "\"version\":-2,",
                "\"version\":1," to "\"version\":1.0,",
                "\"version\":1," to "\"version\":2.5,",
                "\"version\":1," to "\"version\":null,",
                "\"version\":1," to "\"version\":1,\"version\":1,",
                "\"version\":1," to "\"version\":1,\"version\":2,",
            )
        }

    @Test
    fun aMissingField() =
        runTest {
            assertInvalid(
                "\"appVersion\":\"0.2.0\"," to "",
                ",\"createdAt\":\"2027-01-05T09:00:00Z\"" to "",
                "\"weightKg\":80.0," to "",
                ",\"themeMode\":\"SYSTEM\"" to "",
                "\"id\":1," to "",
                "\"name\":\"Flocons\"," to "",
                ",\"base\":\"G100\"" to "",
                "\"barcode\":\"2000000000008\"," to "",
                "\"origin\":\"MANUAL\"," to "",
                ",\"updatedAt\":\"2027-01-01T08:00:00Z\"" to "",
                ",\"archivedAt\":null}" to "}",
                "\"nutrients\":{\"salt\":0.5}," to "",
                "\"archivedAt\":null,\"items\"" to "\"items\"",
                ",\"items\":[{\"foodId\":1,\"quantity\":80.0}]" to "",
                "\"foodId\":1," to "",
                ",\"quantity\":80.0" to "",
            )
        }

    @Test
    fun anUnknownField() =
        runTest {
            assertInvalid(
                "\"version\":1," to "\"version\":1,\"days\":[],",
                "\"weightKg\"" to "\"height\":1,\"weightKg\"",
                "\"id\":1," to "\"id\":1,\"normalizedName\":\"flocons\",",
                "\"id\":1,\"name\":\"Porridge\"" to "\"id\":1,\"color\":1,\"name\":\"Porridge\"",
                "\"foodId\":1," to "\"foodId\":1,\"position\":0,",
                "\"energy\"" to "\"alcohol\":1.0,\"energy\"",
                "\"energy\"" to "\"ENERGY\"",
            )
        }

    @Test
    fun aName() =
        runTest {
            assertInvalid(
                "\"Flocons\"" to "\"\"",
                "\"Flocons\"" to "\"   \"",
                "\"Flocons\"" to "\"\\n\\u00A0\"",
                // The database would store each of these two as a blank name.
                "\"Flocons\"" to "\"\\uFEFF\"",
                "\"Flocons\"" to "\" \\uFEFF\"",
                "\"Flocons\"" to "\"\\uFEFF\\uFEFF \"",
                "\"Flocons\"" to "\"\\uFFFE\"",
                // The database would change each of these.
                "\"Flocons\"" to "\"a\\uD800b\"",
                "\"Flocons\"" to "\"ab\\uDC00\"",
                "\"Flocons\"" to "\"\\uFEFFFlocons\"",
                "\"Flocons\"" to "\"Flocons\\uFFFE\"",
                "\"Flocons\"" to "\"Flo\\uFFFFcons\"",
                "\"Flocons\"" to "\"${"a".repeat(201)}\"",
                "\"Porridge\"" to "\"${"a".repeat(201)}\"",
                "\"Porridge\"" to "\"Porridge\\uFFFF\"",
                "\"0.2.0\"" to "\"\\uD800\"",
                "\"Porridge\"" to "\" \"",
                "\"Porridge\"" to "\"\\uFEFF \"",
            )
        }

    @Test
    fun aValue() =
        runTest {
            assertInvalid(
                "\"protein\":13.0" to "\"protein\":-1.0",
                "\"protein\":13.0" to "\"protein\":1e400",
                "\"protein\":13.0" to "\"protein\":100.1",
                "\"energy\":370.0" to "\"energy\":900.1",
                "\"salt\":0.5" to "\"salt\":100001",
                "\"freeSugar\":0.5" to "\"freeSugar\":1.1",
                "\"base\":\"G100\"" to "\"base\":\"KG\"",
                "\"base\":\"G100\"" to "\"base\":\"g100\"",
                "\"origin\":\"MANUAL\"" to "\"origin\":\"SCAN\"",
                "\"SYSTEM\"" to "\"BLUE\"",
                "\"weightKg\":80.0" to "\"weightKg\":34.9",
                "\"bodyFat\":0.2" to "\"bodyFat\":0.61",
                "\"targetBodyFat\":0.15" to "\"targetBodyFat\":0.41",
                "\"activity\":1.4" to "\"activity\":1.81",
                // The app writes the four body values together.
                "\"weightKg\":80.0" to "\"weightKg\":null",
                "\"2000000000008\"" to "\"1234567\"",
                "\"2000000000008\"" to "\"123456789012345\"",
                "\"2000000000008\"" to "\"1234567a\"",
                "\"2000000000008\"" to "\"\"",
            )
        }

    @Test
    fun anIdOrAReference() =
        runTest {
            assertInvalid(
                "\"id\":2,\"name\":\"Graines\"" to "\"id\":1,\"name\":\"Graines\"",
                "\"id\":2,\"name\":\"Bol\"" to "\"id\":1,\"name\":\"Bol\"",
                "\"20000004\"" to "\"2000000000008\"",
                "\"id\":2,\"name\":\"Graines\"" to "\"id\":0,\"name\":\"Graines\"",
                "\"id\":2,\"name\":\"Graines\"" to "\"id\":-1,\"name\":\"Graines\"",
                "\"id\":2,\"name\":\"Graines\"" to "\"id\":9007199254740992,\"name\":\"Graines\"",
                "\"id\":2,\"name\":\"Graines\"" to "\"id\":99999999999999999999,\"name\":\"Graines\"",
                "\"id\":2,\"name\":\"Bol\"" to "\"id\":0,\"name\":\"Bol\"",
                "\"foodId\":1" to "\"foodId\":3",
            )
        }

    @Test
    fun aMeal() =
        runTest {
            assertInvalid(
                "\"quantity\":80.0" to "\"quantity\":0",
                "\"quantity\":80.0" to "\"quantity\":-0.0",
                "\"quantity\":80.0" to "\"quantity\":-1",
                "\"quantity\":80.0" to "\"quantity\":100000.00000000001",
                "[{\"foodId\":1,\"quantity\":80.0}]" to "[]",
                // A food without its energy and macros.
                "\"foodId\":1" to "\"foodId\":2",
            )
        }

    @Test
    fun aDate() =
        runTest {
            val dates =
                listOf(
                    "",
                    "2027-01-01",
                    "2027-01-01T08:00:00",
                    "2027-01-01T08:00:00+01:00",
                    "2027-01-01T08:00:00+00:00",
                    "2027-01-01t08:00:00z",
                    "2027-01-01T24:00:00Z",
                    "2027-02-30T08:00:00Z",
                    // The database holds milliseconds.
                    "2027-01-01T08:00:00.000000001Z",
                    "2027-01-01T08:00:00.000Z",
                    "+010000-01-01T00:00:00Z",
                    "-0000-01-01T00:00:00Z",
                    "+2027-01-01T08:00:00Z",
                    "10000-01-01T00:00:00Z",
                    "+1000000000-12-31T23:59:59Z",
                )
            assertAll(
                BackupCheck.Invalid,
                dates.map { broken("\"createdAt\":\"2027-01-01T08:00:00Z\"", "\"createdAt\":\"$it\"") } +
                    broken("\"createdAt\":\"2027-01-05T09:00:00Z\"", "\"createdAt\":\"now\"") +
                    broken("\"archivedAt\":null,\"items\"", "\"archivedAt\":\"never\",\"items\""),
            )
        }

    @Test
    fun theFirstAndLastTimesAreRead() =
        runTest {
            listOf(Long.MIN_VALUE, Long.MAX_VALUE, -62_167_219_200_000, 253_402_300_800_000).forEach {
                val time = Instant.ofEpochMilli(it).toString()

                store.backups.valid(broken("2027-01-05T09:00:00Z", time).encodeToByteArray())
            }
        }

    @Test
    fun aCutFile() =
        runTest {
            val whole = resource("v0.2.0-full.json").decodeToString().trimEnd()
            val bytes = whole.encodeToByteArray()
            store.backups.valid(bytes)
            store.create(draft("Riz"))
            val before = store.everything()

            // Every place, between two bytes of a character included.
            val wrong = bytes.indices.filter { store.backups.check(bytes.copyOf(it)) != BackupCheck.Invalid }

            assertEquals("of ${bytes.size}", emptyList<Int>(), wrong)
            assertEquals(before, store.everything())
        }

    @Test
    fun aLaterVersion() =
        runTest {
            assertAll(
                BackupCheck.TooRecent,
                listOf(
                    broken("\"version\":1,", "\"version\":2,\"days\":[],"),
                    // Judged before everything else, the format included, wherever it is written.
                    broken("\"format\":\"lowcalc-backup\",\"version\":1,", "\"format\":\"other\",\"version\":2,"),
                    """{"version":2}""",
                    """{"foods":{"a":[1e999,-1,"",null,true,false]},"id":"x","version":3}""",
                    """{"version":99999999999999999999999999}""",
                    """{"version":2,"profile":null}""",
                ),
            )
        }

    @Test
    fun everyThemeIsRead() =
        runTest {
            ThemeMode.entries.forEach { theme ->
                store.backups.restore(store.backups.valid(broken("SYSTEM", theme.name).encodeToByteArray()))

                assertEquals(theme, store.profile.themeMode.first())
            }
        }
}
