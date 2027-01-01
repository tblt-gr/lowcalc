package io.github.tbltgr.lowcalc.core.data.backup

import io.github.tbltgr.lowcalc.core.data.FoodStore
import io.github.tbltgr.lowcalc.core.domain.backup.BackupCheck
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.io.InputStream
import kotlin.random.Random

private const val MAX_BYTES = 20 * 1024 * 1024

/** What is not the JSON that the format is, or not a file at all. */
@RunWith(RobolectricTestRunner::class)
class BackupInputTest {
    @get:Rule
    internal val store = FoodStore()

    private suspend fun assertInvalid(files: List<String>) {
        val wrong = files.filter { store.backups.check(it) != BackupCheck.Invalid }

        assertEquals("of ${files.size}", emptyList<String>(), wrong.map { it.take(200) })
    }

    @Test
    fun textThatIsNotJson() =
        runTest {
            assertInvalid(
                listOf(
                    "",
                    " ",
                    "null",
                    "[]",
                    "1",
                    "\"lowcalc-backup\"",
                    "lowcalc",
                    "<html></html>",
                    SAMPLE + "x",
                    SAMPLE + "{}",
                    SAMPLE + "\u0000",
                    broken("\"version\":1,", "\"version\":1,,"),
                    broken("\"version\":1,", "\"version\"=1,"),
                    broken("\"quantity\":80.0}]", "\"quantity\":80.0},]"),
                    broken("\"quantity\":80.0}", "\"quantity\":80.0,}"),
                    broken("\"Flocons\"", "'Flocons'"),
                    broken("\"Flocons\"", "Flocons"),
                    broken("\"Flocons\"", "\"Flo\ncons\""),
                    broken("\"Flocons\"", "\"Flo\\qcons\""),
                    broken("\"Flocons\"", "\"Flo\\u00cons\""),
                    broken("\"Flocons\"", "\"Flo\\u+0C1cons\""),
                    broken("\"name\"", "name"),
                    broken("\"version\":1,", "\"version\":1,// comment\n"),
                    broken("\"version\":1,", "\"version\":01,"),
                    broken("\"version\":1,", "\u00A0\"version\":1,"),
                ) +
                    listOf("013", "+13", ".5", "13.", "1e", "0x13", "NaN", "Infinity", "-", "13d").map {
                        broken("\"protein\":13.0", "\"protein\":$it")
                    },
            )
        }

    @Test
    fun aValueOfAnotherType() =
        runTest {
            assertInvalid(
                listOf(
                    broken("\"protein\":13.0", "\"protein\":\"13.0\""),
                    broken("\"id\":1,", "\"id\":\"1\","),
                    broken("\"id\":1,", "\"id\":1.0,"),
                    broken("\"id\":1,", "\"id\":1e0,"),
                    broken("\"foodId\":1", "\"foodId\":\"1\""),
                    broken("\"weightKg\":80.0", "\"weightKg\":\"80.0\""),
                    broken("\"appVersion\":\"0.2.0\"", "\"appVersion\":2"),
                    broken("\"Flocons\"", "12"),
                    broken("\"Flocons\"", "true"),
                    broken("\"Flocons\"", "null"),
                    broken("\"barcode\":\"2000000000008\"", "\"barcode\":2000000000008"),
                    broken("\"protein\":13.0", "\"protein\":null"),
                    broken("\"protein\":13.0", "\"protein\":{}"),
                    broken("\"themeMode\":\"SYSTEM\"", "\"themeMode\":null"),
                    broken("\"nutrients\":{\"salt\":0.5}", "\"nutrients\":null"),
                    broken("\"items\":[{\"foodId\":1,\"quantity\":80.0}]", "\"items\":{}"),
                    broken("\"quantity\":80.0", "\"quantity\":null"),
                ),
            )
        }

    @Test
    fun aKeyWrittenTwice() =
        runTest {
            assertInvalid(
                listOf(
                    broken("\"appVersion\":\"0.2.0\",", "\"appVersion\":\"0.2.0\",\"appVersion\":\"0.2.0\","),
                    broken("\"weightKg\":80.0", "\"weightKg\":80.0,\"weightKg\":80.0"),
                    broken("\"protein\":13.0", "\"protein\":13.0,\"protein\":13.0"),
                    // The same key, written with an escape.
                    broken("\"protein\":13.0", "\"protein\":13.0,\"prot\\u0065in\":13.0"),
                    broken("\"quantity\":80.0", "\"quantity\":80.0,\"quantity\":80.0"),
                ),
            )
        }

    @Test
    fun nestingAsDeepAsTheFileIsLong() =
        runTest {
            val deep = "[".repeat(1_000_000)
            val objects = "{\"a\":".repeat(100_000)

            assertInvalid(
                listOf(
                    deep,
                    objects,
                    "{\"version\":2,\"a\":$deep",
                    "{\"version\":2,\"a\":$objects",
                    "{\"version\":1,\"a\":" + deep + "]".repeat(1_000_000) + "}",
                    broken("\"Flocons\"", deep + "]".repeat(1_000_000)),
                ),
            )
        }

    @Test
    fun aNumberAsLongAsTheFile() =
        runTest {
            val zeros = "0".repeat(1_000_000)

            store.backups.valid(broken("\"protein\":13.0", "\"protein\":13.$zeros").encodeToByteArray())
            assertInvalid(
                listOf(
                    broken("\"protein\":13.0", "\"protein\":1$zeros"),
                    broken("\"id\":1,", "\"id\":1$zeros,"),
                ),
            )
            assertEquals(BackupCheck.TooRecent, store.backups.check("{\"version\":1$zeros}"))
        }

    @Test
    fun otherWaysToWriteTheSameValues() =
        runTest {
            val file =
                listOf(
                    "\"energy\":370.0" to "\"energy\":3.7E+2",
                    "\"protein\":13.0" to "\"protein\":13",
                    "\"carbs\":60.0" to "\"carbs\":6e1",
                    "\"fat\":7.0" to "\"fat\":70E-1",
                    "\"freeSugar\":0.5" to "\"freeSugar\":-0.0",
                    "\"Flocons\"" to "\"Fl\\u006fcons\\/\\\"\\\\\\b\\f\\r\\t\\uD83C\\uDF6E\"",
                    "\"version\":1," to "\r\n\t \"version\" : 1 ,",
                ).fold(SAMPLE) { file, (old, new) -> file.replaceFirst(old, new) }

            store.backups.restore(store.backups.valid(file.encodeToByteArray()))

            val food = requireNotNull(store.repository.food(1))
            assertEquals("Flocons/\"\\\b\u000C\r\t🍮", food.name)
            assertEquals(
                listOf(370.0, 13.0, 60.0, 7.0, 0.0),
                listOf(Nutrient.ENERGY, Nutrient.PROTEIN, Nutrient.CARBS, Nutrient.FAT, Nutrient.FREE_SUGAR)
                    .map { food.nutrients[it] },
            )
        }

    @Test
    fun oneByteOrderMarkIsSkipped() =
        runTest {
            store.backups.valid("\uFEFF$SAMPLE".encodeToByteArray())
            assertInvalid(listOf("\uFEFF\uFEFF$SAMPLE", "\uFEFF"))
        }

    @Test
    fun bytesThatAreNotUtf8() =
        runTest {
            val (start, end) = SAMPLE.split("Flocons").map { it.encodeToByteArray() }
            // A lone byte, an overlong "/", a surrogate, a cut character.
            val wrong =
                listOf(listOf(0xFF), listOf(0x80), listOf(0xC0, 0xAF), listOf(0xED, 0xA0, 0x80), listOf(0xC3))
                    .map { bytes -> start + ByteArray(bytes.size) { bytes[it].toByte() } + end }

            wrong.forEach { assertEquals(BackupCheck.Invalid, store.backups.check(it)) }
            assertEquals(BackupCheck.Invalid, store.backups.check(SAMPLE.toByteArray(Charsets.UTF_16)))
            val latin = SAMPLE.replace("Flocons", "Crème").toByteArray(Charsets.ISO_8859_1)
            assertEquals(BackupCheck.Invalid, store.backups.check(latin))
        }

    @Test
    fun aFileOfTwentyMegabytesIsRead() =
        runTest {
            val bytes = SAMPLE.encodeToByteArray()
            val padded = bytes.copyOf(MAX_BYTES).also { it.fill(' '.code.toByte(), bytes.size) }

            store.backups.valid(padded)
            assertEquals(BackupCheck.Invalid, store.backups.check(padded + ' '.code.toByte()))
        }

    @Test
    fun aLongerFileIsNotReadToItsEnd() =
        runTest {
            var served = 0L
            // Without end: reading it whole would never stop.
            val endless =
                object : InputStream() {
                    override fun read(): Int = ' '.code.also { served++ }

                    override fun read(
                        b: ByteArray,
                        off: Int,
                        len: Int,
                    ): Int = len.also { served += it }.also { b.fill(' '.code.toByte(), off, off + len) }
                }

            assertEquals(BackupCheck.Invalid, store.backups.read(endless))
            assertTrue("$served", served <= MAX_BYTES + 64 * 1024)
        }

    // A hostile name can be as long as the file: nothing may work on it before its length is judged.
    @Test
    fun aHugeMealNameCostsNoMoreThanAHugeFoodName() {
        val long = "é".repeat(2_000_000)

        fun cost(file: String): Long {
            val bytes = file.encodeToByteArray()
            val before = allocatedBytes()
            assertEquals(BackupCheck.Invalid, readBackup(bytes))
            return allocatedBytes() - before
        }

        val food = cost(broken("\"Flocons\"", "\"$long\""))
        val meal = cost(broken("\"Porridge\"", "\"$long\""))

        assertTrue("food $food, meal $meal", meal < food * 3 / 2)
    }

    /** What this thread has allocated so far. By reflection: the classes of Android do not have it. */
    private fun allocatedBytes(): Long {
        val threads =
            Class
                .forName("java.lang.management.ManagementFactory")
                .getMethod("getThreadMXBean")
                .invoke(null)
        return Class
            .forName("com.sun.management.ThreadMXBean")
            .getMethod("getCurrentThreadAllocatedBytes")
            .invoke(threads) as Long
    }

    @Test
    fun aStreamThatFails() =
        runTest {
            val failing =
                object : InputStream() {
                    override fun read(): Int = throw IOException("removed")
                }

            assertEquals(BackupCheck.Invalid, store.backups.read(failing))
        }

    @Test
    fun noDamageMakesReadThrow() =
        runTest {
            val bytes = resource("v0.2.0-full.json")
            val random = Random(0)
            val pieces = "{}[]\",:.-+0123456789eEntfu\\ ".encodeToByteArray()

            repeat(5_000) {
                val damaged = bytes.copyOf()
                repeat(random.nextInt(1, 5)) {
                    val at = random.nextInt(damaged.size)
                    val other = random.nextInt(256).toByte()
                    damaged[at] = if (random.nextBoolean()) pieces[random.nextInt(pieces.size)] else other
                }
                // Each answer is one of the three: nothing is thrown.
                store.backups.check(damaged)
            }

            assertEquals(emptyList<Any>(), store.rows())
        }
}
