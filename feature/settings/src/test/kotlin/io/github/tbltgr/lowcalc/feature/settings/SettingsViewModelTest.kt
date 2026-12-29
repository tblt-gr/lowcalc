package io.github.tbltgr.lowcalc.feature.settings

import android.database.SQLException
import io.github.tbltgr.lowcalc.core.domain.goal.BodyProfile
import io.github.tbltgr.lowcalc.core.domain.settings.ProfileRepository
import io.github.tbltgr.lowcalc.core.domain.settings.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SettingsViewModelTest {
    /** Answers nothing until a mode is stored, like a database that has not replied yet. */
    private class FakeProfileRepository : ProfileRepository {
        val stored = MutableStateFlow<ThemeMode?>(null)
        var writeFailure: Throwable? = null
        override val themeMode: Flow<ThemeMode> = stored.filterNotNull()
        override val body: Flow<BodyProfile?> = MutableStateFlow(null)

        override suspend fun setThemeMode(mode: ThemeMode) {
            writeFailure?.let { throw it }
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
    fun theStateIsLoadingBeforeTheRepositoryAnswers() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = SettingsViewModel(repository)
            viewModel.state.launchIn(backgroundScope)

            assertEquals(SettingsUiState.Loading, viewModel.state.value)
        }

    @Test
    fun theStateShowsTheStoredTheme() =
        runTest(UnconfinedTestDispatcher()) {
            repository.stored.value = ThemeMode.LIGHT
            val viewModel = SettingsViewModel(repository)
            viewModel.state.launchIn(backgroundScope)

            assertEquals(SettingsUiState.Ready(ThemeMode.LIGHT), viewModel.state.value)
        }

    @Test
    fun choosingDarkWritesItAndTheStateReflectsIt() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = readyViewModel(backgroundScope)

            viewModel.selectTheme(ThemeMode.DARK)

            assertEquals(ThemeMode.DARK, repository.stored.value)
            assertEquals(SettingsUiState.Ready(ThemeMode.DARK), viewModel.state.value)
        }

    @Test
    fun aFailedWriteIsSaidAndLoggedAndKeepsTheStoredChoice() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = readyViewModel(backgroundScope)
            repository.writeFailure = SQLException("disk is full")

            viewModel.selectTheme(ThemeMode.DARK)

            assertEquals(SettingsUiState.Ready(ThemeMode.SYSTEM, saveFailed = true), viewModel.state.value)
            assertEquals(
                "disk is full",
                ShadowLog
                    .getLogsForTag(TAG)
                    .single()
                    .throwable.message,
            )
        }

    @Test
    fun theNextSuccessfulWriteClearsTheFailure() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = readyViewModel(backgroundScope)
            repository.writeFailure = SQLException("disk is full")
            viewModel.selectTheme(ThemeMode.DARK)
            repository.writeFailure = null

            viewModel.selectTheme(ThemeMode.LIGHT)

            assertEquals(SettingsUiState.Ready(ThemeMode.LIGHT), viewModel.state.value)
        }

    // The message is announced when it appears: it has to go between two failures.
    @Test
    fun aSecondFailureInARowIsSaidAgain() =
        runTest(UnconfinedTestDispatcher()) {
            repository.stored.value = ThemeMode.SYSTEM
            val full =
                object : ProfileRepository by repository {
                    override suspend fun setThemeMode(mode: ThemeMode) {
                        delay(WRITE_MILLIS)
                        throw SQLException("disk is full")
                    }
                }
            val viewModel = SettingsViewModel(full)
            val states = mutableListOf<SettingsUiState>()
            viewModel.state.onEach { states += it }.launchIn(backgroundScope)

            repeat(2) {
                viewModel.selectTheme(ThemeMode.DARK)
                advanceUntilIdle()
            }

            val stored = SettingsUiState.Ready(ThemeMode.SYSTEM)
            val failed = stored.copy(saveFailed = true)
            assertEquals(listOf(SettingsUiState.Loading, stored, failed, stored, failed), states)
        }

    @Test
    fun aWriteThatSucceedsAfterAFailedOneClearsTheFailure() =
        runTest(UnconfinedTestDispatcher()) {
            repository.stored.value = ThemeMode.SYSTEM
            val failingFirst =
                object : ProfileRepository by repository {
                    override suspend fun setThemeMode(mode: ThemeMode) {
                        delay(WRITE_MILLIS)
                        if (mode == ThemeMode.DARK) throw SQLException("disk is full")
                        delay(WRITE_MILLIS)
                        repository.setThemeMode(mode)
                    }
                }
            val viewModel = SettingsViewModel(failingFirst)
            viewModel.state.launchIn(backgroundScope)

            viewModel.selectTheme(ThemeMode.DARK)
            viewModel.selectTheme(ThemeMode.LIGHT)
            advanceUntilIdle()

            assertEquals(SettingsUiState.Ready(ThemeMode.LIGHT), viewModel.state.value)
        }

    @Test
    fun anErrorThatIsNotTheDatabasesIsNotSwallowed() {
        repository.writeFailure = IllegalStateException("a bug")

        // runTest fails with whatever escapes a coroutine while it runs.
        val escaped =
            assertThrows(IllegalStateException::class.java) {
                runTest(UnconfinedTestDispatcher()) {
                    SettingsViewModel(repository).selectTheme(ThemeMode.DARK)
                }
            }

        assertEquals("a bug", escaped.message)
    }

    @Test
    fun aFailedReadIsSaidAndLogged() =
        runTest(UnconfinedTestDispatcher()) {
            val damaged =
                object : ProfileRepository by repository {
                    override val themeMode: Flow<ThemeMode> = flow { error("damaged database") }
                }
            val viewModel = SettingsViewModel(damaged)
            viewModel.state.launchIn(backgroundScope)

            assertEquals(SettingsUiState.Unreadable, viewModel.state.value)
            assertEquals(
                "damaged database",
                ShadowLog
                    .getLogsForTag(TAG)
                    .single()
                    .throwable.message,
            )
        }

    private fun readyViewModel(scope: CoroutineScope): SettingsViewModel {
        repository.stored.value = ThemeMode.SYSTEM
        return SettingsViewModel(repository).also { it.state.launchIn(scope) }
    }

    private companion object {
        const val TAG = "SettingsViewModel"
        const val WRITE_MILLIS = 10L
    }
}
