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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Tests for the two choices a screen makes about an image before any pixel is drawn: which rendition to fetch for the
 * size it draws at, and what type a picked file really is.
 */
class ImageChoiceTest {

    private val variants =
        listOf(RenditionVariant(512, "512.webp"), RenditionVariant(144, "144.webp"), RenditionVariant(840, "840.webp"))

    @Test
    fun theSmallestRenditionThatIsNotEnlargedIsFetched() {
        assertEquals("144.webp", variants.forSide(132).name)
        assertEquals("144.webp", variants.forSide(144).name)
        assertEquals("512.webp", variants.forSide(145).name)
    }

    @Test
    fun aSideLargerThanEveryRenditionGetsTheLargest() {
        assertEquals("840.webp", variants.forSide(2000).name)
    }

    @Test
    fun aDeclaredTypeTheRecordAcceptsIsKeptAsDeclared() {
        assertEquals(PNG, imageContentTypeOf("scan.png", "$PNG; charset=binary", listOf(PNG, HEIC)))
    }

    @Test
    fun anUnregisteredTypeIsRecognisedByTheFileName() {
        assertEquals(HEIC, imageContentTypeOf("IMG_0042.HEIC", "application/octet-stream", listOf(PNG, HEIC)))
    }

    @Test
    fun anImageTheRecordDoesNotAcceptIsRefused() {
        assertNull(imageContentTypeOf("photo.gif", "image/gif", listOf(PNG, HEIC)))
    }

    @Test
    fun aFileThatIsNoImageIsRefusedWhateverTheRecordAccepts() {
        assertNull(imageContentTypeOf("notes.txt", "text/plain", emptyList()))
    }

    private companion object {

        const val PNG = "image/png"

        const val HEIC = "image/heic"
    }
}
