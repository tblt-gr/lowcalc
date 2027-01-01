package io.github.tbltgr.lowcalc.feature.settings

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

// The document whose backup is read or waits to be confirmed: what is kept if the process dies.
private const val PICKED = "picked"

@HiltViewModel
class DataViewModel
    @Inject
    constructor(
        private val operations: DataOperations,
        private val savedState: SavedStateHandle,
    ) : ViewModel() {
        val state: StateFlow<DataState> = operations.state

        init {
            // Read again rather than kept: what is confirmed is what the file holds now.
            savedState.get<Uri>(PICKED)?.let(operations::read)
            viewModelScope.launch {
                operations.state.collect { savedState[PICKED] = it.step.picked }
            }
        }

        fun open(source: Uri) = operations.read(source)

        fun export(destination: Uri) = operations.export(destination)

        fun confirmRestore() = operations.restore()

        fun dismissRestore() = operations.dismiss()

        fun fail(outcome: DataOutcome) = operations.fail(outcome)

        fun outcomeShown() = operations.shown()

        fun leave() = operations.left()
    }

private val DataStep.picked: Uri?
    get() =
        when (this) {
            is DataStep.Reading -> document

            is DataStep.Confirming -> document

            DataStep.Idle,
            DataStep.Exporting,
            DataStep.Restoring,
            DataStep.RestoringArchived,
            DataStep.Importing,
            -> null
        }
