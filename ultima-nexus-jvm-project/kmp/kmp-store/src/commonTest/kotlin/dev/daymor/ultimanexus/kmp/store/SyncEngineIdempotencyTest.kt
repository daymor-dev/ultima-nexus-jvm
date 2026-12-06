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

package dev.daymor.ultimanexus.kmp.store

import dev.daymor.ultimanexus.kmp.client.IDEMPOTENCY_IN_FLIGHT_CODE
import dev.daymor.ultimanexus.kmp.client.IDEMPOTENCY_KEY_REUSED_CODE
import dev.daymor.ultimanexus.kmp.client.KmpClientException
import dev.daymor.ultimanexus.kmp.client.KmpFailure
import dev.daymor.ultimanexus.kmp.client.KmpFailureKind
import dev.daymor.ultimanexus.kmp.client.KmpProblem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.test.runTest

/** What the sync engine does with the idempotency key of a queued write and with the server's two refusals about it. */
class SyncEngineIdempotencyTest {

    private companion object {
        val TEN_MINUTES = 10.minutes.inWholeSeconds.toInt()
    }

    private data class Row(val id: String)

    private fun write(id: String, kind: PendingWriteKind = PendingWriteKind.SAVE, body: String = "{}") =
        PendingWrite(entity = "Row", id = id, kind = kind, body = body)

    private fun refusal(status: Int, code: String?, retryAfterSeconds: Int? = null) =
        KmpClientException(
            "refused",
            KmpFailure(KmpFailureKind.ofHttpStatus(status), "refused"),
            status = status,
            problem = KmpProblem(status = status, code = code),
            retryAfter = retryAfterSeconds?.seconds,
        )

    private fun engine(
        queue: PendingWriteQueue,
        push: suspend (PendingWrite) -> Unit,
        inFlightRetries: Int = DEFAULT_IN_FLIGHT_RETRIES,
        maxRetryAfter: Duration = DEFAULT_MAX_RETRY_AFTER,
        maxAttempts: Int = DEFAULT_SYNC_MAX_ATTEMPTS,
    ) =
        SyncEngine<Row>(
            store = InMemoryEntityStore { it.id },
            queue = queue,
            push = push,
            pull = { emptyList() },
            maxAttempts = maxAttempts,
            inFlightRetries = inFlightRetries,
            maxRetryAfter = maxRetryAfter,
        )

    @Test
    fun shouldSendTheSameKeyOnEveryRetryOfOneWrite() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1"))
        val sent = mutableListOf<String?>()
        var calls = 0
        val engine =
            engine(
                queue,
                push = {
                    sent.add(it.idempotencyKey)
                    if (++calls < 3) {
                        throw KmpClientException("offline", KmpFailure(KmpFailureKind.OFFLINE))
                    }
                },
            )

        engine.sync()
        engine.sync()
        engine.sync()

        assertEquals(3, sent.size)
        assertNotNull(sent.first(), "the write must carry a key")
        assertEquals(1, sent.toSet().size, "a retry with a new key would be a second write to the server")
    }

    @Test
    fun shouldSendTheSameKeyAfterAFailureThatCountsAsAnAttempt() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1"))
        val sent = mutableListOf<String?>()
        val engine =
            engine(
                queue,
                push = {
                    sent.add(it.idempotencyKey)
                    if (sent.size == 1) {
                        throw KmpClientException("bad", KmpFailure(KmpFailureKind.UNKNOWN))
                    }
                },
            )

        engine.sync()
        engine.sync()

        assertEquals(2, sent.size)
        assertEquals(sent[0], sent[1])
    }

    @Test
    fun shouldSendADifferentKeyForEveryWrite() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1"))
        queue.enqueue(write("2"))
        queue.enqueue(write("3", PendingWriteKind.UPDATE))
        val sent = mutableListOf<String?>()

        engine(queue, push = { sent.add(it.idempotencyKey) }).sync()

        assertEquals(3, sent.toSet().size, "two writes sharing a key would be one write to the server")
    }

    @Test
    fun shouldGiveAKeylessWriteOfAnOlderQueueOneKeyThatSurvivesEveryRetry() = runTest {
        val snapshots = InMemorySnapshotStore()
        snapshots.write(
            DurablePendingWriteQueue.snapshotKey("Row"),
            """[{"entity":"Row","id":"1","kind":"UPDATE","body":"{}","attempts":0}]""",
        )
        val queue = DurablePendingWriteQueue(snapshots, "Row")
        assertEquals(null, queue.pending().single().idempotencyKey, "the old queue still decodes, with no key")
        val sent = mutableListOf<String?>()
        val engine =
            engine(
                queue,
                push = {
                    sent.add(it.idempotencyKey)
                    if (sent.size == 1) {
                        throw KmpClientException("offline", KmpFailure(KmpFailureKind.OFFLINE))
                    }
                },
            )

        engine.sync()
        assertEquals(sent[0], queue.pending().single().idempotencyKey, "the key given to it is stored with it")
        engine.sync()

        assertNotNull(sent[0])
        assertEquals(sent[0], sent[1])
    }

    @Test
    fun shouldRetryAnInFlightDuplicateAfterTheServersRetryAfterWithoutCountingAnAttempt() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1"))
        val sent = mutableListOf<String?>()
        val engine =
            engine(
                queue,
                push = {
                    sent.add(it.idempotencyKey)
                    if (sent.size == 1) {
                        throw refusal(409, IDEMPOTENCY_IN_FLIGHT_CODE, retryAfterSeconds = 2)
                    }
                },
            )

        val state = engine.sync()

        assertEquals(SyncState.Synced, state)
        assertEquals(2, sent.size)
        assertEquals(sent[0], sent[1], "the retry must carry the same key, which is what the server replays")
        assertEquals(2_000L, testScheduler.currentTime, "the engine waits the Retry-After the server sent")
        assertEquals(emptyList(), queue.pending())
    }

    @Test
    fun shouldLeaveAnInFlightDuplicateQueuedUncountedWhenTheServerKeepsRefusingIt() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1"))
        var calls = 0
        val engine =
            engine(
                queue,
                push = {
                    calls++
                    throw refusal(409, IDEMPOTENCY_IN_FLIGHT_CODE, retryAfterSeconds = 1)
                },
                inFlightRetries = 2,
            )

        val state = engine.sync()

        assertEquals(3, calls, "the first send and two retries")
        assertEquals(SyncState.Pending(1, 0), state, "a refusal that says nothing about the change is not a failure")
        assertEquals(0, queue.pending().single().attempts, "waiting for a duplicate is not an attempt")
        assertEquals(2_000L, testScheduler.currentTime)
    }

    @Test
    fun shouldNeverWaitLongerThanTheCapForOneRetryAfter() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1"))
        var calls = 0
        val engine =
            engine(
                queue,
                push = {
                    calls++
                    if (calls == 1) {
                        throw refusal(409, IDEMPOTENCY_IN_FLIGHT_CODE, retryAfterSeconds = TEN_MINUTES)
                    }
                },
                maxRetryAfter = 5.seconds,
            )

        engine.sync()

        assertEquals(5_000L, testScheduler.currentTime)
        assertEquals(2, calls)
    }

    @Test
    fun shouldKeepTheConflictMeaningOfAnyOtherConflictOnAnUpdate() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1", PendingWriteKind.UPDATE))
        var calls = 0
        val engine =
            engine(
                queue,
                push = {
                    calls++
                    throw refusal(409, null, retryAfterSeconds = 1)
                },
            )

        val state = engine.sync()

        assertEquals(1, calls, "a version conflict is not retried")
        assertIs<SyncState.Conflicted>(state)
        assertEquals(emptyList(), queue.pending())
        assertEquals(0L, testScheduler.currentTime, "and it is not waited for")
    }

    @Test
    fun shouldStillCountAnOtherConflictOnACreateAsAnAttempt() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1"))
        val engine = engine(queue, push = { throw refusal(409, "duplicate_name") })

        engine.sync()

        assertEquals(1, queue.pending().single().attempts)
    }

    @Test
    fun shouldDropAWriteWhoseKeyWasReusedForAnotherBodyAndReportIt() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1", PendingWriteKind.UPDATE))
        var calls = 0
        val engine =
            engine(
                queue,
                push = {
                    calls++
                    throw refusal(422, IDEMPOTENCY_KEY_REUSED_CODE)
                },
            )

        val first = engine.sync()
        val second = engine.sync()

        assertEquals(1, calls, "a reused key can never succeed, so it is not sent again")
        assertEquals(emptyList(), queue.pending())
        val rejection = engine.rejections.value.single()
        assertEquals(SyncRejectionReason.KEY_REUSED, rejection.reason)
        assertEquals("1", rejection.id)
        assertEquals("{}", rejection.rejectedBody, "what the user wrote survives in the rejection")
        assertIs<SyncState.Failed>(first)
        assertEquals(KmpFailureKind.INVALID, first.failure.kind)
        assertEquals(SyncState.Synced, second)
    }

    @Test
    fun shouldCountAnOrdinaryValidationRefusalAsAnAttemptAndKeepTheWrite() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1"))
        val engine = engine(queue, push = { throw refusal(422, "field_invalid") })

        engine.sync()

        assertEquals(1, queue.pending().single().attempts)
        assertEquals(emptyList(), engine.rejections.value)
    }

    @Test
    fun shouldQueueARejectedWriteAgainUnderAKeyOfItsOwn() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1", PendingWriteKind.UPDATE))
        val keys = mutableListOf<String?>()
        val engine =
            engine(
                queue,
                push = {
                    keys.add(it.idempotencyKey)
                    if (keys.size == 1) {
                        throw refusal(422, IDEMPOTENCY_KEY_REUSED_CODE)
                    }
                },
            )
        engine.sync()

        engine.retryRejected(engine.rejections.value.single())
        engine.sync()

        assertEquals(emptyList(), engine.rejections.value)
        assertEquals(2, keys.size)
        assertNotEquals(keys[0], keys[1], "the key was refused, so the corrected write must not reuse it")
        assertTrue(queue.pending().isEmpty())
    }

    @Test
    fun shouldDismissARejectionWithoutQueueingAnything() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1", PendingWriteKind.UPDATE))
        val engine = engine(queue, push = { throw refusal(422, IDEMPOTENCY_KEY_REUSED_CODE) })
        engine.sync()

        engine.dismissRejection(engine.rejections.value.single())

        assertEquals(emptyList(), engine.rejections.value)
        assertEquals(emptyList(), queue.pending())
    }

    @Test
    fun shouldForgetRejectionsWhenTheLocalDataIsForgotten() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1", PendingWriteKind.UPDATE))
        val engine = engine(queue, push = { throw refusal(422, IDEMPOTENCY_KEY_REUSED_CODE) })
        engine.sync()

        engine.clearConflicts()

        assertEquals(emptyList(), engine.rejections.value)
    }

    @Test
    fun shouldMarkAWriteDispatchedBeforeSendingItSoALostReplyIsNotMergedAwayLater() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1", body = "first"))
        val seenWhileSending = mutableListOf<Boolean>()
        val engine =
            engine(
                queue,
                push = {
                    seenWhileSending.add(queue.pending().single().dispatched)
                    throw KmpClientException("offline", KmpFailure(KmpFailureKind.OFFLINE))
                },
            )
        engine.sync()

        queue.enqueue(write("1", PendingWriteKind.UPDATE, body = "edited"))

        assertEquals(listOf(true), seenWhileSending)
        assertEquals(listOf(PendingWriteKind.SAVE, PendingWriteKind.UPDATE), queue.pending().map { it.kind })
    }

    @Test
    fun shouldRetryALostReplyCreateWithItsOwnKeyAndBodyAndThenSendTheEdit() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1", body = "first"))
        val sent = mutableListOf<Triple<PendingWriteKind, String?, String?>>()
        var failFirst = true
        val engine =
            engine(
                queue,
                push = {
                    sent.add(Triple(it.kind, it.body, it.idempotencyKey))
                    if (failFirst) {
                        failFirst = false
                        throw KmpClientException("offline", KmpFailure(KmpFailureKind.OFFLINE))
                    }
                },
            )
        engine.sync()
        queue.enqueue(write("1", PendingWriteKind.UPDATE, body = "edited"))

        val state = engine.sync()

        assertEquals(SyncState.Synced, state)
        assertEquals(
            listOf(PendingWriteKind.SAVE, PendingWriteKind.SAVE, PendingWriteKind.UPDATE),
            sent.map { it.first },
        )
        assertEquals(listOf("first", "first", "edited"), sent.map { it.second })
        assertEquals(sent[0].third, sent[1].third, "the retry of the create carries the key of the first attempt")
        assertNotEquals(sent[1].third, sent[2].third)
    }

    @Test
    fun shouldNotLoseAnEditMadeWhileTheWriteWasBeingSent() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1", PendingWriteKind.UPDATE, body = "sent"))
        val bodies = mutableListOf<String?>()
        val engine =
            engine(
                queue,
                push = {
                    bodies.add(it.body)
                    if (bodies.size == 1) {
                        queue.enqueue(write("1", PendingWriteKind.UPDATE, body = "edited meanwhile"))
                    }
                },
            )

        val first = engine.sync()
        val second = engine.sync()

        assertIs<SyncState.Pending>(first, "the edit made during the send is still waiting")
        assertEquals(SyncState.Synced, second)
        assertEquals(listOf<String?>("sent", "edited meanwhile"), bodies, "and it reached the server")
    }

    @Test
    fun shouldPutAStuckWriteBackWithoutMovingItOrChangingItsKey() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1", body = "first"))
        val key = queue.pending().single().idempotencyKey
        val engine = engine(queue, push = { throw refusal(422, "field_invalid") }, maxAttempts = 1)
        engine.sync()
        queue.markDispatched(queue.pending().single())
        queue.enqueue(write("1", PendingWriteKind.UPDATE, body = "edited"))

        engine.retryStuck()

        val held = queue.pending()
        assertEquals(listOf(PendingWriteKind.SAVE, PendingWriteKind.UPDATE), held.map { it.kind })
        assertEquals(key, held.first().idempotencyKey)
        assertEquals(0, held.first().attempts)
    }
}
