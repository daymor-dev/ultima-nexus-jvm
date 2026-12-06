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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** How a second change to one queued row is merged, and how local identities are translated. */
class LocalIdMapTest {

    private fun write(kind: PendingWriteKind, body: String? = null, baseVersion: String? = null) =
        PendingWrite("Row", "r", kind, body, baseVersion = baseVersion)

    @Test
    fun shouldKeepACreateACreateWhenItIsEditedBeforeItWasSent() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write(PendingWriteKind.SAVE, "old"))

        queue.enqueue(write(PendingWriteKind.UPDATE, "new"))

        val held = queue.pending().single()
        assertEquals(PendingWriteKind.SAVE, held.kind, "the server never saw the row, so there is nothing to update")
        assertEquals("new", held.body)
    }

    @Test
    fun shouldSendNothingForARowCreatedAndDeletedOffline() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write(PendingWriteKind.SAVE, "body"))

        queue.enqueue(write(PendingWriteKind.DELETE))

        assertTrue(queue.pending().isEmpty())
    }

    @Test
    fun shouldKeepTheVersionTheFirstEditWasBasedOn() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write(PendingWriteKind.UPDATE, "a", baseVersion = "1"))

        queue.enqueue(write(PendingWriteKind.UPDATE, "b", baseVersion = null))

        assertEquals("1", queue.pending().single().baseVersion)
        assertEquals("b", queue.pending().single().body)
    }

    @Test
    fun shouldRewriteAResolvedLocalIdentityToTheServersInABody() = runTest {
        val ids = InMemoryLocalIdMap()
        ids.expect("local-1")
        ids.resolve("local-1", "server-9")

        val body = ids.rewrite("{\"playlist\":{\"id\":\"local-1\"},\"position\":1}")

        assertEquals("{\"playlist\":{\"id\":\"server-9\"},\"position\":1}", body)
    }

    @Test
    fun shouldDeferABodyThatNamesACreateStillWaiting() = runTest {
        val ids = InMemoryLocalIdMap()
        ids.expect("local-1")

        assertFailsWith<SyncDeferred> { ids.rewrite("{\"playlist\":{\"id\":\"local-1\"}}") }
        assertFailsWith<SyncDeferred> { ids.targetOf("local-1") }
    }

    @Test
    fun shouldLeaveABodyAloneThatNamesNoLocalIdentity() = runTest {
        val ids = InMemoryLocalIdMap()
        ids.expect("local-1")

        assertEquals("{\"a\":\"b\"}", ids.rewrite("{\"a\":\"b\"}"))
        assertEquals("server-5", ids.targetOf("server-5"))
    }

    @Test
    fun shouldAnswerTheServerIdentityOnlyOnceResolved() = runTest {
        val ids = InMemoryLocalIdMap()
        ids.expect("local-1")
        assertNull(ids.serverIdOf("local-1"))
        assertEquals("local-1", ids.resolveId("local-1"))

        ids.resolve("local-1", "server-9")

        assertEquals("server-9", ids.resolveId("local-1"))
        assertEquals("server-9", ids.targetOf("local-1"))
    }
}
