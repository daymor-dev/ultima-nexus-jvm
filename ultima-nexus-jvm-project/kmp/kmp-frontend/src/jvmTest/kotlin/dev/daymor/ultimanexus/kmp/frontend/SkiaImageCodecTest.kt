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

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.clearSkikoComposeImplementation
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Surface

/**
 * The Skia codec on the desktop JVM, with no window ever created: the state of a process that decodes a picked photo
 * before (or without) showing Compose content.
 */
@OptIn(InternalComposeUiApi::class)
class SkiaImageCodecTest {

    /** Starts from a process in which no window has registered Compose's Skia graphics, as before the first window. */
    @BeforeTest
    fun noGraphicsRegisteredYet() {
        clearSkikoComposeImplementation()
    }

    @AfterTest
    fun leaveNothingRegistered() {
        clearSkikoComposeImplementation()
    }

    @Test
    fun scalesAPictureDownWithoutAWindow() {
        val photo = png(width = 400, height = 200)

        val decoded = SkiaImageCodec.decode(photo, maxSide = 100)

        assertNotNull(decoded, "a PNG decodes")
        assertEquals(100, decoded.width, "the longer side is fitted to the limit")
        assertEquals(50, decoded.height, "the other side keeps the aspect ratio")
    }

    @Test
    fun answersNullForBytesThatAreNotAPicture() {
        assertNull(SkiaImageCodec.decode(ByteArray(16) { it.toByte() }, maxSide = 100))
    }

    /** An encoded PNG made with Skia alone, so building the fixture needs no Compose registration either. */
    private fun png(width: Int, height: Int): ByteArray {
        val encoded =
            Surface.makeRasterN32Premul(width, height).makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)

        return checkNotNull(encoded) { "Skia could not encode the fixture" }.bytes
    }
}
