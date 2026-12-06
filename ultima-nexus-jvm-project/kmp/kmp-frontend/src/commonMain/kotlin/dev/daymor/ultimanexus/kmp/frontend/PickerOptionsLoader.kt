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

import dev.daymor.ultimanexus.kmp.client.KmpClientException
import dev.daymor.ultimanexus.kmp.client.KmpFailure
import dev.daymor.ultimanexus.kmp.client.KmpFailureKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Loads the choices of one relationship picker from the source the application supplies.
 *
 * A failed load becomes state rather than an escaping exception. The source is the application's own code — usually the
 * related entity's client — and an exception escaping a coroutine launched on the screen's scope would cancel that
 * scope, silently stopping every other call the screen makes. A picker whose load failed without saying so reads as
 * "there are no records", which is the one reading a person cannot tell apart from the truth.
 *
 * A newer load cancels the one it supersedes, so a retry pressed while a slow load is still running cannot be
 * overwritten by the older answer landing last.
 *
 * ```kotlin
 * val artists = PickerOptionsLoader(
 *     source = { artistClient.findAll().mapNotNull { a -> a.id?.let { PickerOption(it, a.name.orEmpty()) } } },
 *     scope = scope,
 * )
 *
 * artists.load()
 * val choices: StateFlow<PickerOptions> = artists.state
 * ```
 *
 * @param source supplies the choices; may throw, and a failure is reported through [state].
 * @param scope the scope the load runs in, owned by the caller.
 */
public class PickerOptionsLoader(
    private val source: suspend () -> List<PickerOption>,
    private val scope: CoroutineScope,
) {

    private val mutableState = MutableStateFlow(PickerOptions.None)

    /** The current choices and where loading them stands. */
    public val state: StateFlow<PickerOptions> = mutableState.asStateFlow()

    private var loading: Job? = null

    /** Loads the choices again, replacing any load still in flight. */
    public fun load() {
        loading?.cancel()
        mutableState.update { it.loading() }
        loading =
            scope.launch {
                try {
                    val options = source()
                    mutableState.value = PickerOptions.of(options)
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (failure: KmpClientException) {
                    mutableState.update { it.failed(failure.toLoadState()) }
                } catch (failure: Exception) {
                    // Not a transport failure, so nothing a person can act on is known — but the
                    // developer's account is kept on the failure rather than dropped.
                    mutableState.update {
                        it.failed(LoadState.Failed(KmpFailure(KmpFailureKind.UNKNOWN, failure.toString())))
                    }
                }
            }
    }
}
