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

import dev.daymor.ultimanexus.kmp.client.KmpClientException
import dev.daymor.ultimanexus.kmp.client.KmpFailureKind
import dev.daymor.ultimanexus.kmp.client.userMessage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.io.Buffer
import kotlinx.io.RawSource
import kotlinx.io.buffered
import kotlinx.io.readByteArray
import kotlinx.io.write

/** The rules every platform picker shares: names, types, size, count, and what a refusal looks like to a screen. */
class FilePickerLimitsTest {

    private val limits = FilePickerLimits(maxBytes = 10, maxFiles = 2)

    private fun source(vararg bytes: Byte): suspend () -> RawSource = { Buffer().apply { write(bytes) } }

    private fun refusal(block: () -> Unit): FilePickerException = assertFailsWith<FilePickerException> { block() }

    @Test
    fun aFileWithinTheLimitsBecomesALazyUploadThatReadsNothingUntilSent() = runTest {
        var opened = 0
        val upload =
            limits.describe("a.mp3", "audio/mpeg", 3, listOf("audio/mpeg")) {
                opened++
                Buffer().apply { write(byteArrayOf(1, 2, 3)) }
            }

        assertEquals(0, opened, "describing a file must not read it")
        assertEquals("a.mp3", upload.filename)
        assertEquals("audio/mpeg", upload.contentType)
        assertEquals(3L, upload.size)
        assertEquals(listOf<Byte>(1, 2, 3), upload.open().buffered().readByteArray().toList())
        assertEquals(1, opened)
    }

    @Test
    fun theContentOpensAgainForARetry() = runTest {
        val upload = limits.describe("a.bin", null, 2, emptyList(), source(7, 8))

        assertEquals(2, upload.open().buffered().readByteArray().size)
        assertEquals(2, upload.open().buffered().readByteArray().size)
    }

    @Test
    fun aFileOverTheLimitIsRefusedBeforeAnythingIsRead() {
        var opened = false
        val refused = refusal {
            limits.describe("big.bin", null, 11, emptyList()) {
                opened = true
                Buffer()
            }
        }

        assertEquals(FilePickRejection.TOO_LARGE, refused.reason)
        assertFalse(opened)
    }

    @Test
    fun aFileExactlyAtTheLimitIsAccepted() {
        assertEquals(10L, limits.describe("edge.bin", null, 10, emptyList(), source()).size)
    }

    @Test
    fun aFileWhoseSizeWasNotReportedIsStoppedWhileItIsRead() = runTest {
        val upload = limits.describe("liar.bin", null, null, emptyList(), source(*ByteArray(11)))

        assertNull(upload.size)
        val refused = assertFailsWith<FilePickerException> { upload.open().buffered().readByteArray() }
        assertEquals(FilePickRejection.TOO_LARGE, refused.reason)
    }

    @Test
    fun aFileThatGrewAfterItWasChosenIsStoppedWhileItIsRead() = runTest {
        val upload = limits.describe("grew.bin", null, 3, emptyList(), source(*ByteArray(40)))

        assertEquals(
            FilePickRejection.TOO_LARGE,
            assertFailsWith<FilePickerException> { upload.open().buffered().readByteArray() }.reason,
        )
    }

    @Test
    fun aNegativeReportedSizeIsTreatedAsUnknown() {
        assertNull(limits.describe("x.bin", null, -1, emptyList(), source()).size)
    }

    @Test
    fun aTypeThatWasNotAskedForIsRefused() {
        val refused = refusal { limits.describe("a.png", "image/png", 3, listOf("audio/*"), source()) }

        assertEquals(FilePickRejection.TYPE_NOT_ALLOWED, refused.reason)
    }

    @Test
    fun aTypeThatWasNotAskedForIsAcceptedWhenTypesAreNotEnforced() {
        val lenient = limits.copy(enforceTypes = false)

        assertEquals("image/png", lenient.describe("a.png", "image/png", 3, listOf("audio/*"), source()).contentType)
    }

    @Test
    fun theExtensionDecidesWhenThePlatformReportsNoType() {
        assertEquals("audio/flac", limits.describe("song.FLAC", null, 3, listOf("audio/*"), source()).contentType)
        assertEquals(
            "audio/flac",
            limits.describe("song.flac", "application/octet-stream", 3, emptyList(), source()).contentType,
        )
        assertEquals("application/octet-stream", limits.describe("blob", null, 3, emptyList(), source()).contentType)
    }

    @Test
    fun tooManyFilesAreRefused() {
        limits.checkCount(2)

        assertEquals(FilePickRejection.TOO_MANY_FILES, refusal { limits.checkCount(3) }.reason)
    }

    @Test
    fun aRefusalTravelsTheChannelScreensAlreadyCatch() {
        val refused =
            assertFailsWith<KmpClientException> { limits.describe("big.bin", null, 11, emptyList(), source()) }

        assertEquals(KmpFailureKind.INVALID, refused.failure.kind)
        assertFalse(
            refused.failure.userMessage().contains("big.bin"),
            "a file name belongs in the log, not on the screen",
        )
    }

    @Test
    fun aFileThatCouldNotBeReadIsNotSomethingThePersonCanFixByChoosingDifferently() {
        val unreadable = FilePickerException(FilePickRejection.UNREADABLE, "gone")

        assertEquals(KmpFailureKind.UNKNOWN, unreadable.failure.kind)
    }

    @Test
    fun limitsThatAcceptNothingAreRefused() {
        assertFailsWith<IllegalArgumentException> { FilePickerLimits(maxBytes = 0) }
        assertFailsWith<IllegalArgumentException> { FilePickerLimits(maxFiles = 0) }
    }

    @Test
    fun aNameIsReducedToABareFileName() {
        assertEquals("passwd", sanitizedFilename("../../etc/passwd"))
        assertEquals("evil.exe", sanitizedFilename("C:\\Users\\x\\evil.exe"))
        assertEquals("hidden", sanitizedFilename("...hidden"))
        assertEquals("attachment", sanitizedFilename(null))
        assertEquals("attachment", sanitizedFilename("  "))
        assertEquals("attachment", sanitizedFilename("dir/"))
        assertEquals(255, sanitizedFilename("a".repeat(1_000)).length)
    }

    @Test
    fun aControlCharacterCannotSplitAHeaderLine() {
        assertEquals("ab.mp3", sanitizedFilename("a\r\nb.mp3"))
        assertEquals("ab.mp3", sanitizedFilename("a\u0000b.mp3"))
    }

    @Test
    fun aMediaTypeIsReducedToItsTypeAndSubtype() {
        assertEquals("audio/mpeg", settledMediaType("Audio/MPEG; charset=binary", "x"))
        assertEquals("image/png", settledMediaType("", "x.PNG"))
        assertEquals("application/octet-stream", settledMediaType("not a type", "x.unknown"))
        assertEquals("application/octet-stream", settledMediaType("/", "x"))
    }

    @Test
    fun acceptUnderstandsTheVocabularyOfAnHtmlAcceptList() {
        assertTrue(isAccepted(emptyList(), "x", "a/b"))
        assertTrue(isAccepted(listOf("audio/mpeg"), "x.mp3", "audio/mpeg"))
        assertFalse(isAccepted(listOf("audio/mpeg"), "x.flac", "audio/flac"))
        assertTrue(isAccepted(listOf("audio/*"), "x.flac", "audio/flac"))
        assertFalse(isAccepted(listOf("audio/*"), "x.png", "image/png"))
        assertTrue(isAccepted(listOf("*/*"), "x", "a/b"))
        assertTrue(isAccepted(listOf(".FLAC"), "song.flac", "application/octet-stream"))
        assertTrue(isAccepted(listOf("image/png", "audio/*"), "x.flac", "audio/flac"))
        assertFalse(isAccepted(listOf(""), "x", "a/b"))
    }

    @Test
    fun aDesktopDialogIsFilteredByExtensionOnlyWhenEveryRequestedTypeCanBeNamed() {
        assertEquals(setOf("flac"), extensionsAccepting(listOf("audio/flac")))
        assertTrue(extensionsAccepting(listOf("image/*"))!!.containsAll(listOf("png", "jpg", "webp")))
        assertEquals(setOf("mp3"), extensionsAccepting(listOf(".mp3")))
        assertNull(extensionsAccepting(emptyList()))
        assertNull(extensionsAccepting(listOf("*/*")))
        assertNull(extensionsAccepting(listOf("audio/*", "application/x-unknown")))
    }
}
