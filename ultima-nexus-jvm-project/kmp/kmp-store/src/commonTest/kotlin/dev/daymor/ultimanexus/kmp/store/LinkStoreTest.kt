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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/** The local link set and the queued links laid over it. */
class LinkStoreTest {

    private fun link(owner: String, target: String) = linkWrite("Row", PendingWriteKind.LINK, "tags", owner, target)

    private fun unlink(owner: String, target: String) = linkWrite("Row", PendingWriteKind.UNLINK, "tags", owner, target)

    @Test
    fun shouldHoldWhatTheServerSaidPerOwner() = runTest {
        val store = InMemoryLinkStore()

        store.replaceAll("tags", mapOf("1" to setOf("a", "b"), "2" to setOf("b")))

        assertEquals(mapOf("1" to setOf("a", "b"), "2" to setOf("b")), store.all("tags"))
        assertEquals(setOf("a", "b"), store.all("tags").targetsOf("1"))
        assertEquals(setOf("1", "2"), store.all("tags").ownersOf("b"))
    }

    @Test
    fun shouldKeepRelationshipsApart() = runTest {
        val store = InMemoryLinkStore()

        store.add("tags", "1", "a")
        store.add("playlists", "1", "p")

        assertEquals(mapOf("1" to setOf("a")), store.all("tags"))
        assertEquals(mapOf("1" to setOf("p")), store.observeAll("playlists").first())
    }

    @Test
    fun shouldReplaceTheWholeRelationshipSoARemovedLinkDisappears() = runTest {
        val store = InMemoryLinkStore()
        store.replaceAll("tags", mapOf("1" to setOf("a", "b")))

        store.replaceAll("tags", mapOf("1" to setOf("b")))

        assertEquals(mapOf("1" to setOf("b")), store.all("tags"))
    }

    @Test
    fun shouldForgetAnOwnerWithoutLinks() = runTest {
        val store = InMemoryLinkStore()
        store.add("tags", "1", "a")

        store.remove("tags", "1", "a")

        assertEquals(emptyMap(), store.all("tags"))
    }

    @Test
    fun shouldLayQueuedLinksAndUnlinksOverTheStoredOnes() {
        val stored = mapOf("1" to setOf("a", "b"))

        val visible = PendingLinks.overlay(stored, "tags", listOf(link("2", "c"), unlink("1", "a")))

        assertEquals(mapOf("1" to setOf("b"), "2" to setOf("c")), visible)
    }

    @Test
    fun shouldIgnoreOtherRelationshipsAndRowWrites() {
        val pending =
            listOf(
                linkWrite("Row", PendingWriteKind.LINK, "playlists", "1", "p"),
                PendingWrite("Row", "1", PendingWriteKind.UPDATE, body = "{}"),
            )

        assertEquals(mapOf("1" to setOf("a")), PendingLinks.overlay(mapOf("1" to setOf("a")), "tags", pending))
    }

    @Test
    fun shouldTranslateTheEndsOfAQueuedLinkToTheServersIdentities() {
        val visible =
            PendingLinks.overlay(emptyMap(), "tags", listOf(link("local-1", "local-2"))) { id ->
                if (id == "local-1") "server-1" else id
            }

        assertEquals(mapOf("server-1" to setOf("local-2")), visible)
    }
}
