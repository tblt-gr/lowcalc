package io.github.tbltgr.lowcalc.core.data

import io.github.tbltgr.lowcalc.core.data.db.ProfileDao
import io.github.tbltgr.lowcalc.core.data.db.ProfileEntity
import io.github.tbltgr.lowcalc.core.domain.goal.BodyProfile
import io.github.tbltgr.lowcalc.core.domain.settings.ProfileRepository
import io.github.tbltgr.lowcalc.core.domain.settings.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal class RoomProfileRepository(
    private val dao: ProfileDao,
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
        dao.setBody(body.weightKg, body.bodyFat, body.targetBodyFat, body.activity)
}

/** Null for a row that is incomplete or outside the domain bounds: it must not stop the app from starting. */
private fun ProfileEntity.toBody(): BodyProfile? =
    runCatching {
        BodyProfile(
            weightKg = weightKg ?: return null,
            bodyFat = bodyFat ?: return null,
            targetBodyFat = targetBodyFat ?: return null,
            activity = activity ?: return null,
        )
    }.getOrNull()
