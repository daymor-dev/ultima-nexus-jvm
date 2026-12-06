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

import java.awt.GraphicsEnvironment
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.io.buffered
import kotlinx.io.readByteArray

/**
 * The desktop picker against the shared contract, and against what only a desktop has: real files that can vanish, be
 * unreadable, or be a directory, and a dialog that must stop waiting when its caller is cancelled.
 */
class DesktopFilePickerTest : FilePickerContract() {

    private val directory: File = createTempDirectory("desktop-picker").toFile()

    @AfterTest
    fun removeTheFiles() {
        directory.listFiles()?.forEach { it.delete() }
        directory.delete()
    }

    override fun pickerOffering(files: List<OfferedFile>, limits: FilePickerLimits): FilePicker {
        val written = files.map { offered -> File(directory, offered.name).also { it.writeBytes(offered.bytes) } }

        return DesktopFilePicker({ _, _ -> written }, limits)
    }

    private fun chosen(file: File) = DesktopFilePicker({ _, _ -> listOf(file) })

    @Test
    fun aFileIsStreamedFromDiskWhenSentAndNotWhenChosen() = runTest {
        val file = File(directory, "long.wav").also { it.writeBytes(ByteArray(1_000_000) { index -> index.toByte() }) }

        val upload = chosen(file).pick(emptyList())!!
        file.writeBytes(byteArrayOf(9, 9))

        assertEquals(1_000_000L, upload.size, "the size is what the file was when it was chosen")
        assertEquals(2, upload.open().buffered().readByteArray().size, "the bytes are read when the upload is sent")
    }

    @Test
    fun aFileThatVanishedBetweenChoosingAndSendingIsAnUnreadableFileNotAnEmptyUpload() = runTest {
        val file = File(directory, "gone.mp3").also { it.writeBytes(byteArrayOf(1)) }
        val upload = chosen(file).pick(emptyList())!!
        file.delete()

        val failure = assertFailsWith<FilePickerException> { upload.open() }

        assertEquals(FilePickRejection.UNREADABLE, failure.reason)
    }

    @Test
    fun aFileThatDoesNotExistIsRefusedAtOnce() = runTest {
        val failure = assertFailsWith<FilePickerException> { chosen(File(directory, "nothing.mp3")).pick(emptyList()) }

        assertEquals(FilePickRejection.UNREADABLE, failure.reason)
    }

    @Test
    fun aDirectoryIsNotAFile() = runTest {
        val failure = assertFailsWith<FilePickerException> { chosen(directory).pick(emptyList()) }

        assertEquals(FilePickRejection.UNREADABLE, failure.reason)
    }

    @Test
    fun anAudioFileIsGivenAnAudioTypeWhicheverWayThePlatformKnowsIt() = runTest {
        val file = File(directory, "take.opus").also { it.writeBytes(byteArrayOf(1)) }

        // The platform's own table may call Opus audio/ogg; the shared extension table says audio/opus.
        assertTrue(chosen(file).pick(emptyList())!!.contentType.startsWith("audio/"))
    }

    @Test
    fun aFileWithNoExtensionIsGenericBinary() = runTest {
        val file = File(directory, "README").also { it.writeBytes(byteArrayOf(1)) }

        assertEquals("application/octet-stream", chosen(file).pick(emptyList())!!.contentType)
    }

    @Test
    fun theChooserIsToldWhichTypesAndHowManyWereAsked() = runTest {
        var seen: Pair<List<String>, Boolean>? = null
        val picker =
            DesktopFilePicker({ types, multiple ->
                seen = types to multiple
                emptyList()
            })

        assertNull(picker.pick(listOf("audio/*")))
        assertEquals(listOf("audio/*") to false, seen)
        picker.pickMany(listOf("image/png"))
        assertEquals(listOf("image/png") to true, seen)
    }

    @Test
    fun aDialogStillOpenWhenTheCallerIsCancelledDoesNotKeepTheCallerWaiting() = runTest {
        val opened = CompletableDeferred<Unit>()
        val picker =
            DesktopFilePicker({ _, _ ->
                opened.complete(Unit)
                CompletableDeferred<List<File>>().await()
            })

        val pending = launch(start = CoroutineStart.UNDISPATCHED) { picker.pick(emptyList()) }
        opened.await()
        pending.cancelAndJoin()

        assertTrue(pending.isCancelled)
    }

    @Test
    fun withNoDisplayTheDefaultDialogSaysSoInsteadOfHanging() = runTest {
        if (!GraphicsEnvironment.isHeadless()) {
            return@runTest
        }

        val failure = assertFailsWith<FilePickerException> { AwtFileChooser().choose(emptyList(), multiple = false) }

        assertEquals(FilePickRejection.UNAVAILABLE, failure.reason)
    }
}
