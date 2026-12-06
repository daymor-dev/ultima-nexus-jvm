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

package dev.daymor.ultimanexus.kmp.client

import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * Keeps bytes in one file, replaced atomically.
 *
 * A write goes to a sibling temporary file, is flushed to disk, then renamed over the target: a crash leaves the old
 * content or the new, never a half-written file. The directory should be private to the application (on Android,
 * `Context.getNoBackupFilesDir`).
 *
 * @property file the file holding the bytes; its directory is created on the first write.
 */
public class FileBlobStorage(private val file: File) : KmpBlobStorage {

    override fun read(): ByteArray? =
        try {
            file.readBytes()
        } catch (_: java.io.FileNotFoundException) {
            null
        }

    override fun write(bytes: ByteArray) {
        val directory = file.absoluteFile.parentFile ?: throw IOException("No directory for $file")

        if (!directory.isDirectory && !directory.mkdirs() && !directory.isDirectory) {
            throw IOException("Cannot create $directory")
        }

        val temporary = File(directory, file.name + TEMPORARY_SUFFIX)

        try {
            FileOutputStream(temporary).use { out ->
                out.write(bytes)
                out.fd.sync()
            }

            if (!temporary.renameTo(file)) {
                throw IOException("Cannot replace $file")
            }
        } finally {
            temporary.delete()
        }
    }

    override fun delete() {
        if (file.exists() && !file.delete()) {
            throw IOException("Cannot delete $file")
        }
    }

    private companion object {

        /** Marks the file being written. */
        private const val TEMPORARY_SUFFIX = ".tmp"
    }
}
