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

@file:OptIn(ExperimentalWasmJsInterop::class)

package dev.daymor.ultimanexus.kmp.frontend

import kotlin.js.ExperimentalWasmJsInterop
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest
import kotlinx.io.buffered
import kotlinx.io.readByteArray

// A real browser File over bytes given as comma-separated numbers: the test runs in a browser, so the picker's slice
// reads go through the real FileReader, which is the part no JVM test can reach.
@JsFun(
    "(name, type, bytes, size) => { const a = new Uint8Array(size); " +
        "if (bytes) { bytes.split(',').forEach((v, i) => { a[i] = Number(v); }); } " +
        "else { for (let i = 0; i < size; i++) { a[i] = i % 251; } } " +
        "return new File([a], name, { type }); }"
)
private external fun makeFile(name: String, type: String, bytes: String, size: Int): JsAny

private fun fileOf(offered: FilePickerContract.OfferedFile): JsAny =
    makeFile(offered.name, offered.type.orEmpty(), offered.bytes.joinToString(","), offered.bytes.size)

/**
 * The browser picker against the shared contract, and against what only a browser has: a `File` read in slices through
 * the real `FileReader`.
 *
 * The `<input>` itself cannot be driven by a test (a chooser opens only from a user gesture), so the chooser is
 * replaced by one that offers real `File` objects; everything after the choice is the production code.
 */
class BrowserFilePickerTest : FilePickerContract() {

    override fun pickerOffering(files: List<OfferedFile>, limits: FilePickerLimits): FilePicker =
        BrowserFilePicker({ _, _ -> files.map(::fileOf) }, limits)

    @Test
    fun aFileLargerThanOneSliceIsReadWholeAndInOrder() = runTest {
        val size = 2 * 1024 * 1024 + 5
        val picker =
            BrowserFilePicker(
                { _, _ -> listOf(makeFile("long.bin", "application/octet-stream", "", size)) },
                FilePickerLimits(),
            )

        val content = picker.pick(emptyList())!!.open().buffered().readByteArray()

        assertEquals(size, content.size)
        assertContentEquals(ByteArray(size) { (it % 251).toByte() }, content)
    }

    @Test
    fun anEmptyFileIsAnEmptyUpload() = runTest {
        val picker =
            BrowserFilePicker({ _, _ -> listOf(makeFile("empty.txt", "text/plain", "", 0)) }, FilePickerLimits())

        val upload = picker.pick(emptyList())!!

        assertEquals(0L, upload.size)
        assertEquals(0, upload.open().buffered().readByteArray().size)
    }

    @Test
    fun aBrowserFileIsHeldWholeSoItsDefaultLimitIsLowerThanTheOtherPlatforms() {
        assertEquals(256L * 1024 * 1024, BrowserFilePicker.DEFAULT_MAX_BYTES)
    }
}
