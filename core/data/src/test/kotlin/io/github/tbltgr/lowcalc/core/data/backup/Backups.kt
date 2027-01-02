package io.github.tbltgr.lowcalc.core.data.backup

import io.github.tbltgr.lowcalc.core.data.FoodStore
import io.github.tbltgr.lowcalc.core.data.RoomProfileRepository
import io.github.tbltgr.lowcalc.core.domain.backup.Backup
import io.github.tbltgr.lowcalc.core.domain.backup.BackupCheck
import io.github.tbltgr.lowcalc.core.domain.backup.BackupRepository
import io.github.tbltgr.lowcalc.core.domain.day.SystemToday
import io.github.tbltgr.lowcalc.core.domain.settings.ProfileRepository
import io.github.tbltgr.lowcalc.core.domain.text.normalizeName
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

internal const val APP_VERSION = "0.2.0"

/** The backup of the database of this store, which must be built. */
internal val FoodStore.backups: BackupRepository
    get() = RoomBackupRepository(database, clock, APP_VERSION)

internal val FoodStore.profile: ProfileRepository
    get() = RoomProfileRepository(database, SystemToday)

internal suspend fun BackupRepository.bytes(): ByteArray = ByteArrayOutputStream().also { export(it) }.toByteArray()

internal suspend fun BackupRepository.check(bytes: ByteArray): BackupCheck = read(ByteArrayInputStream(bytes))

internal suspend fun BackupRepository.check(text: String): BackupCheck = check(text.encodeToByteArray())

internal suspend fun BackupRepository.valid(bytes: ByteArray): Backup {
    val check = check(bytes)
    assertTrue("$check", check is BackupCheck.Valid)
    return (check as BackupCheck.Valid).backup
}

/** One of the files in `src/test/resources/backups`. */
internal fun resource(name: String): ByteArray =
    requireNotNull(Backups::class.java.getResourceAsStream("/backups/$name")) { name }.use { it.readBytes() }

internal fun ByteArray.json(): JsonObject = Json.parseToJsonElement(decodeToString()).jsonObject

private const val FOOD_COLUMNS =
    "id, name, base, barcode, energy, protein, carbs, fat, fiber, salt, sugar, free_sugar, origin, " +
        "created_at, updated_at, archived_at"

private const val MEAL_COLUMNS = "id, name, created_at, updated_at, archived_at"

/** The values of a profile row that was never written to. */
private val DEFAULT_PROFILE = listOf("1", null, null, null, null, "SYSTEM", null)

/**
 * Everything the database holds that a backup covers: not the ids of the ingredients, nor the normalized names,
 * which are computed again, nor whether a default profile has its row.
 */
internal suspend fun FoodStore.everything(): List<List<List<String?>>> =
    listOf(
        rows(table = "profile") - setOf(DEFAULT_PROFILE),
        rows(FOOD_COLUMNS),
        rows(MEAL_COLUMNS, "saved_meal"),
        rows(table = "saved_meal_item").map { it.drop(1) }.sortedBy { it.joinToString() },
    )

/** The stored normalized name of each food and meal, against the one of its name. */
internal suspend fun FoodStore.assertNamesAreNormalized() =
    listOf("food", "saved_meal").forEach { table ->
        rows("name, normalized_name", table).forEach { (name, normalized) ->
            assertEquals(normalizeName(requireNotNull(name)), normalized)
        }
    }

private object Backups
