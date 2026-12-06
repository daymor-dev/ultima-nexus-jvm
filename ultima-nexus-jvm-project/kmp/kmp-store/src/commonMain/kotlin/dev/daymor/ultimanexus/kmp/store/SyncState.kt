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

package dev.daymor.ultimanexus.kmp.store

import dev.daymor.ultimanexus.kmp.client.KmpFailure
import dev.daymor.ultimanexus.kmp.client.KmpTextResolver
import dev.daymor.ultimanexus.kmp.client.resolve
import dev.daymor.ultimanexus.kmp.client.userMessage

/**
 * Where synchronisation with the server currently stands.
 *
 * Deliberately separate from a screen's `LoadState`. A load describes whether the screen can show anything; a sync
 * describes whether what it is showing has reached the server. Offline-first makes these genuinely independent — a
 * screen backed by the local store is never loading and never empty, while its changes may still be waiting — so
 * collapsing them into one status would force a screen to report "loading" for work the user should not be blocked on.
 *
 * Sealed so a renderer cannot quietly drop the failed case, matching the reasoning behind the frontend's own load
 * state.
 *
 * ```kotlin
 * when (val sync = state.sync) {
 *     is SyncState.Synced -> hideBadge()
 *     is SyncState.Syncing -> showSpinner()
 *     is SyncState.Pending -> showBadge(sync.count)
 *     is SyncState.Conflicted -> showConflicts(sync.conflicts)
 *     is SyncState.Failed -> showRetry(sync.message)
 * }
 * ```
 */
public sealed interface SyncState {

    /** Everything local has reached the server. */
    public data object Synced : SyncState

    /** A synchronisation is running. */
    public data object Syncing : SyncState

    /**
     * Changes are saved locally and waiting to be sent.
     *
     * Abandoned changes are counted apart from waiting ones because they will never send themselves: a badge that
     * counted them as "pending" would show a number that no amount of syncing clears, which reads as a bug rather than
     * as the decision it reports.
     *
     * @property count how many changes are waiting and will be retried.
     * @property abandoned how many changes stopped being retried because the server kept refusing them.
     */
    public data class Pending(val count: Int, val abandoned: Int = 0) : SyncState

    /**
     * The server refused one or more queued changes because the row was changed by someone else first.
     *
     * The server's version wins and the device is told: each refused change was dropped from the queue, the server's
     * row is in the store, and [conflicts] holds what the user wrote so the screen can offer to apply it again. Stays
     * the state of every cycle until each conflict is resolved with `reapply` or `dismissConflict`, so a later pull
     * does not hide the loss.
     *
     * @property conflicts the unresolved conflicts, oldest first.
     * @property count how many changes are still waiting and will be retried.
     * @property abandoned how many changes stopped being retried because the server kept refusing them.
     */
    public data class Conflicted(val conflicts: List<SyncConflict<*>>, val count: Int = 0, val abandoned: Int = 0) :
        SyncState

    /**
     * The last synchronisation failed; the changes are still queued.
     *
     * Carries a classified [KmpFailure] rather than a message: a banner that renders a transport's own words shows a
     * person a parser error or a status line, neither of which they can act on.
     *
     * @property failure what went wrong, in terms a screen may render.
     * @property count how many changes are still waiting and will be retried.
     * @property abandoned how many changes stopped being retried because the server kept refusing them.
     */
    public data class Failed(val failure: KmpFailure, val count: Int, val abandoned: Int = 0) : SyncState {

        /**
         * The sentence a screen shows.
         *
         * @return the user-facing message.
         */
        public fun message(): String = failure.userMessage()

        /**
         * The sentence a screen shows, in the reader's language.
         *
         * @param text resolves the failure's key against the app's translations.
         * @return the translated message, or the built-in wording when untranslated.
         */
        public fun message(text: KmpTextResolver): String = text.resolve(failure)
    }
}
