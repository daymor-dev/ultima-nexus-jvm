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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.platform.registerSkikoComposeImplementation
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/**
 * Skia's codecs, for every target Compose draws with Skia: the desktop, iOS and the browser.
 *
 * Written once for the three, in the source set they share, because they share the drawing library: the codec is the
 * same code on each. What it decodes is what Skia was built with — JPEG, PNG, WebP, GIF and BMP everywhere; HEIC and
 * AVIF nowhere, so an iPhone photo picked on a desktop is reported as not decodable and sent as picked.
 *
 * ```kotlin
 * CompositionLocalProvider(LocalImageCodec provides SkiaImageCodec) { App() }
 * ```
 */
public object SkiaImageCodec : ImageCodec {

    // Skia reports bytes it cannot decode by throwing IllegalArgumentException, which is the only failure
    // this answers with "not decodable"; anything else is a defect and is left to surface.
    override fun decode(bytes: ByteArray, maxSide: Int): ImageBitmap? =
        try {
            registerGraphics()
            Image.makeFromEncoded(bytes).toComposeImageBitmap().fitWithin(maxSide)
        } catch (unreadable: IllegalArgumentException) {
            null
        }

    override fun encodePng(image: ImageBitmap): ByteArray {
        val encoded = Image.makeFromBitmap(image.asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)

        return checkNotNull(encoded) { "Skia could not encode a decoded image as PNG" }.bytes
    }

    /**
     * Makes sure Compose's graphics primitives (`ImageBitmap(width, height)`, `Canvas`, `Paint`, which fitting a photo
     * draws with) have their Skia implementation.
     *
     * Since Compose Multiplatform 1.13 that implementation is registered by the first window, panel or scene the
     * toolkit creates (`ComposeContainer`, `ImageComposeScene`), and anything that draws before one exists fails with
     * "No Compose UI graphics implementation is registered". A codec is called from picking code, tests and background
     * decoding that need not have a window yet, so it does not rely on one. The call is the toolkit's own and registers
     * the same instance each time, so repeating it, or running after a window, changes nothing.
     */
    @OptIn(InternalComposeUiApi::class)
    private fun registerGraphics() {
        registerSkikoComposeImplementation()
    }
}
