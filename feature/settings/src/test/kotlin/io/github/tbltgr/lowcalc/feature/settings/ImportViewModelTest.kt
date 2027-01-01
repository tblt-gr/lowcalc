package io.github.tbltgr.lowcalc.feature.settings

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import io.github.tbltgr.lowcalc.core.domain.importing.CsvResult
import io.github.tbltgr.lowcalc.core.domain.importing.MAX_CSV_BYTES
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.io.InputStream

// Two new foods, one whose name an archived food has, and one line that cannot be taken.
private const val FILE = "nom;base\nPain;100g\nRiz;100g\nSel;100g\nLait;sac\n"

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ImportViewModelTest {
    private val documents = FakeDocuments().apply { put(FILE) }
    private val foods = FakeFoodStore(storedFood("Sel", archived = true))
    private val importer = FakeImporter(foods)
    private val backups = FakeBackupRepository()
    private lateinit var operations: DataOperations
    private var files: BackupFiles = documents

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun saved() = SavedStateHandle(mapOf(IMPORT_DOCUMENT to PICKED_DOCUMENT.toString()))

    private fun TestScope.viewModel(saved: SavedStateHandle = saved()): ImportViewModel {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        if (!::operations.isInitialized) {
            operations = DataOperations(backups, documents, CoroutineScope(dispatcher), dispatcher)
        }
        val viewModel = ImportViewModel(FoodImports(files, foods, importer, dispatcher), operations, saved)
        backgroundScope.launch(dispatcher) { viewModel.state.collect() }
        return viewModel
    }

    private val ImportViewModel.preview
        get() = (state.value.content as ImportContent.Ready).preview

    private val ImportViewModel.names get() = preview.imported.map { it.draft.name }

    private val data get() = operations.state.value

    // What the system hands to the next process: the saved values, not the objects.
    private fun SavedStateHandle.afterProcessDeath() = SavedStateHandle(keys().associateWith { get<Any>(it) })

    @Test
    fun theFileIsPreviewedAgainstEveryFoodAndNothingIsAdded() =
        runTest {
            val viewModel = viewModel()

            assertEquals(listOf("Pain", "Riz"), viewModel.names)
            assertEquals(
                listOf(4),
                viewModel.preview.plan.duplicates
                    .map { it.line },
            )
            assertEquals(
                listOf(5),
                viewModel.preview.plan.rejected
                    .map { it.line },
            )
            assertEquals(listOf(2, 3), viewModel.preview.incomplete.map { it.line })
            assertTrue(importer.imports.isEmpty())
        }

    @Test
    fun theChoiceOfTheDuplicatesSurvivesTheDeathOfTheProcess() =
        runTest {
            val saved = saved()
            viewModel(saved).includeDuplicates(true)

            val back = viewModel(saved.afterProcessDeath())

            assertEquals(listOf("Pain", "Riz", "Sel"), back.names)
            assertTrue(importer.imports.isEmpty())
        }

    @Test
    fun aDocumentThatCannotBeReadIsAnUnreadableFile() =
        runTest {
            documents.openFailure = SecurityException("the grant is gone")

            val viewModel = viewModel()

            assertEquals(ImportContent.Refused(CsvResult.Unreadable), viewModel.state.value.content)
        }

    // The limit applies while reading: a document that never ends is not read to its end.
    @Test
    fun aDocumentTooBigIsNotReadWhole() =
        runTest {
            var read = 0
            val endless =
                object : InputStream() {
                    override fun read(): Int {
                        if (++read > MAX_CSV_BYTES + 1) throw IOException("read too far")
                        return 'a'.code
                    }
                }
            files =
                object : BackupFiles by documents {
                    override fun openToRead(document: android.net.Uri) = endless
                }

            val viewModel = viewModel()

            assertEquals(ImportContent.Refused(CsvResult.TooBig), viewModel.state.value.content)
        }

    @Test
    fun foodsThatCannotBeReadLeaveNothingToConfirm() =
        runTest {
            foods.readFailure = IOException("damaged")

            val viewModel = viewModel()

            assertEquals(ImportContent.Unavailable, viewModel.state.value.content)
        }

    @Test
    fun confirmingAddsWhatThePreviewSaysAndSaysHowMany() =
        runTest {
            val viewModel = viewModel()

            viewModel.confirm()

            assertEquals(listOf("Pain", "Riz"), importer.imports.single().map { it.name })
            assertTrue(viewModel.state.value.done)
            assertEquals(DataOutcome.IMPORTED, data.outcome)
            assertEquals(2, data.imported)
        }

    @Test
    fun confirmingWithTheDuplicatesAddsThemAndCountsThem() =
        runTest {
            val viewModel = viewModel()
            viewModel.includeDuplicates(true)

            viewModel.confirm()

            assertEquals(listOf("Pain", "Riz", "Sel"), importer.imports.single().map { it.name })
            assertEquals(DataOutcome.IMPORTED, data.outcome)
            assertEquals(3, data.imported)
        }

    @Test
    fun aSecondConfirmationDoesNothing() =
        runTest {
            importer.gate = CompletableDeferred()
            val viewModel = viewModel()

            viewModel.confirm()
            viewModel.confirm()

            assertTrue(viewModel.state.value.writing)
            assertEquals(DataStep.Importing, data.step)
            importer.gate?.complete(Unit)
            assertEquals(1, importer.imports.size)
        }

    @Test
    fun foodsThatChangedSinceThePreviewAreShownAgainAndNothingIsAdded() =
        runTest {
            val viewModel = viewModel()
            foods.unseen = listOf(storedFood("Riz"))

            viewModel.confirm()

            assertTrue(importer.imports.isEmpty())
            assertEquals(1, viewModel.state.value.changes)
            assertEquals(listOf("Pain"), viewModel.names)
            assertFalse(viewModel.state.value.done)
            assertFalse(viewModel.state.value.writing)
            assertEquals(DataStep.Idle, data.step)
            assertEquals(null, data.outcome)

            // What is now on screen is what is added.
            viewModel.confirm()
            assertEquals(listOf("Pain"), importer.imports.single().map { it.name })
        }

    @Test
    fun aFailedImportIsSaid() =
        runTest {
            importer.failure = IllegalStateException("A barcode was taken")
            val viewModel = viewModel()

            viewModel.confirm()

            assertTrue(viewModel.state.value.done)
            assertEquals(DataOutcome.IMPORT_FAILED, data.outcome)
        }

    @Test
    fun leavingTheScreenDoesNotCancelAConfirmedImport() =
        runTest {
            importer.gate = CompletableDeferred()
            val store = ViewModelStore()
            val viewModel = viewModel().also { store.put("import", it) }
            viewModel.confirm()

            store.clear()
            importer.gate?.complete(Unit)

            // The food that was there, and the two of the file.
            assertEquals(3, foods.stored.value.size)
            assertEquals(DataOutcome.IMPORTED, data.outcome)
        }

    @Test
    fun nothingIsImportedWhileAnExportRuns() =
        runTest {
            backups.exportGate = CompletableDeferred()
            val viewModel = viewModel()
            operations.export(PICKED_DOCUMENT)

            viewModel.confirm()

            assertTrue(viewModel.state.value.busy)
            assertFalse(viewModel.state.value.writing)
            assertTrue(importer.imports.isEmpty())
        }

    @Test
    fun nothingElseStartsWhileAnImportRuns() =
        runTest {
            importer.gate = CompletableDeferred()
            val viewModel = viewModel()
            viewModel.confirm()

            operations.export(PICKED_DOCUMENT)
            operations.read(PICKED_DOCUMENT)

            assertEquals(0, backups.exports)
            assertEquals(DataStep.Importing, data.step)
        }

    @Test
    fun nothingNewCannotBeConfirmed() =
        runTest {
            documents.put("nom;base\nSel;100g\n")
            val viewModel = viewModel()

            viewModel.confirm()

            assertTrue(importer.imports.isEmpty())
            assertFalse(viewModel.state.value.done)
        }
}
