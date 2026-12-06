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

package dev.daymor.ultimanexus.kmp.store.sqldelight

import dev.daymor.ultimanexus.kmp.store.EntityStore
import dev.daymor.ultimanexus.kmp.store.LinkStore
import dev.daymor.ultimanexus.kmp.store.LocalIdMap
import dev.daymor.ultimanexus.kmp.store.OfflineStoreFactory
import dev.daymor.ultimanexus.kmp.store.PendingWriteQueue
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.KSerializer

/**
 * An [OfflineStoreFactory] over one SQLite database opened through SQLDelight.
 *
 * The database is opened on first use and shared by every store, queue and map the factory hands out: two handles over
 * one file would each hold their own write lock, and a queue must commit through the same transaction as the store it
 * guards. Opening is serialised, so concurrent first callers cannot open two handles.
 *
 * ```kotlin
 * val factory = SqlDelightOfflineStoreFactory { openStoreDatabase(JdbcSqliteDriver("jdbc:sqlite:app.db")) }
 * ```
 *
 * @param openHandle opens the database on the platform's driver; called at most once, successfully.
 */
public class SqlDelightOfflineStoreFactory(private val openHandle: suspend () -> StoreHandle) : OfflineStoreFactory {

    private val lock = Mutex()

    private var handle: StoreHandle? = null

    private suspend fun handle(): StoreHandle = lock.withLock { handle ?: openHandle().also { handle = it } }

    override suspend fun <T : Any> store(
        entity: String,
        serializer: KSerializer<T>,
        idOf: (T) -> String,
    ): EntityStore<T> = SqlDelightEntityStore(handle(), entity, serializer, identity = idOf)

    override suspend fun pendingWrites(entity: String): PendingWriteQueue =
        SqlDelightPendingWriteQueue(handle(), entity)

    override suspend fun links(entity: String): LinkStore = SqlDelightLinkStore(handle(), entity)

    override suspend fun localIds(): LocalIdMap = SqlDelightLocalIdMap(handle())
}
