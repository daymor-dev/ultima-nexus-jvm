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

package dev.daymor.ultimanexus.kmp.store.platform

import dev.daymor.ultimanexus.kmp.store.OfflineStoreFactory

/**
 * What the running platform needs, beyond the application's name, to find the place it keeps data.
 *
 * Only Android needs anything: its storage lives behind a `Context`, which no other target has. Everywhere else pass
 * nothing. A class rather than a `Context` parameter because shared code calls [platformOfflineStores] and must compile
 * for targets that have no such type.
 *
 * ```kotlin
 * // shared code
 * val stores = platformOfflineStores("my-app", host)
 * // Android entry point
 * val host = StoreHost.android(applicationContext)
 * ```
 */
public class StoreHost internal constructor(internal val native: Any?) {

    public companion object {

        /** The host of every target that needs none: desktop, iOS, the browser. */
        public val None: StoreHost = StoreHost(null)
    }
}

/** The longest application name accepted. */
internal const val MAX_APPLICATION_NAME: Int = 64

private val APPLICATION_NAME = Regex("[A-Za-z0-9][A-Za-z0-9._-]*")

/**
 * Checks an application name before it becomes part of a file path or a database name.
 *
 * Letters, digits, dot, underscore and hyphen, starting with a letter or digit, at most 64 characters. A name with a
 * separator or `..` could place the database outside the application's own directory, so those are refused rather than
 * cleaned.
 *
 * @param appName the name the application keeps its data under.
 * @return the same name.
 * @throws IllegalArgumentException when the name is not allowed.
 */
internal fun requireApplicationName(appName: String): String {
    require(appName.length <= MAX_APPLICATION_NAME && APPLICATION_NAME.matches(appName)) {
        "The application name must be 1 to $MAX_APPLICATION_NAME letters, digits, '.', '_' or '-', starting with a " +
            "letter or digit, but was '$appName'"
    }
    return appName
}

/** The file name of the database inside an application's own directory, where the platform has such a directory. */
internal const val OFFLINE_DATABASE_FILE: String = "offline.db"

/** The database name where the platform keeps every application's databases together (Android, iOS). */
internal fun offlineDatabaseName(appName: String): String = "${requireApplicationName(appName)}-$OFFLINE_DATABASE_FILE"

/**
 * Opens the stores of this application on the running platform, choosing the storage the platform has.
 * - Android: SQLite in the app's private database directory.
 * - iOS: SQLite through the native driver, in the app's database directory.
 * - JVM desktop: SQLite in the user's data directory, `XDG_DATA_HOME` or `~/.local/share` on Linux, `LOCALAPPDATA` on
 *   Windows, `~/Library/Application Support` on macOS, in a directory only the user can read.
 * - Browser: IndexedDB, shared by every tab and kept across reloads.
 * - Linux native: memory only, because no durable store is wired for it; nothing survives the process.
 *
 * A generated `OfflineData.open(transport, factory)` takes the result.
 *
 * ```kotlin
 * val data = OfflineData.open(transport, platformOfflineStores("my-app"))
 * ```
 *
 * @param appName what the application's data is filed under, see [requireApplicationName] for the allowed names.
 * @param host the platform handle; required on Android, ignored elsewhere.
 * @return the factory of the running platform.
 * @throws IllegalArgumentException when the name is not allowed, or on Android when no host with a context is given.
 */
public expect fun platformOfflineStores(appName: String, host: StoreHost = StoreHost.None): OfflineStoreFactory
