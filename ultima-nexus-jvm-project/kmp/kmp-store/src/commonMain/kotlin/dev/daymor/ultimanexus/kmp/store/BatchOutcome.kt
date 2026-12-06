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

import dev.daymor.ultimanexus.kmp.client.KmpBulkResult
import dev.daymor.ultimanexus.kmp.client.KmpFailure
import dev.daymor.ultimanexus.kmp.client.KmpFailureKind

/**
 * How many creates the engine hands to a batch step at once unless told otherwise.
 *
 * Under the server's default cap of 100 items per bulk request, so a stock server accepts every batch.
 */
public const val DEFAULT_SYNC_BATCH_SIZE: Int = 50

/**
 * What the server made of one queued change in a batch.
 *
 * A batch answers per item: one refused change must not hide that its neighbours were accepted, nor make the engine
 * send them again. The engine removes an [Accepted] change from the queue and counts a [Rejected] one as a failed
 * attempt, exactly as it does for a change pushed on its own.
 *
 * ```kotlin
 * val outcomes = writes.map { if (accepted(it)) BatchOutcome.Accepted else BatchOutcome.Rejected(failure) }
 * ```
 */
public sealed interface BatchOutcome {

    /** The server took the change; it leaves the queue. */
    public data object Accepted : BatchOutcome

    /**
     * The server refused the change, or accepted the batch without it.
     *
     * @property failure why, in the words a screen can show.
     */
    public data class Rejected(val failure: KmpFailure) : BatchOutcome
}

/**
 * Reads a bulk create's answer as one [BatchOutcome] per queued change.
 *
 * Each outcome is matched to its change by the name the change was sent under (the queued identity), never by position
 * alone: a server may report outcomes in another order. Only an answer that echoes no names at all is read by position,
 * since then it is all there is to go on. A change the answer does not mention is rejected rather than assumed
 * accepted, because assuming would drop a change the server never took.
 *
 * ```kotlin
 * val outcomes = client.saveAll(bodies, writes.map { it.id })
 *     .toBatchOutcomes(writes) { write, serverId -> serverId?.let { ids.resolve(write.id, it) } }
 * ```
 *
 * @param writes the changes the request carried, in order; their identities were sent as the item names.
 * @param onCreated called for each accepted change with the identity the server gave it, `null` when it reported none,
 *   so the caller can record it before anything queued behind the create is pushed.
 * @return the outcomes, one per change in [writes].
 */
public suspend fun KmpBulkResult.toBatchOutcomes(
    writes: List<PendingWrite>,
    onCreated: suspend (write: PendingWrite, serverId: String?) -> Unit,
): List<BatchOutcome> {
    val named = outcomes.filter { it.clientId != null }.associateBy { it.clientId }
    val byPosition = named.isEmpty()

    return writes.mapIndexed { position, write ->
        val outcome = if (byPosition) outcomes.getOrNull(position) else named[write.id]

        when {
            outcome == null ->
                BatchOutcome.Rejected(
                    KmpFailure(KmpFailureKind.UNKNOWN, "The server's answer did not mention this change")
                )
            outcome.succeeded -> {
                onCreated(write, outcome.itemId)
                BatchOutcome.Accepted
            }
            else -> {
                val error = outcome.error
                val reason =
                    error?.detail ?: error?.title?.takeIf { it.isNotBlank() } ?: "The server refused this change"
                BatchOutcome.Rejected(KmpFailure(KmpFailureKind.ofHttpStatus(error?.status), reason))
            }
        }
    }
}
