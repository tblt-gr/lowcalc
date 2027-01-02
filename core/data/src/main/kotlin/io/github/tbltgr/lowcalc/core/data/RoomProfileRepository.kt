package io.github.tbltgr.lowcalc.core.data

import androidx.room3.withWriteTransaction
import io.github.tbltgr.lowcalc.core.data.db.LowCalcDatabase
import io.github.tbltgr.lowcalc.core.data.db.ProfileDao
import io.github.tbltgr.lowcalc.core.data.db.ProfileEntity
import io.github.tbltgr.lowcalc.core.data.db.updateDaysFromToday
import io.github.tbltgr.lowcalc.core.domain.day.Today
import io.github.tbltgr.lowcalc.core.domain.goal.BodyProfile
import io.github.tbltgr.lowcalc.core.domain.settings.ProfileRepository
import io.github.tbltgr.lowcalc.core.domain.settings.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal class RoomProfileRepository(
    private val database: LowCalcDatabase,
    private val today: Today,
    private val dao: ProfileDao = database.profileDao(),
) : ProfileRepository {
    // Every write of the row notifies both flows: each one only emits its own changes.
    override val themeMode: Flow<ThemeMode> =
        dao
            .profile()
            .map { row -> ThemeMode.entries.find { it.name == row?.themeMode } ?: ThemeMode.SYSTEM }
            .distinctUntilChanged()

    override val body: Flow<BodyProfile?> = dao.profile().map { it?.toBody() }.distinctUntilChanged()

    override suspend fun setThemeMode(mode: ThemeMode) = dao.setThemeMode(mode.name)

    override suspend fun setBody(body: BodyProfile) =
        database.withWriteTransaction {
            dao.setBody(body.weightKg, body.bodyFat, body.targetBodyFat, body.activity)
            database.goalDao().updateDaysFromToday(today)
        }
}

/** Null for a row that is incomplete or outside the domain bounds: it must not stop the app from starting. */
internal fun ProfileEntity.toBody(): BodyProfile? {
    if (weightKg == null || bodyFat == null || targetBodyFat == null || activity == null) return null
    return try {
        BodyProfile(weightKg, bodyFat, targetBodyFat, activity)
    } catch (_: IllegalArgumentException) {
        null
    }
}
