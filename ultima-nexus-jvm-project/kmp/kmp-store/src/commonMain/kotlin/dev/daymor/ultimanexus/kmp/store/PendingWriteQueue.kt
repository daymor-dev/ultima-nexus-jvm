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

import kotlinx.coroutines.flow.Flow

/**
 * The changes waiting to reach the server, in the order the rows were first changed. A row has one queued change,
 * except a create that was already sent, which is followed by the later changes to the row (see [followedBy]).
 *
 * Two rules make up the contract, and every implementation must honour both the same way. Ordering: changes to
 * different rows drain in the order they were made, so what happened first reaches the server first. Coalescing: a
 * second change to the same row replaces the queued one in place rather than joining the queue behind it — the server
 * only ever needs the latest intent for a row, and keeping the original position stops re-editing a row from pushing it
 * behind changes made after it.
 *
 * Coalescing follows [coalescedWith]: the latest intent wins, except that a create stays a create when the row is
 * edited before it was ever sent (the server has never seen the row, so an update would address nothing), and a create
 * followed by a delete cancels out and leaves nothing queued. An update followed by a delete correctly keeps only the
 * delete. A create that was already dispatched is not merged at all: it keeps its body and key and the later change is
 * queued behind it. The version a change was based on is kept from the first change to the row, because the row has not
 * been pulled since.
 *
 * ```kotlin
 * queue.enqueue(PendingWrite("Company", id, PendingWriteKind.SAVE, encoded))
 *
 * for (write in queue.pending()) {
 *     queue.markDispatched(write)
 *     push(write)
 *     queue.remove(write)
 * }
 * ```
 */
public interface PendingWriteQueue {

    /**
     * Observes how many changes are waiting.
     *
     * A screen shows this to say the work is saved but not yet sent, which is what stops an offline write from looking
     * like a lost one.
     *
     * @return the count, re-emitted whenever the queue changes.
     */
    public fun observePendingCount(): Flow<Int>

    /**
     * Observes the waiting changes themselves.
     *
     * What lets a screen show its own writes before the server has seen them: the changes are laid over the stored rows
     * by [PendingOverlay], and a change that leaves the queue leaves the view in the same emission.
     *
     * @return the queued changes, oldest first, re-emitted whenever the queue changes.
     */
    public fun observePending(): Flow<List<PendingWrite>>

    /**
     * Records a change, replacing a queued change for the same row in place or joining the end of the queue when the
     * row has none.
     *
     * @param write the change to record.
     */
    public suspend fun enqueue(write: PendingWrite)

    /**
     * Reads the waiting changes, oldest first.
     *
     * @return the queued changes in the order they were made.
     */
    public suspend fun pending(): List<PendingWrite>

    /**
     * Removes a change that reached the server.
     *
     * The change is named by its key ([isNamedBy]), so a change that was edited while it was being sent (and so holds
     * another key now) stays queued when the send of the old one completes.
     *
     * @param write the change to drop.
     */
    public suspend fun remove(write: PendingWrite)

    /**
     * Records that pushing a change failed.
     *
     * The change stays queued with its attempt count raised, so a sync can distinguish a change that has never been
     * tried from one the server keeps refusing.
     *
     * @param write the change that could not be pushed.
     */
    public suspend fun recordFailure(write: PendingWrite)

    /**
     * Gives a change that stopped being retried a fresh attempt count, keeping it queued where it was, with its key.
     *
     * @param write the change to put back into rotation.
     */
    public suspend fun resetAttempts(write: PendingWrite)

    /**
     * Records that sending a change has started.
     *
     * From then on the change may have reached the server whatever happens to the answer, and a create is no longer
     * merged with later edits (see [followedBy]). Called by the sync engine before every send; the flag is kept until
     * the change leaves the queue.
     *
     * @param write the change being sent.
     */
    public suspend fun markDispatched(write: PendingWrite)

    /** Removes every queued change. */
    public suspend fun clear()

    /**
     * Runs a synchronisation cycle if no other context sharing this queue is running one.
     *
     * A queue several browser tabs share must be drained by one tab at a time, or two tabs read the same changes and
     * push each twice. A queue only one context can reach runs [block] at once, which is what this default does.
     *
     * @param T what the cycle returns.
     * @param block the cycle.
     * @return what the cycle returned, or `null` when another context was already draining.
     */
    public suspend fun <T : Any> exclusiveDrain(block: suspend () -> T): T? = block()
}
