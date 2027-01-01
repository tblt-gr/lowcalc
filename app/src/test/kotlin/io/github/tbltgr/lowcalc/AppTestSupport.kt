package io.github.tbltgr.lowcalc

import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.lifecycle.SavedStateHandle
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.food.FoodDraft
import io.github.tbltgr.lowcalc.core.domain.food.FoodRepository
import io.github.tbltgr.lowcalc.core.domain.food.SaveFoodResult
import io.github.tbltgr.lowcalc.core.domain.goal.BodyProfile
import io.github.tbltgr.lowcalc.core.domain.settings.ProfileRepository
import io.github.tbltgr.lowcalc.core.domain.settings.ThemeMode
import io.github.tbltgr.lowcalc.feature.foods.FoodsRoute
import io.github.tbltgr.lowcalc.feature.foods.FoodsViewModel
import io.github.tbltgr.lowcalc.feature.meals.MealsRoute
import io.github.tbltgr.lowcalc.feature.meals.MealsViewModel
import io.github.tbltgr.lowcalc.feature.settings.DataRoute
import io.github.tbltgr.lowcalc.feature.settings.DataViewModel
import io.github.tbltgr.lowcalc.feature.settings.SettingsRoute
import io.github.tbltgr.lowcalc.feature.settings.SettingsViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import org.junit.rules.ExternalResource
import org.robolectric.Shadows.shadowOf
import java.time.Instant

internal const val TEST_VERSION = "9.9.9"

internal val isTab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

internal fun ComposeTestRule.tab(label: String): SemanticsNodeInteraction = onNode(hasText(label) and isTab)

internal class FakeProfileRepository(
    mode: ThemeMode? = ThemeMode.SYSTEM,
) : ProfileRepository {
    private val stored = MutableStateFlow(mode)
    override val themeMode: Flow<ThemeMode> = stored.filterNotNull()
    override val body: Flow<BodyProfile?> = MutableStateFlow(null)

    var writeFailure: RuntimeException? = null

    override suspend fun setThemeMode(mode: ThemeMode) {
        writeFailure?.let { throw it }
        stored.value = mode
    }

    override suspend fun setBody(body: BodyProfile) = error("Not used yet")
}

/** Holds [foods] in memory, for a test that shows the Aliments tab. */
internal class FakeFoodRepository(
    vararg foods: Food,
) : FoodRepository {
    private val stored = MutableStateFlow(foods.toList())

    override fun foods(query: String): Flow<List<Food>> =
        stored.map { all -> all.filter { it.archivedAt == null && query in it.name } }

    override suspend fun archive(id: Long) = setArchived(id, Instant.EPOCH)

    override suspend fun restore(id: Long) = setArchived(id, null)

    private fun setArchived(
        id: Long,
        at: Instant?,
    ) = stored.update { all -> all.map { if (it.id == id) it.copy(archivedAt = at) else it } }

    override fun archivedFoods(): Flow<List<Food>> = error("Not used yet")

    override suspend fun food(id: Long): Food? = error("Not used yet")

    override suspend fun foodByBarcode(barcode: String): Food? = error("Not used yet")

    override suspend fun isBaseLocked(id: Long): Boolean = error("Not used yet")

    override suspend fun save(
        id: Long?,
        draft: FoodDraft,
    ): SaveFoodResult = error("Not used yet")
}

/** The pages of the app, with the foods and the settings backed by a fake, and no saved meal. */
internal fun fakedPages(
    settings: SettingsViewModel,
    versionName: String = TEST_VERSION,
    foods: FoodsViewModel = FoodsViewModel(FakeFoodRepository(), SavedStateHandle()),
    meals: MealsViewModel = MealsViewModel(FakeSavedMealRepository(), SavedStateHandle()),
    data: DataViewModel = fakeData(),
): @Composable (
    Tab,
) -> Unit =
    { tab ->
        TabPage(
            tab = tab,
            navController = rememberNavController(),
            meals = { MealsRoute(viewModel = meals) },
            foods = { FoodsRoute(viewModel = foods) },
            settings = {
                SettingsRoute(
                    versionName = versionName,
                    data = { DataRoute(onOpenArchives = {}, onImport = {}, viewModel = data) },
                    viewModel = settings,
                )
            },
        )
    }

/**
 * Lets a test launch a bare [ComponentActivity]. An application module does not merge the test
 * manifest into its unit tests, and declaring the activity for debug would add it to the APK.
 * Runs before the rule that launches it.
 */
class BareActivityRule : ExternalResource() {
    override fun before() {
        val application = ApplicationProvider.getApplicationContext<android.app.Application>()
        shadowOf(application.packageManager)
            .addActivityIfNotPresent(ComponentName(application, ComponentActivity::class.java))
    }
}
