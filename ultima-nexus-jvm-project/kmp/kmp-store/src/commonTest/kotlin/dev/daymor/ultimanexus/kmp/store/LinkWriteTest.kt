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

import dev.daymor.ultimanexus.kmp.client.KmpJson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

/** How a queued link is identified, merged and read back. */
class LinkWriteTest {

    private fun link(owner: String, target: String, kind: PendingWriteKind = PendingWriteKind.LINK) =
        linkWrite("Track", kind, "tags", owner, target)

    @Test
    fun shouldNameTheWholePairSoOneOwnerCanHaveManyLinksQueued() = runTest {
        val queue = InMemoryPendingWriteQueue()

        queue.enqueue(link("t1", "a"))
        queue.enqueue(link("t1", "b"))

        assertEquals(2, queue.pending().size)
        assertNotEquals(link("t1", "a").id, link("t1", "b").id)
    }

    @Test
    fun shouldNeverMergeALinkWithTheOwnersOwnQueuedChange() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(PendingWrite("Track", "t1", PendingWriteKind.UPDATE, body = "{}"))

        queue.enqueue(link("t1", "a"))

        assertEquals(listOf(PendingWriteKind.UPDATE, PendingWriteKind.LINK), queue.pending().map { it.kind })
    }

    @Test
    fun shouldKeepTheLaterIntentWhenTheSamePairIsLinkedThenUnlinked() = runTest {
        val queue = InMemoryPendingWriteQueue()

        queue.enqueue(link("t1", "a"))
        queue.enqueue(link("t1", "a", PendingWriteKind.UNLINK))

        assertEquals(
            listOf(PendingWriteKind.UNLINK),
            queue.pending().map { it.kind },
            "the pair may have been linked already, so the unlink must still reach the server",
        )
    }

    @Test
    fun shouldCarryTheRelationAndBothEndsInTheBody() = runTest {
        val body = link("t1", "a").body.orEmpty()

        assertEquals(LinkBody("tags", "t1", "a"), KmpJson.decodeFromString<LinkBody>(body))
        assertNull(link("t1", "a").baseVersion)
    }

    @Test
    fun shouldTranslateLocalIdentitiesOnBothEndsAndWaitForTheirCreates() = runTest {
        val ids = InMemoryLocalIdMap()
        ids.expect("local-owner")
        ids.expect("local-target")
        val body = link("local-owner", "local-target").body.orEmpty()

        val deferred = runCatching { ids.rewrite(body) }.exceptionOrNull()
        ids.resolve("local-owner", "s1")
        ids.resolve("local-target", "s2")

        assertEquals(true, deferred is SyncDeferred)
        assertEquals(LinkBody("tags", "s1", "s2"), KmpJson.decodeFromString<LinkBody>(ids.rewrite(body)))
    }
}
