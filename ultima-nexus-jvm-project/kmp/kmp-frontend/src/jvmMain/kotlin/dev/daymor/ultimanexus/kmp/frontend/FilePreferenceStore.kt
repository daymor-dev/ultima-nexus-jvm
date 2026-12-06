/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.kmp.frontend

import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Keeps preferences in a properties file under the user's home directory.
 *
 * A file rather than `java.util.prefs`, which on Linux writes into `~/.java/.userPrefs` and warns on stderr when it
 * cannot — noise for preferences this small. One file holds every key, so an app persisting several preferences does
 * not scatter them.
 *
 * Reads and writes move off the calling thread: touching the disk from a composition is the stall that drops frames.
 *
 * @param directory where to keep the file; defaults under the user's home.
 * @param fileName what the file is called.
 * @see PreferenceStore
 * @author Malcolm Rozé
 * @since 0.9.0
 */
public class FilePreferenceStore(
    private val directory: Path = defaultPreferenceDirectory(),
    private val fileName: String = FILE_NAME,
) : PreferenceStore {

    // Guards the read-modify-write in write(): two preferences stored at once would
    // otherwise race on one file and the later write would drop the earlier key.
    private val lock = ReentrantLock()

    override suspend fun read(key: String): String? =
        withContext(Dispatchers.IO) { lock.withLock { runCatching { load().getProperty(key) }.getOrNull() } }

    override suspend fun write(key: String, value: String) {
        withContext(Dispatchers.IO) {
            lock.withLock {
                runCatching {
                    val properties = load()
                    properties.setProperty(key, value)
                    Files.createDirectories(directory)
                    Files.newOutputStream(directory.resolve(fileName)).use { properties.store(it, null) }
                }
            }
        }
    }

    private fun load(): Properties {
        val properties = Properties()
        val file = directory.resolve(fileName)

        if (Files.exists(file)) {
            Files.newInputStream(file).use(properties::load)
        }

        return properties
    }

    private companion object {

        /** What the preferences are kept in. */
        const val FILE_NAME = "preferences.properties"
    }
}

/**
 * Where a desktop app keeps its preferences.
 *
 * Honours `XDG_CONFIG_HOME` where it is set, which is what a Linux desktop expects, and falls back to a dot-directory
 * under the home directory everywhere else.
 *
 * @return the directory preferences are kept in.
 */
public fun defaultPreferenceDirectory(): Path {
    val configHome = System.getenv("XDG_CONFIG_HOME")

    return if (configHome.isNullOrBlank()) {
        Path.of(System.getProperty("user.home"), ".ultima-nexus")
    } else {
        Path.of(configHome, "ultima-nexus")
    }
}
