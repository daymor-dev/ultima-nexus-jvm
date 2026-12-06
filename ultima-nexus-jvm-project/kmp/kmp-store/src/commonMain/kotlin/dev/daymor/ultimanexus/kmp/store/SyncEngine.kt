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

import dev.daymor.ultimanexus.kmp.client.KmpClientException
import dev.daymor.ultimanexus.kmp.client.KmpFailure
import dev.daymor.ultimanexus.kmp.client.KmpFailureKind
import dev.daymor.ultimanexus.kmp.client.isIdempotencyInFlight
import dev.daymor.ultimanexus.kmp.client.isIdempotencyKeyReused
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * A pull that hands the server's rows over page by page.
 *
 * Given to [SyncEngine] to make a pull progressive: each page is written to the store as it arrives, so a screen can
 * paint the first page long before the last one is in and the pulled rows never sit in memory twice. Rows the server no
 * longer has are removed once, after the last page, never while the pull is still running.
 *
 * \`\`\`kotlin val progressive = ProgressivePull<CompanyResponse>(identity = { it.id.orEmpty() }) { emit -> var page =
 * 1 while (true) { val rows = client.findAll(page = page++, size = 500) if (rows.isEmpty()) break emit(rows) } } \`\`\`
 *
 * @param T the stored row type.
 * @property identity reads the identity a row is keyed by; must match the store's.
 * @property pages reads the server's pages and passes each to the given function in turn; throwing means the pull did
 *   not finish.
 */
public class ProgressivePull<T>(
    internal val identity: (T) -> String,
    internal val pages: suspend (emit: suspend (List<T>) -> Unit) -> Unit,
)

/** How many refusals a queued change survives before the engine stops retrying it. */
public const val DEFAULT_SYNC_MAX_ATTEMPTS: Int = 3

/** How many times a change is sent again in one cycle while the server says a duplicate of its key is still running. */
public const val DEFAULT_IN_FLIGHT_RETRIES: Int = 2

/** The longest the engine waits on one `Retry-After` of an in-flight duplicate, however long the server asks for. */
public val DEFAULT_MAX_RETRY_AFTER: Duration = 30.seconds

/**
 * Pushes queued changes to the server, then pulls the server's rows back.
 *
 * The order is the whole design. Pushing first means a pull cannot overwrite a local change that has not been sent yet
 * — the reverse order would show the user their own edit being undone by stale server data. Pulling after means the
 * store ends the cycle holding what the server actually has, including whatever it did with the pushed changes.
 *
 * The engine is generic over the row type and takes the push and pull steps as functions, so it works for every entity
 * without being generated per entity: only the two calls differ, and a generated store supplies them.
 *
 * Passing a [ProgressivePull] makes the pull page-wise: each page is stored as it arrives, the rows the server no
 * longer has are removed once after the last page, and [progress] reports how many rows arrived. A pull that fails half
 * way keeps every row it stored and every row it did not reach, because nothing is removed until the server has been
 * read to the end. Without it, [pull] runs and the store is replaced all at once.
 *
 * A failed push leaves the change queued rather than dropping it, so a change is never lost to a bad connection. A
 * failure that says nothing about the change — the device could not reach the server, the request timed out, the server
 * answered 5xx or throttled — does not raise its attempt count, so any number of syncs in a tunnel leaves the queue
 * intact; a failure about the change (a refusal, a validation error, a defect in the push step) does. A change that has
 * been refused [maxAttempts] times is skipped instead of retried forever — without that ceiling one change the server
 * always refuses would block every change queued behind it, and the queue would never drain again. Skipped changes are
 * reported apart from waiting ones, and [discardStuck] or [retryStuck] resolves them, so a durable queue cannot
 * silently accumulate rows nothing will ever send.
 *
 * An update or a delete the server refuses because the row changed since the change was based on it (`412 Precondition
 * Failed`, or `409 Conflict`) is not a failure to retry: retrying the same stale version would be refused forever. The
 * engine drops it from the queue, keeps the server's row, and reports it as a [SyncConflict] through [conflicts] and
 * [SyncState.Conflicted] until the user resolves it with [reapply] or [dismissConflict]. A refused *create* is not a
 * version conflict and is handled as any other failure.
 *
 * Consecutive creates are sent together when a [pushBatch] step is given, because a queue that holds hundreds of
 * appended rows would otherwise cost one request each. The step answers per change ([BatchOutcome]), so a refused
 * change is counted as a failed attempt on its own and its neighbours still leave the queue. It may answer for fewer
 * changes than it was handed — those it could not send yet, because they reference a create still waiting inside the
 * same batch — and the engine continues with the remainder as a new batch, so one cycle still sends a create and what
 * depends on it. Updates, deletes and links are always sent one by one: they carry a version or a path of their own.
 *
 * Every queued change carries a random idempotency key, minted once when it was queued and sent as `Idempotency-Key` on
 * every retry of it, so a change the server already ran (its answer was lost on the way back) is answered from the
 * server's record instead of being applied twice. Two refusals about the key are not about the change's content:
 * - `409` with the problem code `idempotency_in_flight` means a duplicate of the same key is still running. The change
 *   stays queued, no attempt is counted, and it is sent again with the same key after the server's `Retry-After` (at
 *   most [maxRetryAfter] per wait, at most [inFlightRetries] waits per cycle; a cycle that is still refused leaves the
 *   change for the next one). Any other `409` keeps its meaning.
 * - `422` with the problem code `idempotency_key_reused` means the key was already used for another body. Retrying can
 *   never succeed, so the change is dropped from the queue and reported through [rejections]. A change queued before
 *   keys existed is given its key before it is first sent.
 *
 * Every change is marked dispatched before it is sent, because it may have reached the server even when no answer came
 * back: a create marked so is not merged with a later edit, which is queued behind it instead, and a change leaves the
 * queue by its key once the server accepted it, so an edit made while it was being sent is not removed with it.
 *
 * A push step may throw [SyncDeferred] to say a change cannot be sent yet (it references a row whose own create has not
 * been pushed). The change stays queued and no attempt is counted.
 *
 * ```kotlin
 * val engine = SyncEngine(
 *     store = store,
 *     queue = queue,
 *     push = { write -> client.push(write) },
 *     pull = { client.findAll() },
 * )
 *
 * val outcome = engine.sync()
 * ```
 *
 * @param T the stored row type.
 * @param store the local rows this engine keeps current.
 * @param queue the changes waiting to be pushed.
 * @param push sends one queued change; throwing means it did not reach the server.
 * @param pull reads the server's current rows; not called when [progressive] is given.
 * @param maxAttempts how many refusals a change survives before it is skipped; connectivity failures are not counted.
 * @param progressive when set, replaces [pull] with a page-wise pull that writes each page as it arrives.
 * @param versionOf reads the version a stored row carries, so a re-applied change is based on the server's current one;
 *   `null` for rows that carry none.
 * @param pushBatch sends a run of consecutive queued creates in one request, answering per change; `null` pushes every
 *   change on its own through [push].
 * @param batchSize the most creates handed to [pushBatch] at once; keep it under the server's cap per request.
 * @param inFlightRetries how many times one change is sent again in a cycle after an in-flight `409`.
 * @param maxRetryAfter the longest wait honoured for one `Retry-After`.
 * @param afterPull reads whatever else belongs with the rows once they are stored, such as the links between them; a
 *   failure is reported like a failed pull, because the device then holds rows without what goes with them.
 */
public class SyncEngine<T>(
    private val store: EntityStore<T>,
    private val queue: PendingWriteQueue,
    private val push: suspend (PendingWrite) -> Unit,
    private val pull: suspend () -> List<T>,
    private val maxAttempts: Int = DEFAULT_SYNC_MAX_ATTEMPTS,
    private val progressive: ProgressivePull<T>? = null,
    private val versionOf: (T) -> String? = { null },
    private val pushBatch: (suspend (List<PendingWrite>) -> List<BatchOutcome>)? = null,
    private val batchSize: Int = DEFAULT_SYNC_BATCH_SIZE,
    private val afterPull: (suspend () -> Unit)? = null,
    private val inFlightRetries: Int = DEFAULT_IN_FLIGHT_RETRIES,
    private val maxRetryAfter: Duration = DEFAULT_MAX_RETRY_AFTER,
) {

    private val mutableProgress = MutableStateFlow(SyncProgress.Idle)

    /** How far the current or last progressive pull got; stays [SyncProgress.Idle] when the pull is not progressive. */
    public val progress: StateFlow<SyncProgress> = mutableProgress.asStateFlow()

    private val mutableConflicts = MutableStateFlow<List<SyncConflict<T>>>(emptyList())

    /**
     * The changes the server refused because the row changed underneath them, oldest first.
     *
     * Survives pulls: a conflict stays here until [reapply] or [dismissConflict] resolves it, so the next sync cannot
     * hide that the device's edit lost. Held in memory; after a restart the store simply holds the server's row.
     */
    public val conflicts: StateFlow<List<SyncConflict<T>>> = mutableConflicts.asStateFlow()

    private val mutableRejections = MutableStateFlow<List<SyncRejection>>(emptyList())

    /**
     * The changes dropped because the server will never accept them as they stand, oldest first.
     *
     * Held until [retryRejected] or [dismissRejection] resolves them. In memory, like [conflicts].
     */
    public val rejections: StateFlow<List<SyncRejection>> = mutableRejections.asStateFlow()

    /** Serialises synchronisation cycles so one change is never pushed twice. */
    private val cycle = Mutex()

    /**
     * Runs one synchronisation cycle: push what is queued, then pull.
     *
     * Never throws, except to propagate cancellation. A failure is the ordinary case for an offline-capable application
     * — and not only a transport failure: a queued body that no longer decodes, a store that cannot write, any defect
     * in the steps this engine was handed. The caller is a state holder feeding a screen, and on a device an exception
     * escaping its scope is an application crash, so every failure is reported as [SyncState] instead. Cancellation is
     * the one thing rethrown, because swallowing it would leave a cancelled sync running to completion and updating a
     * screen that was closed.
     *
     * @return where synchronisation stands once the cycle finished.
     */
    public suspend fun sync(): SyncState =
        cycle.withLock { queue.exclusiveDrain { runCycle() } ?: stateWhileAnotherContextDrains() }

    // Another tab holds the drain: pushing from here too would send every change twice. Nothing is pushed or pulled;
    // the answer is what the shared queue says now, and the store follows the other tab's pull through shared storage.
    private suspend fun stateWhileAnotherContextDrains(): SyncState {

        val (retryable, stuck) = queue.pending().partition { it.attempts < maxAttempts }

        return when {
            mutableConflicts.value.isNotEmpty() ->
                SyncState.Conflicted(mutableConflicts.value, retryable.size, stuck.size)
            retryable.isNotEmpty() || stuck.isNotEmpty() -> SyncState.Pending(retryable.size, stuck.size)
            else -> SyncState.Synced
        }
    }

    // Cycles are serialised because two of them overlapping each read the same queue and push the
    // same change twice, which the server honours as two creates. A screen legitimately triggers
    // overlapping cycles — observing the store asks for one, and submitting a write asks for
    // another — so the engine has to be the one that serialises them.
    private suspend fun runCycle(): SyncState {

        val failure = pushPending()
        val (retryable, stuck) = queue.pending().partition { it.attempts < maxAttempts }

        return try {
            pullIntoStore()
            afterPull?.invoke()
            attachServerRows()
            when {
                failure != null -> SyncState.Failed(failure, retryable.size, stuck.size)
                mutableConflicts.value.isNotEmpty() ->
                    SyncState.Conflicted(mutableConflicts.value, retryable.size, stuck.size)
                retryable.isNotEmpty() || stuck.isNotEmpty() -> SyncState.Pending(retryable.size, stuck.size)
                else -> SyncState.Synced
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (interruption: Exception) {
            SyncState.Failed(interruption.toFailure(), retryable.size, stuck.size)
        }
    }

    private suspend fun pullIntoStore() {

        val pages = progressive
        if (pages == null) {
            // Replaced rather than merged: a row someone else deleted is absent from the
            // response, and merging would leave it on screen with nothing ever removing it.
            store.replaceAll(pull())
            return
        }
        pullProgressively(pages)
    }

    // Pruning waits for the last page because a pull cut short does not know which rows the server
    // still has: removing "everything not seen so far" would delete rows the server holds and the
    // failed pull never reached. Written pages stay, so a failure never loses what already arrived.
    private suspend fun pullProgressively(pages: ProgressivePull<T>) {

        val seen = HashSet<String>()
        mutableProgress.value = SyncProgress(loaded = 0, running = true)
        try {
            pages.pages { page ->
                store.putAll(page)
                page.mapTo(seen, pages.identity)
                mutableProgress.value = SyncProgress(loaded = seen.size, running = true)
            }
            store.removeAllExcept(seen)
        } finally {
            mutableProgress.value = SyncProgress(loaded = seen.size, running = false)
        }
    }

    /**
     * Drops every change that stopped being retried.
     *
     * Discarding is a decision the user makes — the change is their work, and silently deleting it would be the data
     * loss the queue exists to prevent — so the engine only ever does it when asked.
     */
    public suspend fun discardStuck() {

        for (write in stuck()) {

            queue.remove(write)
        }
    }

    /**
     * Puts every change that stopped being retried back into rotation, with a fresh attempt count.
     *
     * The recovery for a change the server refused for a reason that has since been fixed — an expired session, a
     * validation rule that was relaxed — where discarding would throw the work away for nothing.
     */
    public suspend fun retryStuck() {

        for (write in stuck()) {

            queue.resetAttempts(write)
        }
    }

    /**
     * Applies a refused change again over the server's newer version.
     *
     * The user's decision after a conflict: *keep mine*. The change is queued afresh, based on the version of the
     * server row now in the store, so it is accepted unless the row changed yet again in the meantime.
     *
     * @param conflict the conflict being resolved, as reported by [conflicts].
     */
    public suspend fun reapply(conflict: SyncConflict<T>) {

        removeConflict(conflict)
        queue.enqueue(
            PendingWrite(
                entity = conflict.entity,
                id = conflict.id,
                kind = conflict.kind,
                body = conflict.rejectedBody,
                baseVersion = (store.findById(conflict.id) ?: conflict.serverRow)?.let(versionOf),
            )
        )
        if (conflict.kind == PendingWriteKind.DELETE) {

            store.removeById(conflict.id)
        }
    }

    /**
     * Gives a conflict up, keeping the server's version.
     *
     * The user's decision after a conflict: *keep theirs*. The refused change is forgotten.
     *
     * @param conflict the conflict being resolved, as reported by [conflicts].
     */
    public fun dismissConflict(conflict: SyncConflict<T>) {

        removeConflict(conflict)
    }

    /**
     * Queues a dropped change again as a new write, with a key of its own.
     *
     * @param rejection the dropped change, as reported by [rejections].
     */
    public suspend fun retryRejected(rejection: SyncRejection) {

        dismissRejection(rejection)
        queue.enqueue(
            PendingWrite(
                entity = rejection.entity,
                id = rejection.id,
                kind = rejection.kind,
                body = rejection.rejectedBody,
                baseVersion = rejection.baseVersion,
            )
        )
    }

    /**
     * Gives a dropped change up.
     *
     * @param rejection the dropped change, as reported by [rejections].
     */
    public fun dismissRejection(rejection: SyncRejection) {

        mutableRejections.update { held -> held.filterNot { it.entity == rejection.entity && it.id == rejection.id } }
    }

    /** Forgets every conflict and dropped change, as when the signed-in account changes and nothing may linger. */
    public fun clearConflicts() {

        mutableConflicts.value = emptyList()
        mutableRejections.value = emptyList()
    }

    private fun removeConflict(conflict: SyncConflict<T>) {

        mutableConflicts.update { held -> held.filterNot { it.entity == conflict.entity && it.id == conflict.id } }
    }

    // The server's row is read after the pull, because that is the first moment the store holds it:
    // a conflict recorded during the push only knows which row lost. A row the server no longer has
    // stays null, which a screen reads as "deleted elsewhere".
    private suspend fun attachServerRows() {

        for (held in mutableConflicts.value) {

            val row = store.findById(held.id)
            mutableConflicts.update { all ->
                all.map { if (it.entity == held.entity && it.id == held.id) it.copy(serverRow = row) else it }
            }
        }
    }

    // An unreachable server, a timeout, a 5xx and a throttle say nothing about the change itself. Counting them let
    // three syncs in a tunnel abandon work the server never saw, so only a failure about the change consumes an
    // attempt.
    private suspend fun recordFailure(write: PendingWrite, failure: KmpFailure) {

        if (failure.kind.countsAsAttempt()) {

            queue.recordFailure(write)
        }
    }

    // A change queued before keys existed has none; it gets one now and keeps it, because a key minted per attempt
    // would be a different key on every retry and protect nothing.
    private suspend fun keyed(write: PendingWrite): PendingWrite {

        if (write.idempotencyKey != null) {

            return write
        }
        val keyed = write.withIdempotencyKey()
        queue.enqueue(keyed)
        return keyed
    }

    private fun recordRejection(write: PendingWrite, reason: SyncRejectionReason) {

        val rejection =
            SyncRejection(
                entity = write.entity,
                id = write.id,
                kind = write.kind,
                rejectedBody = write.body,
                reason = reason,
                baseVersion = write.baseVersion,
            )
        mutableRejections.update { held ->
            held.filterNot { it.entity == write.entity && it.id == write.id } + rejection
        }
    }

    // The server says a duplicate of this key is still running: wait as long as it asked (bounded) and send the same
    // change again with the same key, which the server answers from its record once the first request finished.
    private suspend fun <R> awaitingInFlight(send: suspend () -> R): R {

        var waits = 0
        while (true) {

            try {
                return send()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (refusal: Exception) {
                val wait = refusal.inFlightWait()
                if (wait == null || waits >= inFlightRetries) {

                    throw refusal
                }
                waits++
                delay(wait.coerceAtMost(maxRetryAfter))
            }
        }
    }

    private suspend fun stuck(): List<PendingWrite> = queue.pending().filter { it.attempts >= maxAttempts }

    private fun recordConflict(write: PendingWrite) {

        val conflict: SyncConflict<T> =
            SyncConflict(
                entity = write.entity,
                id = write.id,
                kind = write.kind,
                rejectedBody = write.body,
                baseVersion = write.baseVersion,
            )
        mutableConflicts.update { held -> held.filterNot { it.entity == write.entity && it.id == write.id } + conflict }
    }

    private suspend fun pushPending(): KmpFailure? {

        var failure: KmpFailure? = null
        val writes = queue.pending().filter { it.attempts < maxAttempts }.map { keyed(it) }
        var index = 0

        while (index < writes.size) {

            val run = batchStartingAt(writes, index)

            if (run.size < 2) {

                failure = pushOne(writes[index]) ?: failure
                index++
                continue
            }
            val pushed = pushRun(run)
            failure = pushed.failure ?: failure
            index += pushed.consumed
        }
        return failure
    }

    // A single create gains nothing from a batch, and a lone one-item request would only move the
    // per-item error handling somewhere less familiar, so a run needs at least two.
    private fun batchStartingAt(writes: List<PendingWrite>, start: Int): List<PendingWrite> {

        if (pushBatch == null || writes[start].kind != PendingWriteKind.SAVE) {

            return emptyList()
        }
        return writes.subList(start, writes.size).takeWhile { it.kind == PendingWriteKind.SAVE }.take(batchSize)
    }

    private class PushedRun(val consumed: Int, val failure: KmpFailure?)

    private suspend fun pushRun(run: List<PendingWrite>): PushedRun {

        val send = checkNotNull(pushBatch) { "A run is only built when a batch step exists" }
        run.forEach { queue.markDispatched(it) }
        val outcomes =
            try {
                awaitingInFlight { send(run) }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (interruption: Exception) {
                if (interruption.isInFlight()) {

                    return PushedRun(run.size, null)
                }
                if (interruption.isKeyReused()) {

                    run.forEach { dropRejected(it) }
                    return PushedRun(run.size, interruption.toFailure())
                }
                val failure = interruption.toFailure()
                run.forEach { recordFailure(it, failure) }
                return PushedRun(run.size, failure)
            }

        if (outcomes.isEmpty()) {

            // The first change waits for a create that is still ahead of it: skip it, not the run.
            return PushedRun(1, null)
        }
        check(outcomes.size <= run.size) { "A batch answered for ${outcomes.size} of ${run.size} changes" }
        var failure: KmpFailure? = null

        for ((position, outcome) in outcomes.withIndex()) {

            when (outcome) {
                BatchOutcome.Accepted -> queue.remove(run[position])
                is BatchOutcome.Rejected -> {
                    recordFailure(run[position], outcome.failure)
                    failure = outcome.failure
                }
            }
        }
        return PushedRun(outcomes.size, failure)
    }

    private suspend fun dropRejected(write: PendingWrite) {

        queue.remove(write)
        recordRejection(write, SyncRejectionReason.KEY_REUSED)
    }

    private suspend fun pushOne(write: PendingWrite): KmpFailure? {

        queue.markDispatched(write)
        try {
            awaitingInFlight { push(write) }
            queue.remove(write)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (deferred: SyncDeferred) {
            // Not a failure: the write waits for a create that is still ahead of it.
            return null
        } catch (interruption: Exception) {
            if (interruption.isInFlight()) {

                // Not about the change: a duplicate of its key is still running. It stays queued, uncounted.
                return null
            }
            if (interruption.isKeyReused()) {

                dropRejected(write)
                return interruption.toFailure()
            }
            if (write.canConflict() && interruption.isConflict()) {

                // Retrying the same stale version is refused forever, so the change leaves the
                // queue; the user's words survive in the conflict, not in a retry loop.
                queue.remove(write)
                recordConflict(write)
                return null
            }
            val failure = interruption.toFailure()
            recordFailure(write, failure)
            return failure
        }
        return null
    }
}

private fun KmpFailureKind.countsAsAttempt(): Boolean =
    when (this) {
        KmpFailureKind.OFFLINE,
        KmpFailureKind.TIMEOUT,
        KmpFailureKind.THROTTLED,
        KmpFailureKind.SERVER_ERROR -> false

        KmpFailureKind.UNAUTHENTICATED,
        KmpFailureKind.FORBIDDEN,
        KmpFailureKind.NOT_FOUND,
        KmpFailureKind.INVALID,
        KmpFailureKind.CONFLICT,
        KmpFailureKind.UNKNOWN -> true
    }

private fun PendingWrite.canConflict(): Boolean = kind == PendingWriteKind.UPDATE || kind == PendingWriteKind.DELETE

private fun Exception.isInFlight(): Boolean = clientException()?.isIdempotencyInFlight == true

private fun Exception.isKeyReused(): Boolean = clientException()?.isIdempotencyKeyReused == true

// How long the server asked to wait before the same key is sent again; null when this is not an in-flight refusal.
// A refusal without a Retry-After header is still an in-flight one, so the wait defaults to one second.
private fun Exception.inFlightWait(): Duration? =
    clientException()?.takeIf { it.isIdempotencyInFlight }?.let { it.retryAfter ?: 1.seconds }

private fun Exception.isConflict(): Boolean = classifiedFailure()?.kind == KmpFailureKind.CONFLICT

// A transport failure arrives already classified; anything else is a defect in the steps this
// engine was handed — a body that no longer decodes, a store that cannot write — and a person can
// do nothing about either, so both are reported as an unspecified failure rather than as their
// own words.
private fun Exception.toFailure(): KmpFailure = classifiedFailure() ?: KmpFailure(KmpFailureKind.UNKNOWN, message)

// The cause chain is walked, not just this exception: a generated repository wraps a transport
// failure to say which step of a sync broke, and reading only the top of the chain threw the
// classification away — every offline sync then reported UNKNOWN and a screen showed "Something
// went wrong" where it should have said the device is offline. Anything with no classified cause
// came from the steps this engine was handed — a body that no longer decodes, a store that cannot
// write — and a person can act on neither, so those stay unspecified.
private fun Throwable.classifiedFailure(): KmpFailure? = clientException()?.failure

private fun Throwable.clientException(): KmpClientException? {
    var current: Throwable? = this

    while (current != null) {
        if (current is KmpClientException) {
            return current
        }
        current = current.cause.takeIf { it !== current }
    }

    return null
}
