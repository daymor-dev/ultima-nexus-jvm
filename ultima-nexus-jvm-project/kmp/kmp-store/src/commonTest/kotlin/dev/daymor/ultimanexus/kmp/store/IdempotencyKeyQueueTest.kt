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

import dev.daymor.ultimanexus.kmp.client.idempotencyKeyHeaders
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json

/** The idempotency key of a queued write: minted once at enqueue, kept while it is the same write, never shared. */
class IdempotencyKeyQueueTest {

    private fun write(id: String, kind: PendingWriteKind = PendingWriteKind.UPDATE, body: String? = "b-$id") =
        PendingWrite("Row", id, kind, body)

    @Test
    fun shouldMintAKeyWhenTheQueueAcceptsAWrite() = runTest {
        val queue = InMemoryPendingWriteQueue()

        queue.enqueue(write("1"))

        assertNotNull(queue.pending().single().idempotencyKey)
    }

    @Test
    fun shouldKeepAKeyTheWriteAlreadyHas() = runTest {
        val queue = InMemoryPendingWriteQueue()

        queue.enqueue(write("1").copy(idempotencyKey = "given"))

        assertEquals("given", queue.pending().single().idempotencyKey)
    }

    @Test
    fun shouldNeverShareAKeyBetweenTwoWrites() = runTest {
        val queue = InMemoryPendingWriteQueue()

        repeat(20) { queue.enqueue(write("$it")) }

        assertEquals(20, queue.pending().mapNotNull { it.idempotencyKey }.toSet().size)
    }

    @Test
    fun shouldKeepTheKeyThroughFailedAttempts() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1"))
        val key = queue.pending().single().idempotencyKey

        queue.recordFailure(write("1"))
        queue.recordFailure(write("1"))

        assertEquals(key, queue.pending().single().idempotencyKey)
    }

    @Test
    fun shouldKeepTheKeyWhenTheSameWriteIsQueuedAgain() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1"))
        val key = queue.pending().single().idempotencyKey

        queue.enqueue(write("1"))

        assertEquals(key, queue.pending().single().idempotencyKey, "the same request is the same write")
    }

    @Test
    fun shouldKeepTheKeyWhenAStuckWriteIsRetried() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1"))
        queue.recordFailure(write("1"))
        val stuck = queue.pending().single()

        queue.enqueue(stuck.copy(attempts = 0))

        assertEquals(stuck.idempotencyKey, queue.pending().single().idempotencyKey)
        assertEquals(0, queue.pending().single().attempts)
    }

    @Test
    fun shouldGiveAChangedRequestAKeyOfItsOwn() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1", body = "first"))
        val first = queue.pending().single().idempotencyKey

        queue.enqueue(write("1", body = "second"))

        assertNotEquals(first, queue.pending().single().idempotencyKey, "one key must not name two bodies")
    }

    @Test
    fun shouldGiveAnEditedCreateAKeyOfItsOwnBecauseItsBodyChanged() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1", PendingWriteKind.SAVE, "first"))
        val first = queue.pending().single().idempotencyKey

        queue.enqueue(write("1", PendingWriteKind.UPDATE, "edited"))

        val merged = queue.pending().single()
        assertEquals(PendingWriteKind.SAVE, merged.kind)
        assertNotEquals(first, merged.idempotencyKey)
        assertNotNull(merged.idempotencyKey)
    }

    @Test
    fun shouldKeepTheCreatesKeyWhenAnEditLeavesItsBodyUnchanged() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1", PendingWriteKind.SAVE, "same"))
        val first = queue.pending().single().idempotencyKey

        queue.enqueue(write("1", PendingWriteKind.UPDATE, "same"))

        assertEquals(first, queue.pending().single().idempotencyKey)
    }

    @Test
    fun shouldGiveAKeylessWriteTheKeyOfTheRequestThatReplacesIt() {
        val old = write("1")

        val merged = old.coalescedWith(write("1").copy(idempotencyKey = "new"))

        assertEquals("new", merged?.idempotencyKey, "a write from before keys existed has none to keep")
    }

    @Test
    fun shouldDecodeAWriteSerialisedBeforeKeysExisted() {
        val decoded =
            Json.decodeFromString<PendingWrite>("""{"entity":"Row","id":"1","kind":"SAVE","body":"{}","attempts":2}""")

        assertNull(decoded.idempotencyKey)
        assertEquals(2, decoded.attempts)
    }

    @Test
    fun shouldNameABatchByItsMembersInOrderAndByNothingElse() {
        val a = write("a").copy(idempotencyKey = "key-a")
        val b = write("b").copy(idempotencyKey = "key-b")

        val key = batchIdempotencyKey(listOf(a, b))

        assertEquals(key, batchIdempotencyKey(listOf(a, b)), "a retry of the same run carries the same key")
        assertNotEquals(key, batchIdempotencyKey(listOf(b, a)))
        assertNotEquals(key, batchIdempotencyKey(listOf(a)))
        assertNotEquals(key, batchIdempotencyKey(listOf(a, b.copy(idempotencyKey = "key-c"))), "a changed member")
        assertNotEquals("key-a", key)
    }

    @Test
    fun shouldProduceAKeyTheHeaderCanCarryForABatch() {
        val key = batchIdempotencyKey(listOf(write("a").copy(idempotencyKey = "key-a")))

        assertNotNull(key)
        assertEquals(1, idempotencyKeyHeaders(key).size)
    }

    @Test
    fun shouldNotKeyABatchWithAKeylessMember() {
        assertNull(batchIdempotencyKey(listOf(write("a").copy(idempotencyKey = "k"), write("b"))))
        assertNull(batchIdempotencyKey(emptyList()))
    }
}
