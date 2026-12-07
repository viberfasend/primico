package de.andi1984.cadence.ui

import de.andi1984.cadence.data.sync.CadenceSyncEngine
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The per-device settings the ViewModel passes through to its [FakeSettingsStore], read back the
 * way a screen reads them: off `state.settings`. Same arrangement as [CadenceViewModelCrudTest]
 * — a real repository over in-memory SQLite, the ViewModel on `backgroundScope` so its
 * never-ending collectors do not hold `runTest` open.
 */
class CadenceViewModelSettingsTest {

    private val stores = TestStores()
    private val settings = FakeSettingsStore()

    private fun TestScope.viewModel(): CadenceViewModel {
        val viewModel = CadenceViewModel(
            repository = stores.repository(),
            settingsStore = settings,
            reminderScheduler = RecordingReminderScheduler(),
            backupGateway = FakeBackupGateway(),
            attachmentOpener = RecordingAttachmentOpener(),
            weatherGateway = FakeWeatherGateway(),
            syncEngine = CadenceSyncEngine(FakeSyncStore(), backgroundScope),
            scope = backgroundScope,
        )
        backgroundScope.launch { viewModel.state.collect { } }
        runCurrent()
        return viewModel
    }

    @Test
    fun `setting the weekly goal updates state settings`() = runTest {
        val viewModel = viewModel()
        assertFalse(viewModel.state.value.settings.weeklyGoalEnabled)
        assertEquals(20, viewModel.state.value.settings.weeklyGoalPoints)

        viewModel.setWeeklyGoalEnabled(true)
        viewModel.setWeeklyGoalPoints(40)
        runCurrent()

        assertTrue(viewModel.state.value.settings.weeklyGoalEnabled)
        assertEquals(40, viewModel.state.value.settings.weeklyGoalPoints)

        // Clamped on write: the fake answers to the same range as the real stores.
        viewModel.setWeeklyGoalPoints(0)
        runCurrent()
        assertEquals(1, viewModel.state.value.settings.weeklyGoalPoints)
    }

    @Test
    fun `gift search sites default to null and round-trip through state`() = runTest {
        val viewModel = viewModel()
        // Null is "the app language's defaults", which is what a fresh install has.
        assertNull(viewModel.state.value.settings.giftSearchSites)

        viewModel.setGiftSearchSites(setOf("idealo", "check24"))
        runCurrent()
        assertEquals(setOf("idealo", "check24"), viewModel.state.value.settings.giftSearchSites)

        viewModel.setGiftSearchSites(null)
        runCurrent()
        assertNull(viewModel.state.value.settings.giftSearchSites)
    }
}
