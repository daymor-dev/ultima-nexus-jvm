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

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.KSerializer

/**
 * Opens the stores, queues and identity map of one application on the running platform.
 *
 * A generated `OfflineData` bundle asks this for everything its repositories keep, so a platform decides in one place
 * where the data lives (a SQLite file, IndexedDB, memory) and generated code never names a database engine.
 *
 * An interface rather than an `expect class`: the platforms need different inputs to open their storage, and
 * expect/actual classes are still a Beta language feature. Every call with the same entity returns the same instance,
 * because the store and the queue of an entity must be shared by everything that reads or writes it.
 */
public interface OfflineStoreFactory {

    /**
     * The store holding one entity's rows.
     *
     * @param entity the name the rows are filed under, the entity's simple name.
     * @param serializer how a row is written to the store.
     * @param idOf the identity a row is keyed by.
     */
    public suspend fun <T : Any> store(entity: String, serializer: KSerializer<T>, idOf: (T) -> String): EntityStore<T>

    /** The durable queue of one entity's unsent writes. */
    public suspend fun pendingWrites(entity: String): PendingWriteQueue

    /** The store of one entity's relationship links, which keeps a link readable offline. */
    public suspend fun links(entity: String): LinkStore

    /**
     * The map from the identities rows were queued under to the ones the server gave them.
     *
     * One map for every entity, because a queued write names rows of other entities: an entry names its parent.
     */
    public suspend fun localIds(): LocalIdMap
}

/**
 * Keeps everything in memory: nothing survives the process.
 *
 * What a target without durable storage gets, and what tests use. The rest of the client cannot tell the difference
 * from a durable factory.
 */
public class InMemoryOfflineStoreFactory : OfflineStoreFactory {

    private val lock = Mutex()

    private val stores = mutableMapOf<String, EntityStore<*>>()

    private val queues = mutableMapOf<String, PendingWriteQueue>()

    private val linkStores = mutableMapOf<String, LinkStore>()

    private val ids = InMemoryLocalIdMap()

    @Suppress("UNCHECKED_CAST")
    override suspend fun <T : Any> store(
        entity: String,
        serializer: KSerializer<T>,
        idOf: (T) -> String,
    ): EntityStore<T> = lock.withLock { stores.getOrPut(entity) { InMemoryEntityStore(idOf) } as EntityStore<T> }

    override suspend fun pendingWrites(entity: String): PendingWriteQueue =
        lock.withLock { queues.getOrPut(entity) { InMemoryPendingWriteQueue() } }

    override suspend fun links(entity: String): LinkStore =
        lock.withLock { linkStores.getOrPut(entity) { InMemoryLinkStore() } }

    override suspend fun localIds(): LocalIdMap = ids
}

/**
 * Keeps everything in a [DurableSnapshotStore], so queued writes and rows survive a restart wherever that store does.
 *
 * The browser's factory: `SnapshotOfflineStoreFactory(IndexedDbSnapshotStore(name))`. Any snapshot store works, which
 * is also what lets this be tested on every target.
 *
 * ```kotlin
 * val factory = SnapshotOfflineStoreFactory(IndexedDbSnapshotStore("my-app"))
 * ```
 *
 * @param snapshots where the snapshots are kept.
 */
public class SnapshotOfflineStoreFactory(private val snapshots: DurableSnapshotStore) : OfflineStoreFactory {

    private val lock = Mutex()

    private val stores = mutableMapOf<String, EntityStore<*>>()

    private val queues = mutableMapOf<String, PendingWriteQueue>()

    private val linkStores = mutableMapOf<String, LinkStore>()

    private val ids = DurableLocalIdMap(snapshots)

    @Suppress("UNCHECKED_CAST")
    override suspend fun <T : Any> store(
        entity: String,
        serializer: KSerializer<T>,
        idOf: (T) -> String,
    ): EntityStore<T> =
        lock.withLock {
            stores.getOrPut(entity) { DurableEntityStore(snapshots, entity, serializer, identity = idOf) }
                as EntityStore<T>
        }

    override suspend fun pendingWrites(entity: String): PendingWriteQueue =
        lock.withLock { queues.getOrPut(entity) { DurablePendingWriteQueue(snapshots, entity) } }

    override suspend fun links(entity: String): LinkStore =
        lock.withLock { linkStores.getOrPut(entity) { DurableLinkStore(snapshots, entity) } }

    override suspend fun localIds(): LocalIdMap = ids
}
