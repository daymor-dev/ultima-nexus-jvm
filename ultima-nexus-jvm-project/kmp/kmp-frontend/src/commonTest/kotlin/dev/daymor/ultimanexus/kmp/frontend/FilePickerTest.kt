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

import dev.daymor.ultimanexus.kmp.client.KmpFileUpload
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.io.Buffer
import kotlinx.io.buffered
import kotlinx.io.readByteArray
import kotlinx.io.write

/**
 * A picker that only knows how to choose one file still serves a screen asking for several.
 *
 * The fallback is what keeps a batch screen honest on a platform whose picker was written before batches existed: it
 * offers one file instead of failing, and nothing instead of an empty choice dressed up as a file.
 */
class FilePickerTest {

    @Test
    fun aSingleFilePickerOffersItsOneFileToABatch() = runTest {
        val file = KmpFileUpload.ofBytes("track.mp3", "audio/mpeg", byteArrayOf(1, 2, 3))
        val picker = FilePicker { file }

        assertEquals(listOf(file), picker.pickMany(listOf("audio/*")))
    }

    @Test
    fun aDismissedSingleFilePickerOffersNothing() = runTest {
        val picker = FilePicker { null }

        assertTrue(picker.pickMany(emptyList()).isEmpty())
    }

    @Test
    fun aPickerCanOfferFilesWhoseBytesAreNotReadUntilTheyAreSent() = runTest {
        var reads = 0
        val picker = FilePicker {
            KmpFileUpload.lazy("track.mp3", "audio/mpeg", 3) {
                reads++
                Buffer().apply { write(byteArrayOf(1, 2, 3)) }
            }
        }

        val chosen = picker.pickMany(emptyList())

        assertEquals(0, reads, "choosing must not read the file")
        assertEquals(3, chosen.single().open().buffered().readByteArray().size)
        assertEquals(1, reads)
    }
}
