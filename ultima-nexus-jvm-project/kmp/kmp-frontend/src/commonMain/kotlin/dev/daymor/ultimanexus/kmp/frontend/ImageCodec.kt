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

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap

/**
 * Turns encoded image bytes into something Compose can draw, and a drawn image back into bytes to upload.
 *
 * The one piece of the image support that genuinely differs per platform: Compose has a common image type but no common
 * way to decode or encode one. Android has its own codecs; the desktop, iOS and browser targets all draw with Skia and
 * use its codecs. Everything else — the crop arithmetic, cropping, scaling — is common code over [ImageBitmap].
 *
 * An interface rather than an `expect` declaration, for the reason [FilePicker] is one: an `expect` obliges every
 * target the module compiles to supply an `actual`, while the target set is chosen by the consumer's build. The
 * framework ships `SkiaImageCodec` for the Skia targets and `AndroidImageCodec` for Android; an application provides
 * the one its platform uses through [LocalImageCodec], or its own over another library.
 *
 * ```kotlin
 * val picked = codec.decode(bytes, maxSide = MAX_DECODE_SIDE) ?: return showCannotPreview()
 * ```
 */
public interface ImageCodec {

    /**
     * Decodes an image no larger than [maxSide] on its longer side, applying its orientation tag where the platform's
     * decoder honours one.
     *
     * The bound is what keeps a phone from holding a 48-megapixel photo whole — nearly 200 MB of pixels — to crop a
     * thumbnail from it. A platform that can decode at a reduced size does; one that cannot decodes whole and scales
     * down before returning.
     *
     * @param bytes the encoded image.
     * @param maxSide the longest side the result may have, in pixels.
     * @return the image, or `null` when this platform cannot decode the format — a HEIC photo on a desktop, for
     *   instance — or the bytes are not an image.
     */
    public fun decode(bytes: ByteArray, maxSide: Int): ImageBitmap?

    /**
     * Encodes an image losslessly, for upload.
     *
     * PNG rather than a lossy format: the server re-encodes every rendition from this, and compressing twice loses
     * detail the second pass cannot recover. A crop is at most [MAX_CROP_SIDE] pixels on its longer side, so the
     * lossless file stays a few megabytes at most.
     *
     * @param image the image to encode.
     * @return the PNG bytes.
     */
    public fun encodePng(image: ImageBitmap): ByteArray
}

/**
 * The codec the generated screens decode and encode images with, or `null` where the application provides none.
 *
 * A `CompositionLocal` rather than a parameter on every screen, because every screen showing an image reads it and the
 * application sets it exactly once, around its content. Without one, a generated screen still works: it draws a
 * placeholder where an image would be and sends a chosen image as picked, and says so rather than failing.
 *
 * ```kotlin
 * CompositionLocalProvider(LocalImageCodec provides SkiaImageCodec) {
 *     AppTheme { TicketNavHost() }
 * }
 * ```
 */
public val LocalImageCodec: ProvidableCompositionLocal<ImageCodec?> = staticCompositionLocalOf { null }
