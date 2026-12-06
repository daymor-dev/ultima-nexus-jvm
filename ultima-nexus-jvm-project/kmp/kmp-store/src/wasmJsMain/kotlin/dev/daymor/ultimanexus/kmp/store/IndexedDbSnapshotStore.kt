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

@file:OptIn(ExperimentalWasmJsInterop::class, DelicateCoroutinesApi::class)

package dev.daymor.ultimanexus.kmp.store

import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny
import kotlin.js.JsString
import kotlin.js.Promise
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.await
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.promise

/**
 * What the browser says about this site's storage.
 *
 * @property persistent whether the browser will keep the data until the user clears it; `false` means it may evict it
 *   under storage pressure (and Safari after seven days without a visit).
 * @property usageBytes the bytes the site uses, an estimate; `null` when the browser does not say.
 * @property quotaBytes the bytes the site may use, an estimate; `null` when the browser does not say.
 */
public data class StorageStatus(val persistent: Boolean, val usageBytes: Long?, val quotaBytes: Long?)

/**
 * A [DurableSnapshotStore] backed by the browser's IndexedDB, so queued writes, the identity map and stored rows
 * survive a reload, a closed tab and a browser restart, and are shared safely by every tab of the site.
 *
 * One database holds every snapshot as a text value under its key. Every call is one IndexedDB transaction and returns
 * only when that transaction has committed (`complete`), so a call that returned is on disk and a call that failed
 * changed nothing. A change ([update]) reads and replaces the value in the same read-write transaction; the browser
 * serialises such transactions across tabs, so two tabs can never overwrite each other's change. A committed change is
 * announced to the other tabs on a `BroadcastChannel`, so their observers follow, and [exclusive] elects one tab for
 * work such as draining the queue with the Web Locks API (`ifAvailable`; the lock is released by the browser when its
 * tab ends). Each instance owns its own connection, like each tab does; a connection the browser closes or another tab
 * asks to close is reopened on the next call.
 *
 * ```kotlin
 * val snapshots = IndexedDbSnapshotStore("my-app")
 * val queue = DurablePendingWriteQueue(snapshots, entity = "PlayEvent")
 * val ids = DurableLocalIdMap(snapshots)
 * ```
 *
 * Failures are typed: a full or evicted-quota database throws [DurableStorageException] with
 * [DurableStorageFailure.QUOTA_EXCEEDED]; storage that is blocked, absent (private mode of older browsers) or cannot be
 * opened throws [DurableStorageFailure.UNAVAILABLE]; a transaction the browser aborts throws
 * [DurableStorageFailure.ABORTED]. Nothing is half written. Browsers may evict a site's storage under pressure unless
 * it is persistent: ask with [requestPersistence] and read [storageStatus].
 *
 * Web Locks and `BroadcastChannel` need a secure context (HTTPS or localhost). Elsewhere [exclusive] runs the block in
 * the calling tab without election, and [changes] stay quiet; the data itself stays safe because [update] is atomic.
 *
 * @param databaseName the IndexedDB database to use; give each application its own.
 */
public class IndexedDbSnapshotStore internal constructor(internal val databaseName: String, factory: JsAny?) :
    DurableSnapshotStore {

    /** Opens the application's database in the browser's IndexedDB. */
    public constructor(databaseName: String = "ultima-nexus-store") : this(databaseName, null)

    private val handle: JsAny = createHandle(factory, databaseName)

    override suspend fun read(key: String): String? = outcome(runTransaction(handle, "get", key, null).await())

    override suspend fun write(key: String, value: String) {
        outcome(runTransaction(handle, "put", key, value).await())
    }

    override suspend fun delete(key: String) {
        outcome(runTransaction(handle, "delete", key, null).await())
    }

    override suspend fun update(key: String, transform: (stored: String?) -> String?): String? {
        var failure: Throwable? = null
        val result =
            runUpdate(handle, key) { stored ->
                try {
                    transform(stored?.toString())?.toJsString()
                } catch (thrown: Throwable) {
                    // An exception must not cross into JavaScript: it would abort the transaction with no cause.
                    failure = thrown
                    null
                }
            }
        failure?.let { throw it }
        return outcome(result.await())
    }

    override val changes: Flow<String> = callbackFlow {
        val channel = listen(databaseName) { key -> trySend(key.toString()) }
        awaitClose { closeChannel(channel) }
    }

    override suspend fun <T : Any> exclusive(name: String, block: suspend () -> T): T? {
        var result: Result<T>? = null
        val code = coroutineScope {
            requestLock(handle, name) {
                    promise<JsAny?> {
                        result = runCatching { block() }
                        null
                    }
                }
                .await()
                .toString()
        }
        return when (code) {
            LOCK_UNSUPPORTED -> block()
            LOCK_TAKEN -> null
            LOCK_RAN -> checkNotNull(result) { "the guarded block did not run" }.getOrThrow()
            else -> throw failureOf(code)
        }
    }

    /**
     * Asks the browser not to evict this site's storage without being told.
     *
     * @return whether the storage is now persistent; `false` when the browser declined or does not support the request.
     */
    public suspend fun requestPersistence(): Boolean = requestPersistentStorage().await().toString() == "1"

    /**
     * Reads whether the storage is persistent and how much of the quota is used.
     *
     * @return what the browser reports; the byte counts are `null` where it does not say.
     */
    public suspend fun storageStatus(): StorageStatus {
        val parts = readStorageStatus().await().toString().split(SEPARATOR)

        return StorageStatus(
            persistent = parts[0] == "1",
            usageBytes = parts[1].toLongOrNull(),
            quotaBytes = parts[2].toLongOrNull(),
        )
    }

    /** Closes this instance's connection and channel; a later call opens them again. */
    public fun close() {
        closeHandle(handle)
    }

    private fun outcome(raw: JsAny?): String? {
        val text = raw.toString()

        return when (text.firstOrNull()) {
            NOTHING -> null
            VALUE -> text.substring(1)
            else -> throw failureOf(text)
        }
    }

    private fun failureOf(text: String): DurableStorageException {
        val name = text.drop(1).substringBefore(SEPARATOR)
        val message = text.substringAfter(SEPARATOR, name)

        return DurableStorageException(failureKind(name), "$name: $message")
    }

    private fun failureKind(name: String): DurableStorageFailure =
        when (name) {
            "QuotaExceededError" -> DurableStorageFailure.QUOTA_EXCEEDED
            "AbortError" -> DurableStorageFailure.ABORTED
            "NotSupportedError",
            "SecurityError",
            "InvalidStateError",
            "UnknownError",
            "VersionError",
            "BlockedError",
            "NotAllowedError" -> DurableStorageFailure.UNAVAILABLE
            else -> DurableStorageFailure.FAILED
        }

    private companion object {
        const val NOTHING = 'N'
        const val VALUE = 'V'
        const val SEPARATOR = "\u0000"
        const val LOCK_UNSUPPORTED = "U"
        const val LOCK_TAKEN = "S"
        const val LOCK_RAN = "R"
    }
}

// The snippets below are the only JavaScript in the module. Every promise they return resolves to text, never rejects:
// 'N' (nothing), 'V' + the value, or 'E' + the DOMException name + NUL + its message, so a storage failure reaches
// Kotlin as data and is typed there. A call settles on the transaction's `complete`, because only that means the write
// is durable (a request's `success` comes first and the transaction can still abort, for example on quota).
@JsFun(
    """(factory, name) => {
    const handle = { name, db: null, opening: null, channel: null };
    handle.open = () => {
        if (handle.db) return Promise.resolve(handle.db);
        if (!handle.opening) {
            handle.opening = new Promise((resolve, reject) => {
                const idb = factory || globalThis.indexedDB;
                if (!idb) { reject({ name: 'NotSupportedError', message: 'IndexedDB is not available' }); return; }
                const request = idb.open(name, 1);
                request.onupgradeneeded = () => {
                    if (!request.result.objectStoreNames.contains('snapshots')) request.result.createObjectStore('snapshots');
                };
                request.onsuccess = () => {
                    const db = request.result;
                    const lost = () => { handle.db = null; handle.opening = null; };
                    db.onversionchange = () => { db.close(); lost(); };
                    db.onclose = lost;
                    handle.db = db;
                    resolve(db);
                };
                request.onerror = () => reject(request.error);
                request.onblocked = () => reject({ name: 'BlockedError', message: 'IndexedDB is blocked by another tab' });
            }).catch((e) => { handle.opening = null; throw e; });
        }
        return handle.opening;
    };
    handle.post = (key) => {
        if (typeof BroadcastChannel === 'undefined') return;
        if (!handle.channel) handle.channel = new BroadcastChannel('ultima-nexus-idb:' + name);
        handle.channel.postMessage(key);
    };
    handle.fail = (e) => 'E' + ((e && e.name) || 'Error') + '\u0000' + ((e && e.message) || String(e));
    return handle;
}"""
)
private external fun createHandle(factory: JsAny?, name: String): JsAny

@JsFun(
    """(handle, operation, key, value) => handle.open().then((db) => new Promise((resolve, reject) => {
    const transaction = db.transaction('snapshots', operation === 'get' ? 'readonly' : 'readwrite');
    const store = transaction.objectStore('snapshots');
    const request = operation === 'put' ? store.put(value, key) : operation === 'get' ? store.get(key) : store.delete(key);
    let result = 'N';
    request.onsuccess = () => { if (operation === 'get' && typeof request.result === 'string') result = 'V' + request.result; };
    transaction.oncomplete = () => { if (operation !== 'get') handle.post(key); resolve(result); };
    transaction.onabort = () => reject(transaction.error || { name: 'AbortError', message: 'IndexedDB transaction aborted' });
})).catch(handle.fail)"""
)
private external fun runTransaction(handle: JsAny, operation: String, key: String, value: String?): Promise<JsString>

@JsFun(
    """(handle, key, transform) => handle.open().then((db) => new Promise((resolve, reject) => {
    const transaction = db.transaction('snapshots', 'readwrite');
    const store = transaction.objectStore('snapshots');
    const read = store.get(key);
    let result = 'N';
    let wrote = false;
    // The change is computed in the read's callback, while the transaction is still active, so nothing can run
    // between the read and the write: that is what makes the update atomic across tabs.
    read.onsuccess = () => {
        const stored = typeof read.result === 'string' ? read.result : null;
        const next = transform(stored);
        const kept = next === null || next === undefined ? stored : next;
        if (kept !== null) result = 'V' + kept;
        if (kept !== stored) { store.put(kept, key); wrote = true; }
    };
    transaction.oncomplete = () => { if (wrote) handle.post(key); resolve(result); };
    transaction.onabort = () => reject(transaction.error || { name: 'AbortError', message: 'IndexedDB transaction aborted' });
})).catch(handle.fail)"""
)
private external fun runUpdate(handle: JsAny, key: String, transform: (JsString?) -> JsString?): Promise<JsString>

@JsFun(
    """(handle, lockName, body) => {
    const locks = globalThis.navigator && globalThis.navigator.locks;
    if (!locks) return Promise.resolve('U');
    return locks.request(handle.name + ':' + lockName, { ifAvailable: true }, (lock) => lock === null ? 'S' : body().then(() => 'R'))
        .catch(handle.fail);
}"""
)
private external fun requestLock(handle: JsAny, lockName: String, body: () -> Promise<JsAny?>): Promise<JsString>

@JsFun(
    """(name, onKey) => {
    if (typeof BroadcastChannel === 'undefined') return null;
    const channel = new BroadcastChannel('ultima-nexus-idb:' + name);
    channel.onmessage = (event) => onKey(String(event.data));
    return channel;
}"""
)
private external fun listen(name: String, onKey: (JsString) -> Unit): JsAny?

@JsFun("(channel) => { if (channel) channel.close(); }") private external fun closeChannel(channel: JsAny?)

@JsFun(
    """(handle) => {
    if (handle.db) { handle.db.close(); handle.db = null; }
    handle.opening = null;
    if (handle.channel) { handle.channel.close(); handle.channel = null; }
}"""
)
private external fun closeHandle(handle: JsAny)

@JsFun(
    """() => {
    const storage = globalThis.navigator && globalThis.navigator.storage;
    if (!storage || !storage.persist) return Promise.resolve('0');
    return storage.persist().then((granted) => granted ? '1' : '0', () => '0');
}"""
)
private external fun requestPersistentStorage(): Promise<JsString>

@JsFun(
    """() => {
    const storage = globalThis.navigator && globalThis.navigator.storage;
    const persisted = storage && storage.persisted ? storage.persisted().then((p) => p ? '1' : '0', () => '0') : Promise.resolve('0');
    const estimate = storage && storage.estimate ? storage.estimate().then((e) => e, () => ({})) : Promise.resolve({});
    return Promise.all([persisted, estimate]).then(([p, e]) => p + '\u0000' + (e.usage ?? '') + '\u0000' + (e.quota ?? ''));
}"""
)
private external fun readStorageStatus(): Promise<JsString>
