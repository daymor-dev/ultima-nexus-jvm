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

import app.cash.sqldelight.async.coroutines.awaitAsList
import dev.daymor.ultimanexus.kmp.client.newIdempotencyKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * A store database together with the lock that serialises writes to it.
 *
 * A transaction is not enough on its own. The suspending transacter tracks its enclosing transaction in the *coroutine
 * context*, while a driver over a single connection — the JDBC one on the JVM, and any driver a consumer configures
 * with one connection — holds transaction state on that connection. Two coroutines each opening a transaction therefore
 * each believe they are the outermost one, and the second `BEGIN` fails outright with "cannot start a transaction
 * within a transaction".
 *
 * Serialising writes is the fix rather than a workaround, because it is what the contract already promises: the
 * in-memory store guards its writes with the same mutex for the same reason. Reads stay unserialised — they take no
 * transaction, so they keep running while a write is in flight.
 *
 * The lock lives on this handle rather than in a registry keyed by database, because every store and queue built on one
 * handle has to share one lock — a lock owned by a single store would let a concurrent queue write collide with it —
 * and because a registry would keep every database it ever saw reachable for the life of the process.
 *
 * Writes also run on a single-threaded dispatcher. The native SQLite driver pins an open transaction to the thread that
 * began it, and every statement in a suspending transaction is a suspension point: resuming on another thread of a pool
 * leaves the driver unable to see the open transaction, so statements silently escape it and closing it fails outright.
 * One thread for the whole transaction is what keeps it atomic on Apple targets — the mutex alone only stops two
 * transactions overlapping, not one transaction migrating.
 *
 * ```kotlin
 * val database = openStoreDatabase(driver)
 * val store = SqlDelightEntityStore(database, "Company", CompanyResponse.serializer()) { it.id.orEmpty() }
 * val queue = SqlDelightPendingWriteQueue(database, entity = "Company")
 * ```
 *
 * @param database the generated database this handle owns.
 */
public class StoreHandle internal constructor(private val database: StoreDatabase) {

    private val writeLock = Mutex()

    private val writeDispatcher = Dispatchers.Default.limitedParallelism(1)

    internal val queries
        get() = database.storeQueries

    // The queue of a build from before changes carried a key lived in pendingWrite and pendingWriteVersion. Each of its
    // rows moves into pendingEntry with a key of its own, as if it had been queued now, and the old tables are emptied;
    // a database with nothing left in them does nothing.
    internal suspend fun moveLegacyPendingWrites() {

        val legacy = queries.selectLegacyPending(::LegacyPending).awaitAsList()
        if (legacy.isEmpty()) {

            return
        }
        inTransaction {
            legacy.forEach { row ->
                queries.upsertEntry(
                    entity = row.entity,
                    entryKey = newIdempotencyKey(),
                    id = row.id,
                    kind = row.kind,
                    body = row.body,
                    attempts = row.attempts,
                    baseVersion = row.baseVersion,
                    dispatched = 0L,
                    sequence = row.sequence,
                )
            }
            queries.deleteLegacyPending()
            queries.deleteLegacyPendingVersions()
        }
    }

    private class LegacyPending(
        val entity: String,
        val id: String,
        val kind: String,
        val body: String?,
        val attempts: Long,
        val baseVersion: String?,
        val sequence: Long,
    )

    internal suspend fun inTransaction(write: suspend () -> Unit) {

        writeLock.withLock { withContext(writeDispatcher) { database.transaction { write() } } }
    }
}
