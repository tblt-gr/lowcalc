package io.github.tbltgr.lowcalc

import io.github.tbltgr.lowcalc.core.domain.settings.ProfileRepository
import io.github.tbltgr.lowcalc.core.domain.settings.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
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
    fun theStoredThemeIsReady() {
        val state = MainViewModel(FakeProfileRepository(ThemeMode.DARK)).state.value

        assertEquals(MainUiState.Ready(ThemeMode.DARK), state)
    }

    @Test
    fun aFailedReadIsSaidAndNoThemeIsMadeUp() {
        val damaged =
            object : ProfileRepository by FakeProfileRepository() {
                override val themeMode: Flow<ThemeMode> = flow { error("damaged database") }
            }

        assertEquals(MainUiState.Unreadable, MainViewModel(damaged).state.value)
    }
}
