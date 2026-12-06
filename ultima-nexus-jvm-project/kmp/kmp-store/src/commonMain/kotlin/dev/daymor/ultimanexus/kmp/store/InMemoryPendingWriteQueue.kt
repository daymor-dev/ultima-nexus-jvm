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

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * A [PendingWriteQueue] holding its changes in memory.
 *
 * The counterpart to [InMemoryEntityStore] and the default for the same reason: every target has it, so generated code
 * can queue writes before any persistent engine is wired in.
 *
 * Not durable across restarts — a queue that must survive being killed mid-flight needs a persistent implementation,
 * and that is exactly the decision this contract leaves to the wiring.
 *
 * ```kotlin
 * val queue = InMemoryPendingWriteQueue()
 *
 * queue.enqueue(PendingWrite("Company", id, PendingWriteKind.SAVE, encoded))
 * ```
 */
public class InMemoryPendingWriteQueue : PendingWriteQueue {

    private val writes = MutableStateFlow<List<PendingWrite>>(emptyList())

    private val mutex = Mutex()

    override fun observePendingCount(): Flow<Int> = writes.map { it.size }

    override fun observePending(): Flow<List<PendingWrite>> = writes

    override suspend fun enqueue(write: PendingWrite) {
        val keyed = write.withIdempotencyKey()
        mutex.withLock {
            // Merged in place rather than appended, matching the SQLDelight queue: a row's last queued
            // change keeps its position, so the implementations drain identically. The merge itself is
            // the shared followedBy rule: a create that was never sent stays a create when it is edited,
            // and a create that was already sent is left as it was with the edit queued behind it.
            val tail = writes.value.indexOfLast { it.entity == keyed.entity && it.id == keyed.id }
            writes.value =
                if (tail < 0) {
                    writes.value + keyed
                } else {
                    val replacement = writes.value[tail].followedBy(keyed)
                    writes.value.toMutableList().also {
                        it.removeAt(tail)
                        it.addAll(tail, replacement.take(1))
                        it.addAll(replacement.drop(1))
                    }
                }
        }
    }

    override suspend fun pending(): List<PendingWrite> = writes.value

    override suspend fun remove(write: PendingWrite) {
        mutex.withLock {
            // Matched on the change's key rather than on the whole value, because the entry handed back
            // after a failed attempt carries a raised attempt count and would no longer equal the one
            // that was queued, and because a change edited while it was being sent holds another key.
            writes.value = writes.value.filterNot { it.isNamedBy(write) }
        }
    }

    override suspend fun recordFailure(write: PendingWrite) {
        mutex.withLock {
            writes.value = writes.value.map { if (it.isNamedBy(write)) it.copy(attempts = it.attempts + 1) else it }
        }
    }

    override suspend fun resetAttempts(write: PendingWrite) {
        mutex.withLock { writes.value = writes.value.map { if (it.isNamedBy(write)) it.copy(attempts = 0) else it } }
    }

    override suspend fun markDispatched(write: PendingWrite) {
        mutex.withLock {
            writes.value = writes.value.map { if (it.isNamedBy(write)) it.copy(dispatched = true) else it }
        }
    }

    override suspend fun clear() {
        mutex.withLock { writes.value = emptyList() }
    }
}
