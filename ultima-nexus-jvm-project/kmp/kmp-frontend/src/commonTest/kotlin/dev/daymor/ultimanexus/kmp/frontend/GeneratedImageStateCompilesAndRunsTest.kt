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

import androidx.compose.ui.graphics.ImageBitmap
import dev.daymor.ultimanexus.kmp.client.KmpClientException
import dev.daymor.ultimanexus.kmp.client.KmpFileUpload
import dev.daymor.ultimanexus.kmp.frontend.generated.PosterClient
import dev.daymor.ultimanexus.kmp.frontend.generated.PosterScreenState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/**
 * Exercises a checked-in copy of the generated state holder of an entity with a picture.
 *
 * The screens are Compose and cannot be composed here, but what the picture section and the list thumbnails drive lives
 * in the holder: the loader reading renditions through the client, and the intent sending a new picture. A generator
 * change that still renders plausible Kotlin but breaks either fails here rather than in a consumer's build.
 */
class GeneratedImageStateCompilesAndRunsTest {

    private val crop = KmpFileUpload.ofBytes("image.png", "image/png", byteArrayOf(9, 8, 7))

    /** Decodes nothing: the rendition bytes are stand-ins, and what is asserted is what was asked for. */
    private val codec =
        object : ImageCodec {
            override fun decode(bytes: ByteArray, maxSide: Int): ImageBitmap? = null

            override fun encodePng(image: ImageBitmap): ByteArray = error("no picture test encodes")
        }

    @Test
    fun sendsTheNewPictureToTheSourceAttachment() = runTest {
        val client = PosterClient()
        val state = PosterScreenState(client, TestScope(testScheduler))

        state.attachImage(POSTER, crop)
        testScheduler.advanceUntilIdle()

        assertEquals(listOf(crop), client.photos)
        assertEquals(FileState.Idle, state.state.value.imageState)
    }

    @Test
    fun drawnPicturesLoadAgainOnceANewPictureWasSent() = runTest {
        val client = PosterClient()
        val state = PosterScreenState(client, TestScope(testScheduler))
        val before = state.images.revision.value

        state.attachImage(POSTER, crop)
        testScheduler.advanceUntilIdle()

        assertTrue(state.images.revision.value > before, "a drawn picture must be asked for again")
    }

    @Test
    fun readsTheSmallestRenditionThatIsNotEnlarged() = runTest {
        val client = PosterClient()
        val state = PosterScreenState(client, TestScope(testScheduler))

        val drawn = state.images.image(POSTER, pixels = 132, codec = codec)

        assertNull(drawn, "the stand-in bytes are no image, so the placeholder stays")
        assertEquals(listOf(POSTER to "144.webp"), client.variantsRead)
    }

    @Test
    fun readsTheLargestRenditionWhenNoneIsLargeEnough() = runTest {
        val client = PosterClient()
        val state = PosterScreenState(client, TestScope(testScheduler))

        state.images.image(POSTER, pixels = 2000, codec = codec)

        assertEquals(listOf(POSTER to "512.webp"), client.variantsRead)
    }

    @Test
    fun reportsAFailedSendAsStateRatherThanThrowing() = runTest {
        val client = PosterClient(failure = KmpClientException("bucket unreachable"))
        val state = PosterScreenState(client, TestScope(testScheduler))

        state.attachImage(POSTER, crop)
        testScheduler.advanceUntilIdle()

        assertTrue(state.state.value.imageState is FileState.Failed, "a failed send surfaces as state")
    }

    @Test
    fun framesToTheDeclaredShapeAndOffersTheDeclaredTypes() {
        assertEquals(CropAspect.SQUARE, PosterScreenState.IMAGE_ASPECT)
        assertEquals(listOf("image/png", "image/jpeg"), PosterScreenState.IMAGE_CONTENT_TYPES)
    }

    private companion object {

        const val POSTER = "7"
    }
}
