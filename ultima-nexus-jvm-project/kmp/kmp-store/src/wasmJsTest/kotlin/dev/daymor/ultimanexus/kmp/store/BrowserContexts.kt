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

@file:OptIn(ExperimentalWasmJsInterop::class)

package dev.daymor.ultimanexus.kmp.store

import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny
import kotlin.js.Promise

// JavaScript helpers of the browser tests: other browsing contexts, storage that fails the way a browser does, and a
// database transaction held open on purpose. They are test fixtures; the production store has no hook for them.

/** Creates a same-origin iframe, a second browsing context with its own IndexedDB factory. */
@JsFun(
    """() => {
    const frame = document.createElement('iframe');
    frame.style.display = 'none';
    document.body.appendChild(frame);
    return frame;
}"""
)
internal external fun openContext(): JsAny

/** The IndexedDB factory of a context made by [openContext]. */
@JsFun("(frame) => frame.contentWindow.indexedDB") internal external fun factoryOf(frame: JsAny): JsAny

/** Ends a context as closing its tab does: the browser tears its documents and connections down. */
@JsFun("(frame) => frame.remove()") internal external fun closeContext(frame: JsAny)

/**
 * An IndexedDB factory over the real one whose transactions abort right after a request succeeded and report [reason]
 * (an error name such as `QuotaExceededError`): the request says success, the transaction never commits.
 */
@JsFun(
    """(reason) => {
    const real = globalThis.indexedDB;
    const wrap = (target, handlers) => new Proxy(target, {
        get(t, p) { if (p in handlers) return handlers[p](t); const v = t[p]; return typeof v === 'function' ? v.bind(t) : v; },
        set(t, p, v) { t[p] = v; return true; }
    });
    return {
        open(name, version) {
            return wrap(real.open(name, version), {
                result: (request) => wrap(request.result, {
                    transaction: (db) => (...args) => {
                        const transaction = db.transaction(...args);
                        let aborted = false;
                        return wrap(transaction, {
                            error: () => aborted ? { name: reason, message: 'simulated ' + reason } : null,
                            objectStore: (t) => (storeName) => wrap(t.objectStore(storeName), {
                                put: (store) => (...putArgs) => {
                                    const request = store.put(...putArgs);
                                    request.addEventListener('success', () => { aborted = true; t.abort(); });
                                    return request;
                                }
                            })
                        });
                    }
                })
            });
        }
    };
}"""
)
internal external fun abortingFactory(reason: String): JsAny

/** An IndexedDB factory whose database cannot be opened, as in a blocked or private context. */
@JsFun("(reason) => ({ open() { throw { name: reason, message: 'storage is not available' }; } })")
internal external fun unavailableFactory(reason: String): JsAny

/**
 * Opens [databaseName] on its own connection and keeps a read-write transaction busy for [milliseconds]; resolves once
 * that transaction is running, so a write issued afterwards must queue behind it.
 */
@JsFun(
    """(name, milliseconds) => new Promise((started) => {
    const request = indexedDB.open(name, 1);
    request.onsuccess = () => {
        const db = request.result;
        const transaction = db.transaction('snapshots', 'readwrite');
        const store = transaction.objectStore('snapshots');
        const end = performance.now() + milliseconds;
        const spin = () => { if (performance.now() < end) store.get('busy').onsuccess = spin; };
        store.get('busy').onsuccess = () => { started('running'); spin(); };
        transaction.oncomplete = () => db.close();
    };
})"""
)
internal external fun holdTransaction(name: String, milliseconds: Int): Promise<JsAny?>

/** Replaces what the browser's StorageManager answers; undefined values remove the method. Returns a restorer. */
@JsFun(
    """(persist, persisted, usage, quota) => {
    const storage = navigator.storage;
    storage.persist = persist === 'missing' ? undefined : () => persist === 'reject' ? Promise.reject(new Error('no')) : Promise.resolve(persist === 'yes');
    storage.persisted = () => Promise.resolve(persisted);
    storage.estimate = () => Promise.resolve({ usage, quota });
    return () => { delete storage.persist; delete storage.persisted; delete storage.estimate; };
}"""
)
internal external fun fakeStorageManager(persist: String, persisted: Boolean, usage: Int, quota: Int): JsAny

@JsFun("(restore) => restore()") internal external fun restoreStorageManager(restore: JsAny)
