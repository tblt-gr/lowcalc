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
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import io.github.tbltgr.lowcalc.core.domain.goal.BodyProfile
import io.github.tbltgr.lowcalc.core.domain.settings.ProfileRepository
import io.github.tbltgr.lowcalc.core.domain.settings.ThemeMode
import io.github.tbltgr.lowcalc.feature.settings.SettingsRoute
import io.github.tbltgr.lowcalc.feature.settings.SettingsViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import org.junit.rules.ExternalResource
import org.robolectric.Shadows.shadowOf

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

/** The pages of the app, with the settings backed by a fake. */
internal fun fakedPages(
    settings: SettingsViewModel,
    versionName: String = TEST_VERSION,
): @Composable (
    Tab,
) -> Unit =
    { tab ->
        TabPage(tab, rememberNavController(), settings = {
            SettingsRoute(versionName = versionName, viewModel = settings)
        })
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
