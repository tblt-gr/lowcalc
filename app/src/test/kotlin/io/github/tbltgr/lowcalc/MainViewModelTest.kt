package io.github.tbltgr.lowcalc

import io.github.tbltgr.lowcalc.core.domain.settings.ProfileRepository
import io.github.tbltgr.lowcalc.core.domain.settings.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class MainViewModelTest {
    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun nothingIsKnownBeforeTheRepositoryAnswers() {
        assertEquals(MainUiState.Loading, MainViewModel(FakeProfileRepository(mode = null)).state.value)
    }

    @Test
    fun theStoredThemeIsReady() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = MainViewModel(FakeProfileRepository(ThemeMode.DARK))
            viewModel.state.launchIn(backgroundScope)

            assertEquals(MainUiState.Ready(ThemeMode.DARK), viewModel.state.value)
        }

    @Test
    fun aFailedReadIsSaidAndNoThemeIsMadeUp() =
        runTest(UnconfinedTestDispatcher()) {
            val damaged =
                object : ProfileRepository by FakeProfileRepository() {
                    override val themeMode: Flow<ThemeMode> = flow { error("damaged database") }
                }
            val viewModel = MainViewModel(damaged)
            viewModel.state.launchIn(backgroundScope)

            assertEquals(MainUiState.Unreadable, viewModel.state.value)
        }

    @Test
    fun comingBackReadsAgainAfterAFailedRead() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = MainViewModel(failingOnce())
            val onScreen = viewModel.state.launchIn(backgroundScope)
            assertEquals(MainUiState.Unreadable, viewModel.state.value)

            onScreen.cancel()
            advanceTimeBy(AWAY_MILLIS)
            viewModel.state.launchIn(backgroundScope)

            assertEquals(MainUiState.Ready(ThemeMode.DARK), viewModel.state.value)
        }

    // The activity stops collecting for a moment only, and its successor starts from the state.
    @Test
    fun aRotationKeepsTheStateAndReadsNothingAgain() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = MainViewModel(failingOnce())
            val before = viewModel.state.launchIn(backgroundScope)

            before.cancel()
            advanceTimeBy(ROTATION_MILLIS)
            assertEquals(MainUiState.Unreadable, viewModel.state.value)
            viewModel.state.launchIn(backgroundScope)

            assertEquals(MainUiState.Unreadable, viewModel.state.value)
        }

    private fun failingOnce() =
        object : ProfileRepository by FakeProfileRepository() {
            private var reads = 0
            override val themeMode: Flow<ThemeMode> =
                flow {
                    check(reads++ > 0) { "busy database" }
                    emit(ThemeMode.DARK)
                }
        }

    private companion object {
        const val ROTATION_MILLIS = 1_000L
        const val AWAY_MILLIS = 60_000L
    }
}
