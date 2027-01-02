package io.github.tbltgr.lowcalc.core.domain.settings

import io.github.tbltgr.lowcalc.core.domain.goal.BodyProfile
import kotlinx.coroutines.flow.Flow

interface ProfileRepository {
    val themeMode: Flow<ThemeMode>

    /** `null` until complete body data within the domain bounds is stored. */
    val body: Flow<BodyProfile?>

    suspend fun setThemeMode(mode: ThemeMode)

    /**
     * In one transaction, stores [body] and, when a goal is followed, updates the targets of today and of the later
     * days already stored, never those of a past day. A followed goal that [body] makes not feasible stays followed,
     * with a carbs target of 0.
     */
    suspend fun setBody(body: BodyProfile)
}
