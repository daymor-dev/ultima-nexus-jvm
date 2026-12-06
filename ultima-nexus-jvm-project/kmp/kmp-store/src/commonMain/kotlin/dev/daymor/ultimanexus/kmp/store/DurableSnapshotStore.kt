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
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Where a durable store keeps its snapshots: text under a key, surviving a restart of the application.
 *
 * The seam between the durable store implementations and the engine that holds the bytes. The stores
 * ([DurablePendingWriteQueue], [DurableLocalIdMap], [DurableEntityStore], [DurableLinkStore]) keep their state as one
 * encoded snapshot per key and replace it whole on every change, so an engine only has to read, replace and delete a
 * text value atomically — a browser database does that natively, and the contract does not leak its API into common
 * code. On the browser target, `IndexedDbSnapshotStore` is the engine.
 *
 * A write that returns has reached durable storage; a write that throws has changed nothing. The stores rely on it to
 * show only what would survive a reload. A failure caused by the storage itself (full, blocked, aborted) is thrown as a
 * [DurableStorageException] so a caller can tell "out of space" from a defect.
 *
 * Several contexts (browser tabs) may share one storage. [update] is the only way the stores change a snapshot: it
 * reads and replaces the value as one atomic step, so two contexts changing the same key never overwrite each other's
 * change. [changes] tells a store another context changed a key, and [exclusive] elects the one context that does a
 * piece of work such as draining the queue.
 *
 * ```kotlin
 * val snapshots: DurableSnapshotStore = IndexedDbSnapshotStore("my-app")
 * val queue = DurablePendingWriteQueue(snapshots, entity = "PlayEvent")
 * ```
 */
public interface DurableSnapshotStore {

    /**
     * Reads a snapshot.
     *
     * @param key the key it was written under.
     * @return the text, or `null` when nothing was written under the key.
     */
    public suspend fun read(key: String): String?

    /**
     * Replaces the snapshot under a key, atomically.
     *
     * @param key the key to write under.
     * @param value the text to keep.
     */
    public suspend fun write(key: String, value: String)

    /**
     * Removes the snapshot under a key; nothing happens when there is none.
     *
     * @param key the key to remove.
     */
    public suspend fun delete(key: String)

    /**
     * Changes the snapshot under a key as one atomic read-modify-write.
     *
     * [transform] sees the value stored at this moment, including what another context wrote a moment ago, and must be
     * quick, free of side effects and must not suspend: an engine may run it inside its storage transaction. It returns
     * the text to keep, or `null` to leave the stored value as it is (nothing is written then). Whatever it throws is
     * rethrown to the caller and nothing is written.
     *
     * @param key the key to change.
     * @param transform maps the stored text (`null` when there is none) to the text to keep, or `null` for no change.
     * @return the text stored under the key once the call finished.
     */
    public suspend fun update(key: String, transform: (stored: String?) -> String?): String?

    /** The keys other contexts changed, as they are committed; empty for an engine only one context can reach. */
    public val changes: Flow<String>
        get() = emptyFlow()

    /**
     * Runs [block] if no other context is running a block of the same name, and skips it otherwise.
     *
     * The election behind "one tab drains the queue": the holder is replaced when its context ends, and a context that
     * finds the name taken does not wait. An engine without other contexts always runs the block.
     *
     * @param T what the block returns.
     * @param name what is being guarded; unique per kind of work.
     * @param block the work.
     * @return what the block returned, or `null` when another context was already doing the work.
     */
    public suspend fun <T : Any> exclusive(name: String, block: suspend () -> T): T? = block()
}

/** Why a durable storage engine could not complete a read or a write. */
public enum class DurableStorageFailure {
    /** The browser refused the write for lack of quota or space; free data or ask for persistent storage. */
    QUOTA_EXCEEDED,

    /** The storage cannot be used at all: blocked, private mode, no IndexedDB, or the database could not be opened. */
    UNAVAILABLE,

    /** The transaction was aborted before it committed, so nothing was written. */
    ABORTED,

    /** Any other storage failure. */
    FAILED,
}

/**
 * A durable storage engine failed, and nothing was written.
 *
 * @property failure what went wrong, in terms a screen can act on.
 */
public class DurableStorageException(
    public val failure: DurableStorageFailure,
    message: String,
    cause: Throwable? = null,
) : RuntimeException("$failure: $message", cause)

/**
 * A [DurableSnapshotStore] that keeps its snapshots in memory.
 *
 * Not durable: it exists so the durable stores run, and are tested, on every target, and so an application can exercise
 * them in a test without a browser. Every store built over the same instance behaves like a tab of the same site: a
 * change one makes is announced to the others through [changes], [update] is atomic, and [exclusive] elects one caller
 * per name at a time.
 */
public class InMemorySnapshotStore : DurableSnapshotStore {

    private val values = mutableMapOf<String, String>()

    private val announced = MutableSharedFlow<String>(extraBufferCapacity = ANNOUNCEMENT_BUFFER)

    private val held = mutableSetOf<String>()

    override val changes: Flow<String> = announced.asSharedFlow()

    override suspend fun read(key: String): String? = values[key]

    override suspend fun write(key: String, value: String) {
        values[key] = value
        announced.tryEmit(key)
    }

    override suspend fun delete(key: String) {
        values.remove(key)
        announced.tryEmit(key)
    }

    override suspend fun update(key: String, transform: (stored: String?) -> String?): String? {
        val stored = values[key]
        val next = transform(stored) ?: return stored

        values[key] = next
        announced.tryEmit(key)
        return next
    }

    override suspend fun <T : Any> exclusive(name: String, block: suspend () -> T): T? {
        if (!held.add(name)) {
            return null
        }
        try {
            return block()
        } finally {
            held.remove(name)
        }
    }

    private companion object {
        const val ANNOUNCEMENT_BUFFER = 64
    }
}
