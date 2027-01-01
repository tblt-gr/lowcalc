package io.github.tbltgr.lowcalc.feature.settings

import android.util.Log
import androidx.core.net.toUri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tbltgr.lowcalc.core.domain.importing.CsvResult
import io.github.tbltgr.lowcalc.core.domain.importing.planImport
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

// Long enough to keep the subscription through a rotation.
private const val STOP_TIMEOUT_MILLIS = 5_000L
private const val TAG = "ImportViewModel"

// Kept if the process dies, as the argument of the destination is.
private const val DUPLICATES = "duplicates"

/** The argument of the destination: the picked document, as a text. */
const val IMPORT_DOCUMENT = "document"

private data class Progress(
    val writing: Boolean = false,
    val changes: Int = 0,
    val done: Boolean = false,
)

@HiltViewModel
class ImportViewModel
    @Inject
    constructor(
        private val imports: FoodImports,
        private val operations: DataOperations,
        private val savedState: SavedStateHandle,
    ) : ViewModel() {
        // Read again after the death of the process, rather than kept.
        private val file = MutableStateFlow<CsvResult?>(null)
        private val progress = MutableStateFlow(Progress())

        // Subscribed again after each change found on confirmation, so that the preview is that of the foods.
        @OptIn(ExperimentalCoroutinesApi::class)
        private val foods = progress.map { it.changes }.distinctUntilChanged().flatMapLatest { imports.existing() }

        private val content: Flow<ImportContent> =
            combine(file, foods, savedState.getStateFlow(DUPLICATES, false)) { file, foods, duplicates ->
                when (file) {
                    null -> ImportContent.Reading
                    is CsvResult.Refused -> ImportContent.Refused(file)
                    is CsvResult.Rows -> ImportContent.Ready(ImportPreview(planImport(file.rows, foods), duplicates))
                }
            }.flowOn(imports.dispatcher)
                .catch { cause ->
                    Log.e(TAG, "The foods cannot be read", cause)
                    emit(ImportContent.Unavailable)
                }

        val state: StateFlow<ImportUiState> =
            combine(content, progress, operations.state) { content, progress, data ->
                ImportUiState(
                    content = content,
                    writing = progress.writing,
                    busy = !progress.writing && data.step != DataStep.Idle,
                    changes = progress.changes,
                    done = progress.done,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ImportUiState())

        init {
            val document = requireNotNull(savedState.get<String>(IMPORT_DOCUMENT)).toUri()
            viewModelScope.launch { file.value = imports.read(document) }
        }

        fun includeDuplicates(include: Boolean) {
            savedState[DUPLICATES] = include
        }

        /** Adds what the preview shows, unless the foods have changed since: then the preview is redone. */
        fun confirm() {
            val preview = (state.value.content as? ImportContent.Ready)?.preview ?: return
            val rows = (file.value as? CsvResult.Rows)?.rows ?: return
            if (progress.value.writing || preview.imported.isEmpty()) return
            progress.update { it.copy(writing = true) }
            // In the scope of no screen: leaving this one does not cancel what was confirmed.
            val started =
                operations.import {
                    var changed = false
                    try {
                        changed = imports.plan(rows) != preview.plan
                        if (changed) {
                            0
                        } else {
                            imports.add(preview.plan.drafts(preview.includeDuplicates))
                            preview.imported.size
                        }
                    } finally {
                        progress.update {
                            if (changed) it.copy(writing = false, changes = it.changes + 1) else it.copy(done = true)
                        }
                    }
                }
            if (!started) progress.update { it.copy(writing = false) }
        }
    }
