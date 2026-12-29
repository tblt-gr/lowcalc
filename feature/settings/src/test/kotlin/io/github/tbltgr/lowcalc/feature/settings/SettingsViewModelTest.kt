package io.github.tbltgr.lowcalc.feature.settings

import io.github.tbltgr.lowcalc.core.domain.goal.BodyProfile
import io.github.tbltgr.lowcalc.core.domain.settings.ProfileRepository
import io.github.tbltgr.lowcalc.core.domain.settings.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    /** Answers nothing until a mode is stored, like a database that has not replied yet. */
    private class FakeProfileRepository : ProfileRepository {
        val stored = MutableStateFlow<ThemeMode?>(null)
        override val themeMode: Flow<ThemeMode> = stored.filterNotNull()
        override val body: Flow<BodyProfile?> = MutableStateFlow(null)

        override suspend fun setThemeMode(mode: ThemeMode) {
            stored.value = mode
        }

        override suspend fun setBody(body: BodyProfile) = error("Not used by the settings")
    }

    private val repository = FakeProfileRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun nothingIsShownAsChosenBeforeTheRepositoryAnswers() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = SettingsViewModel(repository)
            viewModel.state.launchIn(backgroundScope)

            assertNull(viewModel.state.value)
        }

    @Test
    fun theStateShowsTheStoredTheme() =
        runTest(UnconfinedTestDispatcher()) {
            repository.stored.value = ThemeMode.LIGHT
            val viewModel = SettingsViewModel(repository)

            assertEquals(SettingsUiState(ThemeMode.LIGHT), viewModel.state.first { it != null })
        }

    @Test
    fun choosingDarkWritesItAndTheStateReflectsIt() =
        runTest(UnconfinedTestDispatcher()) {
            repository.stored.value = ThemeMode.SYSTEM
            val viewModel = SettingsViewModel(repository)
            viewModel.state.launchIn(backgroundScope)

            viewModel.selectTheme(ThemeMode.DARK)

            assertEquals(ThemeMode.DARK, repository.stored.value)
            assertEquals(SettingsUiState(ThemeMode.DARK), viewModel.state.value)
        }

    @Test
    fun aFailedReadShowsNoThemeAsChosen() =
        runTest(UnconfinedTestDispatcher()) {
            val damaged =
                object : ProfileRepository by repository {
                    override val themeMode: Flow<ThemeMode> = flow { error("damaged database") }
                }
            val viewModel = SettingsViewModel(damaged)
            viewModel.state.launchIn(backgroundScope)

            assertNull(viewModel.state.value)
        }
}
