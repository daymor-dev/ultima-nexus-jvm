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
import dev.daymor.ultimanexus.kmp.client.KmpFileUpload
import dev.daymor.ultimanexus.kmp.client.KmpStoredFile
import dev.daymor.ultimanexus.kmp.frontend.generated.AlbumClient
import dev.daymor.ultimanexus.kmp.frontend.generated.AlbumScreenState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/**
 * Exercises a checked-in copy of the real attachment-carrying generator output.
 *
 * The screens are Compose and cannot be composed here, but everything the attachment section drives lives in the
 * generated state holder — so this runs that holder against a stand-in client. A generator change that still renders
 * plausible Kotlin but breaks the attachment behaviour fails here rather than in a consumer's build.
 */
class GeneratedAttachmentStateCompilesAndRunsTest {

    private val cover = KmpFileUpload.ofBytes("cover.jpg", "image/jpeg", byteArrayOf(1, 2, 3))

    @Test
    fun listsTheAttachmentsTheServerHolds() = runTest {
        val client = AlbumClient()
        client.attachments.add(KmpStoredFile("f1", "sleeve.png", "image/png", 12))
        val state = AlbumScreenState(client, TestScope(testScheduler))

        state.loadFiles("1")
        testScheduler.advanceUntilIdle()

        assertEquals(1, state.state.value.files.size)
        assertEquals("sleeve.png", state.state.value.files.first().filename)
        assertEquals(FileState.Idle, state.state.value.fileState)
    }

    @Test
    fun reReadsTheListingAfterAnUploadRatherThanAssumingItLanded() = runTest {
        val client = AlbumClient()
        val state = AlbumScreenState(client, TestScope(testScheduler))

        state.attachFile("1", FilePicker { cover })
        testScheduler.advanceUntilIdle()

        assertEquals(1, client.uploaded.size)
        assertTrue(client.listings > 0, "the holder must re-read the listing instead of trusting the upload")
        assertEquals(listOf("cover.jpg"), state.state.value.files.map { it.filename })
    }

    @Test
    fun leavesTheScreenUntouchedWhenThePickerIsDismissed() = runTest {
        val client = AlbumClient()
        val state = AlbumScreenState(client, TestScope(testScheduler))

        state.attachFile("1", FilePicker { null })
        testScheduler.advanceUntilIdle()

        assertEquals(0, client.uploaded.size)
        assertEquals(
            FileState.Idle,
            state.state.value.fileState,
            "a dismissed chooser must not leave the screen showing an upload in progress",
        )
    }

    @Test
    fun offersTheAcceptedContentTypesToThePicker() = runTest {
        val client = AlbumClient()
        val state = AlbumScreenState(client, TestScope(testScheduler))
        var offered: List<String>? = null

        state.attachFile(
            "1",
            FilePicker { types ->
                offered = types
                null
            },
        )
        testScheduler.advanceUntilIdle()

        assertEquals(AlbumScreenState.ACCEPTED_CONTENT_TYPES, offered)
        assertEquals(listOf("audio/mpeg", "image/jpeg"), offered)
    }

    @Test
    fun reportsAFailedAttachmentAsStateRatherThanThrowing() = runTest {
        val client = AlbumClient(failure = KmpClientException("bucket unreachable"))
        val state = AlbumScreenState(client, TestScope(testScheduler))

        state.loadFiles("1")
        testScheduler.advanceUntilIdle()

        val fileState = state.state.value.fileState
        assertTrue(fileState is FileState.Failed, "a failed listing surfaces as state, not as a thrown exception")
        assertTrue(
            !fileState.message().contains("bucket unreachable"),
            "the transport's own words must not reach a screen",
        )
    }

    @Test
    fun dropsTheAttachmentAndRefreshesAfterARemoval() = runTest {
        val client = AlbumClient()
        val state = AlbumScreenState(client, TestScope(testScheduler))

        state.attachFile("1", FilePicker { cover })
        testScheduler.advanceUntilIdle()
        val fileId = state.state.value.files.first().id

        state.removeFile("1", fileId)
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("1" to fileId), client.removed)
        assertTrue(state.state.value.files.isEmpty(), "the removed attachment must be gone from the screen")
    }
}
