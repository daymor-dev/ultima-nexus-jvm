/*
 * Copyright (C) 2025 daymor.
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

package dev.daymor.ultimanexus.kmp.frontend

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * A scope for work that must finish even though the screen that started it has gone.
 *
 * `rememberCoroutineScope()` is cancelled the moment its composition leaves, so a save that navigates away on success
 * cancels its own upload: the record lands, the attachment never does, and the form reported success. Anything whose
 * completion the person has already been told about therefore has to run somewhere the navigation cannot reach.
 *
 * The scope is deliberately not process-global. It is cancelled by [dispose] when the host that owns it leaves for
 * good, so a save in flight survives the navigation it triggers while a genuinely abandoned one does not leak. It must
 * be remembered *above* the navigation graph ([rememberOutlivingScope] in the root composable), never inside the
 * destination that submits: a scope remembered there is disposed by the same `popBackStack()` the save performs, which
 * is the defect this type exists to remove.
 *
 * Work is supervised: one submission failing does not cancel another still running. A failure other than cancellation
 * reaches [onFailure] when one is given, and the context's exception handler otherwise -- it is never swallowed here,
 * because work nobody is waiting on is exactly where a swallowed failure goes unseen.
 *
 * ```kotlin
 * val saves = rememberOutlivingScope()
 * NavHost(...) { composable("editor") { Editor(onSave = { draft -> saves.submit { repository.save(draft) } }) } }
 * ```
 *
 * @param context added to the scope: a dispatcher (the default is the common background one), an exception handler, a
 *   name. A [Job] in it is ignored in favour of the scope's own supervisor.
 * @param onFailure told of a failure other than cancellation, from the thread the work ran on.
 */
public class OutlivingScope(
    context: CoroutineContext = EmptyCoroutineContext,
    private val onFailure: ((Throwable) -> Unit)? = null,
) {

    private val scope = CoroutineScope(context + SupervisorJob())

    /** Whether the scope still accepts work, which is until [dispose]. */
    public val isActive: Boolean
        get() = scope.coroutineContext[Job]?.isActive == true

    /**
     * Runs [work] somewhere the submitting screen's composition cannot cancel.
     *
     * After [dispose] the returned job is already cancelled and [work] never runs: a host that has left for good has
     * nothing left to finish work for.
     *
     * @param work what to run.
     * @return the running work, to wait for or to cancel individually.
     */
    public fun submit(work: suspend CoroutineScope.() -> Unit): Job =
        scope.launch {
            try {
                work()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (@Suppress("TooGenericExceptionCaught") failure: Throwable) {
                if (onFailure == null) {
                    throw failure
                }
                onFailure.invoke(failure)
            }
        }

    /** Cancels everything still running, for a host that is leaving for good. Safe to call twice. */
    public fun dispose() {
        scope.cancel()
    }
}

/**
 * Remembers an [OutlivingScope] for as long as the calling composition lives.
 *
 * Call this *above* the navigation graph and pass the result down. Work submitted to it then outlives a navigation the
 * work itself triggers, because the scope belongs to the host rather than to the screen being left. It is cancelled
 * when the host leaves.
 *
 * @param context added to the scope; see [OutlivingScope].
 * @param onFailure told of a failure other than cancellation; see [OutlivingScope].
 * @return the remembered scope.
 */
@Composable
public fun rememberOutlivingScope(
    context: CoroutineContext = EmptyCoroutineContext,
    onFailure: ((Throwable) -> Unit)? = null,
): OutlivingScope {
    val outliving = remember { OutlivingScope(context, onFailure) }

    DisposableEffect(outliving) { onDispose { outliving.dispose() } }

    return outliving
}
