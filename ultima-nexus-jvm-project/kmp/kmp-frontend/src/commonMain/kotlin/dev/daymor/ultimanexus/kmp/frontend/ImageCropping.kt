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

import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The largest side a crop is uploaded at, in pixels.
 *
 * Above the sizes a screen commonly draws a rendition at, so the server reduces rather than enlarges, and far below
 * what a phone photo holds — a twelve-megapixel photo is never uploaded to keep a thumbnail's worth of it.
 */
public const val MAX_CROP_SIDE: Int = 1024

/**
 * The largest side a picked image is decoded at before it is shown in the cropper.
 *
 * Twice [MAX_CROP_SIDE], so a crop of a detail still has real pixels to come from, while a phone never holds a whole
 * 48-megapixel photo in memory.
 */
public const val MAX_DECODE_SIDE: Int = 2 * MAX_CROP_SIDE

/**
 * This image, scaled down so its longer side is at most [maxSide]; the image itself when it already fits.
 *
 * Drawn with high-quality filtering, because fitting a photo is a large reduction and the cheap filter shimmers on fine
 * detail such as text in a photographed document.
 *
 * ```kotlin
 * val shown = decoded.fitWithin(MAX_DECODE_SIDE)
 * ```
 *
 * @param maxSide the longest side allowed, in pixels.
 * @return the image, never enlarged.
 */
public fun ImageBitmap.fitWithin(maxSide: Int): ImageBitmap {
    val longer = max(width, height)

    if (longer <= maxSide) {
        return this
    }
    val ratio = maxSide.toFloat() / longer
    val target = IntSize((width * ratio).roundToInt().coerceAtLeast(1), (height * ratio).roundToInt().coerceAtLeast(1))
    val result = ImageBitmap(target.width, target.height)

    Canvas(result)
        .drawImageRect(
            image = this,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(width, height),
            dstOffset = IntOffset.Zero,
            dstSize = target,
            paint = Paint().apply { filterQuality = FilterQuality.High },
        )

    return result
}
