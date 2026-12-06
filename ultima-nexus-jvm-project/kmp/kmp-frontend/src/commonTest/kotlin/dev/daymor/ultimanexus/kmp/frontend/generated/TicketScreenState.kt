package dev.daymor.ultimanexus.kmp.frontend.generated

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

/** What the Ticket screen is currently showing. */
public data class TicketUiState(
    val items: List<TicketResponse> = emptyList(),
    val selected: TicketResponse? = null,
    val editing: String? = null,
    val load: LoadState = LoadState.Idle,
    val saving: Boolean = false,
    val form: TicketFormState = TicketFormState(),
)

/**
 * The editable form backing the Ticket create-and-edit screen.
 *
 * Holds what was typed rather than what it parses to, so a partially entered
 * value survives a recomposition. Do not edit; regenerated on every build.
 */
public data class TicketFormState(
    val title: String = "",
    val priority: String = "",
    val urgent: Boolean = false,
    val submitted: Boolean = false,
) {

    public val titleValue: String? get() = title
    public val priorityValue: Int? get() = priority.toIntOrNull()
    public val urgentValue: Boolean get() = urgent

    public val errors: Map<String, FieldError> = buildMap {
        if (submitted && title.isBlank()) put("title", FieldError.REQUIRED)
        if (priority.isNotEmpty() && priorityValue == null) put("priority", FieldError.NOT_A_NUMBER)
    }

    public val isValid: Boolean = errors.isEmpty()
}

/**
 * Presentation state holder for `Ticket`.
 *
 * Do not edit; regenerated on every build.
 */
public class TicketScreenState(
    private val client: TicketClient,
    private val scope: CoroutineScope,
) {

    private val mutableState = MutableStateFlow(TicketUiState())

    public val state: StateFlow<TicketUiState> = mutableState.asStateFlow()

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
            val form = TicketFormState(
                title = item.title.orEmpty(),
                priority = item.priority?.toString().orEmpty(),
                urgent = item.urgent ?: false,
            )
            mutableState.update { it.copy(editing = id, form = form, load = LoadState.Idle) }
        }
    }

    public fun editTitle(value: String) {
        mutableState.update { it.copy(form = it.form.copy(title = value)) }
    }

    public fun editPriority(value: String) {
        mutableState.update { it.copy(form = it.form.copy(priority = value)) }
    }

    public fun editUrgent(value: Boolean) {
        mutableState.update { it.copy(form = it.form.copy(urgent = value)) }
    }

    public fun submit(onSuccess: (TicketResponse?) -> Unit = {}) {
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
                val request = TicketRequest(
                    title = form.titleValue,
                    priority = form.priorityValue,
                    urgent = form.urgentValue,
                )
                val editing = current.editing
                val saved = if (editing == null) {
                    client.save(request)
                } else {
                    client.updateById(editing, request)
                }
                mutableState.update {
                    it.copy(form = TicketFormState(), editing = null, load = LoadState.Idle, saving = false)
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
