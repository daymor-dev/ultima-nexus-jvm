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
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable

/** The row the factory contract stores. */
@Serializable data class FactoryRow(val id: String, val name: String)

/**
 * What every [OfflineStoreFactory] promises, whatever it stores into.
 *
 * A durable factory is also run through [DurableOfflineStoreFactoryContract], which reopens it.
 */
abstract class OfflineStoreFactoryContract {

    /** A factory over fresh, empty storage. */
    protected abstract fun newFactory(): OfflineStoreFactory

    @Test
    fun shouldHandTheSameStoreQueueAndLinksToEveryCallerOfAnEntity() = runTest {
        val factory = newFactory()
        val store = factory.store("Row", FactoryRow.serializer()) { it.id }

        assertSame(store, factory.store("Row", FactoryRow.serializer()) { it.id })
        assertSame(factory.pendingWrites("Row"), factory.pendingWrites("Row"))
        assertSame(factory.links("Row"), factory.links("Row"))
        assertSame(factory.localIds(), factory.localIds())
    }

    @Test
    fun shouldKeepEntitiesApart() = runTest {
        val factory = newFactory()

        factory.store("A", FactoryRow.serializer()) { it.id }.put(FactoryRow("1", "one"))
        factory.pendingWrites("A").enqueue(PendingWrite("A", "1", PendingWriteKind.UPDATE, "{}"))
        factory.links("A").add("tags", "1", "t")

        assertNull(factory.store("B", FactoryRow.serializer()) { it.id }.findById("1"))
        assertEquals(0, factory.pendingWrites("B").pending().size)
        assertEquals(emptyMap(), factory.links("B").all("tags"))
    }

    @Test
    fun shouldShareOneIdentityMapAcrossEntities() = runTest {
        val factory = newFactory()

        factory.localIds().expect("local-1")
        factory.localIds().resolve("local-1", "server-1")

        assertEquals("server-1", factory.localIds().resolveId("local-1"))
    }
}

/** The part of the contract only a factory over durable storage keeps. */
abstract class DurableOfflineStoreFactoryContract : OfflineStoreFactoryContract() {

    /** A second factory over the same storage as [first], as after a restart. */
    protected abstract fun reopen(first: OfflineStoreFactory): OfflineStoreFactory

    @Test
    fun shouldKeepRowsQueuedWritesLinksAndIdentitiesAcrossARestart() = runTest {
        val first = newFactory()
        first.store("Row", FactoryRow.serializer()) { it.id }.put(FactoryRow("1", "one"))
        first.pendingWrites("Row").enqueue(PendingWrite("Row", "2", PendingWriteKind.UPDATE, "{}"))
        first.links("Row").add("tags", "1", "t")
        first.localIds().expect("local-1")
        first.localIds().resolve("local-1", "server-1")

        val second = reopen(first)

        assertEquals(FactoryRow("1", "one"), second.store("Row", FactoryRow.serializer()) { it.id }.findById("1"))
        assertEquals(listOf("2"), second.pendingWrites("Row").pending().map { it.id })
        assertEquals(mapOf("1" to setOf("t")), second.links("Row").all("tags"))
        assertEquals("server-1", second.localIds().resolveId("local-1"))
    }
}

class InMemoryOfflineStoreFactoryTest : OfflineStoreFactoryContract() {

    override fun newFactory(): OfflineStoreFactory = InMemoryOfflineStoreFactory()
}

class SnapshotOfflineStoreFactoryTest : DurableOfflineStoreFactoryContract() {

    private val snapshots = InMemorySnapshotStore()

    override fun newFactory(): OfflineStoreFactory = SnapshotOfflineStoreFactory(snapshots)

    override fun reopen(first: OfflineStoreFactory): OfflineStoreFactory = SnapshotOfflineStoreFactory(snapshots)
}
