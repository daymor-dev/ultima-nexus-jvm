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

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.registerSkikoComposeImplementation
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlinx.coroutines.test.runTest

/**
 * The rendition cache the generated screens draw pictures through: what it holds, what it forgets, and how much it
 * keeps.
 */
@OptIn(InternalComposeUiApi::class)
class RenditionImagesTest {

    /**
     * The test builds `ImageBitmap`s without a window, and Compose Multiplatform 1.13 registers its Skia graphics only
     * when a window, panel or scene is created; registering is idempotent.
     */
    @BeforeTest
    fun registerGraphics() {
        registerSkikoComposeImplementation()
    }

    /** Decodes every answer to a square picture the side the bytes name, so a test controls what is held. */
    private val codec =
        object : ImageCodec {
            override fun decode(bytes: ByteArray, maxSide: Int): ImageBitmap = ImageBitmap(bytes.size, bytes.size)

            override fun encodePng(image: ImageBitmap): ByteArray = error("no rendition test encodes")
        }

    /** The server's answers, counted, each as many bytes as the side the picture is decoded to. */
    private var fetched = 0

    private fun images(side: Int = SMALL): RenditionImages =
        RenditionImages(VARIANTS) { _, _ ->
            fetched++
            ByteArray(side)
        }

    @Test
    fun answersSecondDrawFromMemory() = runTest {
        val images = images()

        images.image(RECORD, SMALL, codec)
        images.image(RECORD, SMALL, codec)

        assertEquals(1, fetched)
        assertNotNull(images.peek(RECORD, SMALL))
    }

    @Test
    fun drawsThePictureJustSentWithoutAskingTheServer() = runTest {
        val images = images()
        val sent = ImageBitmap(LARGE * 2, LARGE * 2)

        images.hold(RECORD, sent)

        assertEquals(SMALL, images.peek(RECORD, SMALL)?.width)
        assertEquals(LARGE, images.peek(RECORD, LARGE)?.width)
        assertEquals(1L, images.revision.value)
        assertEquals(0, fetched)
    }

    @Test
    fun keepsPictureAlreadySmallerThanTheRendition() = runTest {
        val images = images()
        val sent = ImageBitmap(SMALL / 2, SMALL / 2)

        images.hold(RECORD, sent)

        assertSame(sent, images.peek(RECORD, SMALL))
    }

    @Test
    fun loadsAgainOnceForgotten() = runTest {
        val images = images()
        images.image(RECORD, SMALL, codec)

        images.forget(RECORD)

        assertNull(images.peek(RECORD, SMALL))
        images.image(RECORD, SMALL, codec)
        assertEquals(2, fetched)
    }

    // A record without a picture is answered 204 No Content, which the client reads as an empty body: nothing to draw,
    // and not asked about again on every scroll.
    @Test
    fun drawsNothingAndDoesNotAskAgainForARecordWithoutPicture() = runTest {
        val images =
            RenditionImages(VARIANTS) { _, _ ->
                fetched++
                ByteArray(0)
            }

        assertNull(images.image(RECORD, SMALL, codec))
        assertNull(images.image(RECORD, SMALL, codec))

        assertEquals(1, fetched)
        assertNull(images.peek(RECORD, SMALL))
    }

    // Four bytes a pixel: two 2048-pixel squares fill the 32 MiB bound, so a third evicts the least recently
    // drawn rather than growing past it.
    @Test
    fun evictsTheLeastRecentlyDrawnPastTheBound() = runTest {
        val images = images(HUGE)

        images.image(FIRST, LARGE, codec)
        images.image(SECOND, LARGE, codec)
        images.image(FIRST, LARGE, codec)
        images.image(THIRD, LARGE, codec)

        assertNull(images.peek(SECOND, LARGE))
        assertNotNull(images.peek(FIRST, LARGE))
        assertNotNull(images.peek(THIRD, LARGE))
    }

    private companion object {

        /** The small rendition's side. */
        const val SMALL = 144

        /** The large rendition's side. */
        const val LARGE = 512

        /** A picture side whose pixels take 16 MiB, half the cache's bound. */
        const val HUGE = 2048

        /** The record drawn. */
        const val RECORD = "record-1"

        /** The first of three records whose pictures do not all fit. */
        const val FIRST = "record-a"

        /** The second, drawn least recently when the third arrives. */
        const val SECOND = "record-b"

        /** The third, whose arrival evicts one. */
        const val THIRD = "record-c"

        /** The renditions the server renders. */
        val VARIANTS = listOf(RenditionVariant(SMALL, "144.webp"), RenditionVariant(LARGE, "512.webp"))
    }
}
