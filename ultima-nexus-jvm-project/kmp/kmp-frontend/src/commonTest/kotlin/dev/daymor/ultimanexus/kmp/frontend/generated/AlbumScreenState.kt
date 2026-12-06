/*
 * Copyright (C) 2026 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.daymor.ultimanexus.kmp.frontend.generated

import dev.daymor.ultimanexus.kmp.client.KmpClientException
import dev.daymor.ultimanexus.kmp.client.KmpStoredFile
import dev.daymor.ultimanexus.kmp.frontend.FieldError
import dev.daymor.ultimanexus.kmp.frontend.FilePicker
import dev.daymor.ultimanexus.kmp.frontend.FileState
import dev.daymor.ultimanexus.kmp.frontend.LoadState
import dev.daymor.ultimanexus.kmp.frontend.toLoadState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the Album screen is currently showing. */
public data class AlbumUiState(
    val items: List<AlbumResponse> = emptyList(),
    val selected: AlbumResponse? = null,
    val editing: kotlin.String? = null,
    val load: LoadState = LoadState.Idle,
    val saving: Boolean = false,
    val files: List<KmpStoredFile> = emptyList(),
    val fileState: FileState = FileState.Idle,
    val form: AlbumFormState = AlbumFormState(),
)

/**
 * The editable form backing the Album create-and-edit screen.
 *
 * Holds what was typed rather than what it parses to, so a partially entered value survives a recomposition. Do not
 * edit; regenerated on every build.
 */
public data class AlbumFormState(val title: kotlin.String = "", val submitted: kotlin.Boolean = false) {

    public val titleValue: kotlin.String?
        get() = title

    public val errors: Map<kotlin.String, FieldError> = buildMap {
        if (submitted && title.isBlank()) put("title", FieldError.REQUIRED)
    }

    public val isValid: kotlin.Boolean = errors.isEmpty()
}

/**
 * Presentation state holder for `Album`.
 *
 * Do not edit; regenerated on every build.
 */
public class AlbumScreenState(private val client: AlbumClient, private val scope: CoroutineScope) {

    private val mutableState = MutableStateFlow(AlbumUiState())

    public val state: StateFlow<AlbumUiState> = mutableState.asStateFlow()

    // Reads share one job so a newer read cancels the one it supersedes — otherwise two
    // racing refreshes could land out of order and leave stale rows on screen as the
    // latest. Writes are deliberately not cancelled: a submit abandoned mid-flight could
    // leave the server holding a change the screen no longer reports.
    private var reading: Job? = null

    public fun refresh() {
        read {
            val items = client.findAll()
            mutableState.update { it.copy(items = items, load = LoadState.Idle) }
        }
    }

    public fun select(id: kotlin.String) {
        read {
            val selected = client.findById(id)
            mutableState.update { it.copy(selected = selected, load = LoadState.Idle) }
        }
    }

    public fun clearSelection() {
        mutableState.update { it.copy(selected = null) }
    }

    // Renders the loaded row back into the form, so submitting replaces the record
    // rather than creating a copy of it.
    public fun edit(id: kotlin.String) {
        read {
            val item = client.findById(id)
            if (item == null) {
                mutableState.update { it.copy(load = LoadState.Idle) }
                return@read
            }
            val form = AlbumFormState(title = item.title.orEmpty())
            mutableState.update { it.copy(editing = id, form = form, load = LoadState.Idle) }
        }
    }

    public fun editTitle(value: kotlin.String) {
        mutableState.update { it.copy(form = it.form.copy(title = value)) }
    }

    public fun submit(onSuccess: (AlbumResponse?) -> Unit = {}) {
        // Validity is read from the form as it will be AFTER submitting, because a
        // required-field error is deliberately withheld until then: checking the
        // pre-submit form would find an untouched form valid and send it.
        mutableState.update { it.copy(form = it.form.copy(submitted = true)) }
        val current = mutableState.value
        val form = current.form

        // A save already in flight refuses a second one: a double tap would otherwise
        // send the same create twice, and the server would honour both.
        if (!form.isValid || current.saving) {
            return
        }
        mutableState.update { it.copy(saving = true) }
        // onSuccess runs only after the write landed, so a screen can navigate away on
        // it without abandoning a form that was invalid or a save that failed. It is
        // handed the row the server returned, so a caller can go on to use the record
        // it just made; null when the server answered without a body.
        scope.launch {
            try {
                val request = AlbumResponse(title = form.titleValue)
                val editing = current.editing
                val saved =
                    if (editing == null) {
                        client.save(request)
                    } else {
                        client.updateById(editing, request)
                    }
                mutableState.update {
                    it.copy(form = AlbumFormState(), editing = null, load = LoadState.Idle, saving = false)
                }
                refresh()
                onSuccess(saved)
            } catch (failure: KmpClientException) {
                mutableState.update { it.copy(load = failure.toLoadState(), saving = false) }
            }
        }
    }

    public fun delete(id: kotlin.String) {
        scope.launch {
            try {
                client.deleteById(id)
                mutableState.update { it.copy(selected = null) }
                refresh()
            } catch (failure: KmpClientException) {
                mutableState.update { it.copy(load = failure.toLoadState()) }
            }
        }
    }

    public fun loadFiles(id: kotlin.String) {
        scope.launch {
            try {
                val listed = client.listFiles(id)
                mutableState.update { it.copy(files = listed, fileState = FileState.Idle) }
            } catch (failure: KmpClientException) {
                mutableState.update { it.copy(fileState = FileState.Failed(failure.failure)) }
            }
        }
    }

    // The picker runs before the busy state is set: a dismissed chooser must leave the
    // screen exactly as it was, not flash a spinner for an upload that never started.
    public fun attachFile(id: kotlin.String, picker: FilePicker) {
        scope.launch {
            val chosen = picker.pick(ACCEPTED_CONTENT_TYPES) ?: return@launch
            mutableState.update { it.copy(fileState = FileState.Busy) }
            try {
                client.uploadFile(id, chosen)
                loadFiles(id)
            } catch (failure: KmpClientException) {
                mutableState.update { it.copy(fileState = FileState.Failed(failure.failure)) }
            }
        }
    }

    public fun removeFile(id: kotlin.String, fileId: kotlin.String) {
        mutableState.update { it.copy(fileState = FileState.Busy) }
        scope.launch {
            try {
                client.deleteFile(id, fileId)
                loadFiles(id)
            } catch (failure: KmpClientException) {
                mutableState.update { it.copy(fileState = FileState.Failed(failure.failure)) }
            }
        }
    }

    public companion object {

        /** The media types the picker offers; empty offers any. */
        public val ACCEPTED_CONTENT_TYPES: List<kotlin.String> = listOf("audio/mpeg", "image/jpeg")
    }

    // Every read shares one shape: mark the load in flight, run the call off the caller's
    // thread, apply the result through update so edits made meanwhile survive, and turn a
    // transport failure into state rather than letting it escape into a composition that
    // has no way to catch it.
    private fun read(call: suspend () -> Unit) {
        reading?.cancel()
        reading =
            scope.launch {
                mutableState.update { it.copy(load = LoadState.Loading) }
                try {
                    call()
                } catch (failure: KmpClientException) {
                    mutableState.update { it.copy(load = failure.toLoadState()) }
                }
            }
    }
}
