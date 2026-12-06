package dev.daymor.ultimanexus.kmp.frontend.shelf

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import dev.daymor.ultimanexus.kmp.client.KmpClientException
import dev.daymor.ultimanexus.kmp.frontend.FieldError
import dev.daymor.ultimanexus.kmp.frontend.LoadState
import dev.daymor.ultimanexus.kmp.frontend.toLoadState
import dev.daymor.ultimanexus.kmp.frontend.ChildrenEditorModel

/** What the Shelf screen is currently showing. */
public data class ShelfUiState(
    val items: List<ShelfEntity> = emptyList(),
    val selected: ShelfEntity? = null,
    val editing: String? = null,
    val load: LoadState = LoadState.Idle,
    val saving: Boolean = false,
    val booksEditor: ChildrenEditorModel = ChildrenEditorModel(),
    val form: ShelfFormState = ShelfFormState(),
)

/**
 * The editable form backing the Shelf create-and-edit screen.
 *
 * Holds what was typed rather than what it parses to, so a partially entered
 * value survives a recomposition. Do not edit; regenerated on every build.
 */
public data class ShelfFormState(
    val title: String = "",
    val submitted: Boolean = false,
) {

    public val titleValue: String? get() = title

    public val errors: Map<String, FieldError> = buildMap {
        if (submitted && title.isBlank()) put("title", FieldError.REQUIRED)
    }

    public val isValid: Boolean = errors.isEmpty()
}

/**
 * Presentation state holder for `Shelf`.
 *
 * Do not edit; regenerated on every build.
 */
public class ShelfScreenState(
    private val client: ShelfClient,
    private val scope: CoroutineScope,
) {

    private val mutableState = MutableStateFlow(ShelfUiState())

    public val state: StateFlow<ShelfUiState> = mutableState.asStateFlow()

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

    public fun select(id: String) {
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
    public fun edit(id: String) {
        read {
            val item = client.findById(id)
            if (item == null) {
                mutableState.update { it.copy(load = LoadState.Idle) }
                return@read
            }
            val form = ShelfFormState(
                title = item.title.orEmpty(),
            )
            mutableState.update { it.copy(editing = id, form = form, load = LoadState.Idle) }
        }
    }

    public fun editTitle(value: String) {
        mutableState.update { it.copy(form = it.form.copy(title = value)) }
    }

    public fun submit(onSuccess: (ShelfEntity?) -> Unit = {}) {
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
                val request = ShelfEntity(
                    title = form.titleValue,
                )
                val editing = current.editing
                val saved = if (editing == null) {
                    client.save(request)
                } else {
                    client.updateById(editing, request)
                }
                mutableState.update {
                    it.copy(form = ShelfFormState(), editing = null, load = LoadState.Idle, saving = false)
                }
                refresh()
                onSuccess(saved)
            } catch (failure: KmpClientException) {
                mutableState.update { it.copy(load = failure.toLoadState(), saving = false) }
            }
        }
    }

    public fun delete(id: String) {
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

    public fun loadBooksEditor(id: String) {
        mutableState.update { it.copy(booksEditor = it.booksEditor.loading()) }
        scope.launch {
            try {
                val editor = client.readBooksEditor(id)
                mutableState.update {
                    val shown = editor?.let { loaded -> it.booksEditor.replacedBy(loaded) }
                    it.copy(booksEditor = shown ?: ChildrenEditorModel())
                }
            } catch (failure: KmpClientException) {
                mutableState.update { it.copy(booksEditor = it.booksEditor.failed(failure.toLoadState())) }
            }
        }
    }

    public fun addBooksRow() {
        mutableState.update { it.copy(booksEditor = it.booksEditor.added()) }
    }

    public fun moveBooksRow(index: Int, step: Int) {
        mutableState.update { it.copy(booksEditor = it.booksEditor.moved(index, step)) }
    }

    public fun removeBooksRow(index: Int) {
        mutableState.update { it.copy(booksEditor = it.booksEditor.removed(index)) }
    }

    public fun editBooksCell(index: Int, name: String, text: String) {
        mutableState.update { it.copy(booksEditor = it.booksEditor.edited(index, name, text)) }
    }

    public fun saveBooksEditor(id: String) {
        val editor = mutableState.value.booksEditor
        if (!editor.canSave()) {
            return
        }
        mutableState.update { it.copy(booksEditor = it.booksEditor.storing()) }
        scope.launch {
            try {
                val stored = client.replaceBooksEditor(id, editor.rows)
                mutableState.update {
                    val kept = stored?.let { answer -> it.booksEditor.replacedBy(answer, stored = true) }
                    it.copy(booksEditor = kept ?: it.booksEditor.copy(saving = false))
                }
            } catch (failure: KmpClientException) {
                mutableState.update { it.copy(booksEditor = it.booksEditor.failed(failure.toLoadState())) }
            }
        }
    }

    // Every read shares one shape: mark the load in flight, run the call off the caller's
    // thread, apply the result through update so edits made meanwhile survive, and turn a
    // transport failure into state rather than letting it escape into a composition that
    // has no way to catch it.
    private fun read(call: suspend () -> Unit) {
        reading?.cancel()
        reading = scope.launch {
            mutableState.update { it.copy(load = LoadState.Loading) }
            try {
                call()
            } catch (failure: KmpClientException) {
                mutableState.update { it.copy(load = failure.toLoadState()) }
            }
        }
    }
}
