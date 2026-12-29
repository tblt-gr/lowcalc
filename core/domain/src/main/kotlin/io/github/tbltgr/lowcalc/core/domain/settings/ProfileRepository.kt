package io.github.tbltgr.lowcalc.core.domain.settings

import io.github.tbltgr.lowcalc.core.domain.goal.BodyProfile
import kotlinx.coroutines.flow.Flow

interface ProfileRepository {
    val themeMode: Flow<ThemeMode>

    /** `null` until complete body data within the domain bounds is stored. */
    val body: Flow<BodyProfile?>

    suspend fun setThemeMode(mode: ThemeMode)

    suspend fun setBody(body: BodyProfile)
}
