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

package dev.daymor.ultimanexus.kmp.frontend

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.io.buffered
import kotlinx.io.readByteArray

/**
 * What every platform [FilePicker] must do, written once and run against each platform's implementation.
 *
 * A subclass supplies a picker whose chooser will offer exactly the given files, so the rules that are the same
 * everywhere -- nothing chosen is null, the order is kept, content is read lazily and again for a retry, the limits
 * hold -- are not re-argued per platform. What a platform adds (a dialog on the event thread, a base64 slice read) is
 * tested in that platform's own tests.
 */
abstract class FilePickerContract {

    /** A file the fake chooser offers. */
    class OfferedFile(val name: String, val type: String?, val bytes: ByteArray)

    /** A picker whose chooser offers [files] (empty: the person dismissed it), under [limits]. */
    protected abstract fun pickerOffering(files: List<OfferedFile>, limits: FilePickerLimits): FilePicker

    private fun file(name: String, size: Int = 3, type: String? = null) =
        OfferedFile(name, type, ByteArray(size) { (it + 1).toByte() })

    @Test
    fun aDismissedChooserIsNothingChosen() = runTest {
        val picker = pickerOffering(emptyList(), FilePickerLimits())

        assertNull(picker.pick(emptyList()))
        assertTrue(picker.pickMany(emptyList()).isEmpty())
    }

    @Test
    fun aChosenFileCarriesItsNameTypeSizeAndContent() = runTest {
        val picker = pickerOffering(listOf(file("take.flac", type = "audio/flac")), FilePickerLimits())

        val chosen = picker.pick(listOf("audio/*"))!!

        assertEquals("take.flac", chosen.filename)
        assertEquals("audio/flac", chosen.contentType)
        assertEquals(3L, chosen.size)
        assertEquals(listOf<Byte>(1, 2, 3), chosen.open().buffered().readByteArray().toList())
    }

    @Test
    fun theContentOpensAgainForARetry() = runTest {
        val chosen = pickerOffering(listOf(file("a.bin")), FilePickerLimits()).pick(emptyList())!!

        assertEquals(3, chosen.open().buffered().readByteArray().size)
        assertEquals(3, chosen.open().buffered().readByteArray().size)
    }

    @Test
    fun severalFilesKeepTheOrderTheChooserReportedThem() = runTest {
        val picker = pickerOffering(listOf(file("b.bin"), file("a.bin"), file("c.bin")), FilePickerLimits())

        assertEquals(listOf("b.bin", "a.bin", "c.bin"), picker.pickMany(emptyList()).map { it.filename })
    }

    @Test
    fun aFileOverTheSizeLimitIsRefusedWithATypedReason() = runTest {
        val picker = pickerOffering(listOf(file("big.bin", size = 11)), FilePickerLimits(maxBytes = 10))

        assertEquals(
            FilePickRejection.TOO_LARGE,
            assertFailsWith<FilePickerException> { picker.pick(emptyList()) }.reason,
        )
    }

    @Test
    fun aFileOfATypeThatWasNotAskedForIsRefusedWithATypedReason() = runTest {
        val picker = pickerOffering(listOf(file("a.png", type = "image/png")), FilePickerLimits())

        assertEquals(
            FilePickRejection.TYPE_NOT_ALLOWED,
            assertFailsWith<FilePickerException> { picker.pick(listOf("audio/*")) }.reason,
        )
    }

    @Test
    fun moreFilesThanTheLimitAreRefusedWithATypedReason() = runTest {
        val picker = pickerOffering(listOf(file("a.bin"), file("b.bin"), file("c.bin")), FilePickerLimits(maxFiles = 2))

        assertEquals(
            FilePickRejection.TOO_MANY_FILES,
            assertFailsWith<FilePickerException> { picker.pickMany(emptyList()) }.reason,
        )
    }

    @Test
    fun aFileWithNoUsableNameIsStillNamed() = runTest {
        val chosen = pickerOffering(listOf(file("...")), FilePickerLimits()).pick(emptyList())!!

        assertEquals("attachment", chosen.filename)
    }
}
