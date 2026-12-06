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

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import dev.daymor.ultimanexus.kmp.store.OfflineStoreFactory
import dev.daymor.ultimanexus.kmp.store.sqldelight.SqlDelightOfflineStoreFactory
import dev.daymor.ultimanexus.kmp.store.sqldelight.openStoreDatabase
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import java.util.Locale

/**
 * The directory the operating system expects an application's data in, resolved the way each desktop OS does.
 *
 * Android and iOS hand their driver a bare file name because the platform resolves it inside the app's private
 * directory. The JVM has no such notion: a bare name resolves against the working directory, which for a Gradle-run
 * application is the checkout, so the store would land in the source tree and a moved launcher would silently open a
 * second, empty database.
 */
internal fun applicationDataDirectory(
    appName: String,
    osName: String = System.getProperty("os.name").orEmpty(),
    userHome: String = System.getProperty("user.home"),
    localAppData: String? = System.getenv("LOCALAPPDATA"),
    xdgDataHome: String? = System.getenv("XDG_DATA_HOME"),
): Path {
    val os = osName.lowercase(Locale.ROOT)
    val home = Path.of(userHome)

    return when {
        // Before Windows: "darwin" contains "win".
        os.contains("mac") || os.contains("darwin") ->
            home.resolve("Library").resolve("Application Support").resolve(appName)

        os.contains("win") ->
            localAppData?.takeIf { it.isNotBlank() }?.let { Path.of(it) }?.resolve(appName)
                ?: home.resolve("AppData").resolve("Local").resolve(appName)

        // Everything else follows the XDG Base Directory Specification, whose documented fallback when XDG_DATA_HOME is
        // unset or empty is ~/.local/share.
        else ->
            xdgDataHome?.takeIf { it.isNotBlank() }?.let { Path.of(it) }?.resolve(appName)
                ?: home.resolve(".local").resolve("share").resolve(appName)
    }
}

/**
 * Creates the application's data directory, readable by its user only where the file system has owner permissions.
 *
 * The database holds a person's rows and unsent edits, so it is not left to the default umask.
 */
internal fun createPrivateDirectory(directory: Path): Path {
    val posix = directory.fileSystem.supportedFileAttributeViews().contains("posix")

    if (posix && !Files.exists(directory)) {
        val ownerOnly = PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------"))

        Files.createDirectories(directory, ownerOnly)
    } else {
        Files.createDirectories(directory)
    }
    return directory
}

/**
 * The factory over the database file inside [directory], created on first use.
 *
 * Exposed to the module so a test can point the store at a temporary directory instead of the real one.
 */
internal fun desktopOfflineStores(directory: Path): OfflineStoreFactory = SqlDelightOfflineStoreFactory {
    val file = createPrivateDirectory(directory).resolve(OFFLINE_DATABASE_FILE)

    openStoreDatabase(JdbcSqliteDriver("jdbc:sqlite:$file"))
}

public actual fun platformOfflineStores(appName: String, host: StoreHost): OfflineStoreFactory =
    desktopOfflineStores(applicationDataDirectory(requireApplicationName(appName)))
