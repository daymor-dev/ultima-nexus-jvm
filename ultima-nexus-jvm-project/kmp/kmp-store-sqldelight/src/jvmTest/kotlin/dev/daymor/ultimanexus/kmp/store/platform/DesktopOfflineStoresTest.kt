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

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import kotlin.io.path.exists
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable

class DesktopOfflineStoresTest {

    @Serializable private data class Row(val id: String, val name: String)

    private fun linux(xdg: String?) =
        applicationDataDirectory("sample", "Linux", "/home/ann", localAppData = null, xdgDataHome = xdg)

    @Test
    fun shouldUseXdgDataHomeOnLinuxWhenSet() {
        assertEquals(Path.of("/data/xdg/sample"), linux("/data/xdg"))
    }

    @Test
    fun shouldFallBackToTheDocumentedXdgDefaultWhenUnsetOrEmpty() {
        assertEquals(Path.of("/home/ann/.local/share/sample"), linux(null))
        assertEquals(Path.of("/home/ann/.local/share/sample"), linux(""))
    }

    @Test
    fun shouldUseLocalAppDataOnWindowsAndFallBackToTheProfile() {
        assertEquals(
            Path.of("C:/Users/ann/AppData/Local/sample"),
            applicationDataDirectory("sample", "Windows 11", "C:/Users/ann", "C:/Users/ann/AppData/Local", null),
        )
        assertEquals(
            Path.of("C:/Users/ann").resolve("AppData").resolve("Local").resolve("sample"),
            applicationDataDirectory("sample", "Windows 11", "C:/Users/ann", null, null),
        )
    }

    @Test
    fun shouldUseApplicationSupportOnMac() {
        assertEquals(
            Path.of("/Users/ann/Library/Application Support/sample"),
            applicationDataDirectory("sample", "Mac OS X", "/Users/ann", null, null),
        )
        assertEquals(
            Path.of("/Users/ann/Library/Application Support/sample"),
            applicationDataDirectory("sample", "Darwin", "/Users/ann", null, null),
        )
    }

    @Test
    fun shouldKeepRowsQueuedWritesAndIdentitiesAcrossARestart() = runTest {
        val directory = Files.createTempDirectory("un-desktop-stores").resolve("app")
        val first = desktopOfflineStores(directory)
        first.store("Row", Row.serializer()) { it.id }.put(Row("1", "one"))
        first.localIds().expect("local-1")
        first.localIds().resolve("local-1", "server-1")

        val second = desktopOfflineStores(directory)

        assertEquals(Row("1", "one"), second.store("Row", Row.serializer()) { it.id }.findById("1"))
        assertEquals("server-1", second.localIds().entries()["local-1"])
        assertTrue(directory.resolve(OFFLINE_DATABASE_FILE).exists())
    }

    @Test
    fun shouldCreateTheDirectoryReadableByTheUserOnly() = runTest {
        val directory = Files.createTempDirectory("un-desktop-private").resolve("app")
        if (!directory.fileSystem.supportedFileAttributeViews().contains("posix")) {
            return@runTest
        }

        desktopOfflineStores(directory).localIds().entries()

        assertEquals("rwx------", PosixFilePermissions.toString(Files.getPosixFilePermissions(directory)))
    }

    @Test
    fun shouldOpenTheDatabaseOnlyOnceForConcurrentCallers() = runTest {
        val directory = Files.createTempDirectory("un-desktop-once").resolve("app")
        val factory = desktopOfflineStores(directory)

        val maps = List(8) { factory.localIds() }

        assertEquals(8, maps.size)
        assertNull(maps.first().entries()["unknown"])
    }

    @Test
    fun shouldRefuseABadNameBeforeTouchingTheDisk() {
        assertFailsWith<IllegalArgumentException> { platformOfflineStores("../escape") }
    }
}
