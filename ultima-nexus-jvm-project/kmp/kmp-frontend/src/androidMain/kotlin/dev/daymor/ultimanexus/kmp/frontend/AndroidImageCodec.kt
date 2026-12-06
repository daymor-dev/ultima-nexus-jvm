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

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import kotlin.math.max

/**
 * Android's own codecs.
 *
 * `ImageDecoder` where it exists (Android 9 and later), because it is the decoder that applies a photo's orientation
 * tag, reads HEIC — every recent phone camera's format — and decodes at a reduced size natively. On older releases
 * `BitmapFactory` decodes at a power-of-two reduction; it ignores the orientation tag, so a sideways photo is shown
 * sideways and can be framed as such.
 *
 * ```kotlin
 * CompositionLocalProvider(LocalImageCodec provides AndroidImageCodec) { App() }
 * ```
 */
public object AndroidImageCodec : ImageCodec {

    /** The quality argument PNG ignores, being lossless; 100 states that rather than hides it. */
    private const val LOSSLESS = 100

    override fun decode(bytes: ByteArray, maxSide: Int): ImageBitmap? {
        val bitmap =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                decodeWithImageDecoder(bytes, maxSide)
            } else {
                decodeWithBitmapFactory(bytes, maxSide)
            }

        return bitmap?.asImageBitmap()?.fitWithin(maxSide)
    }

    override fun encodePng(image: ImageBitmap): ByteArray {
        val out = ByteArrayOutputStream()

        image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, LOSSLESS, out)

        return out.toByteArray()
    }

    // A software allocation, because a crop draws this bitmap onto a Canvas, which a hardware bitmap
    // refuses with an exception at the first frame.
    @RequiresApi(Build.VERSION_CODES.P)
    private fun decodeWithImageDecoder(bytes: ByteArray, maxSide: Int): Bitmap? =
        try {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetSampleSize(sampleSize(max(info.size.width, info.size.height), maxSide))
            }
        } catch (unreadable: IOException) {
            null
        }

    private fun decodeWithBitmapFactory(bytes: ByteArray, maxSide: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }

        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)

        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return null
        }
        val options =
            BitmapFactory.Options().apply { inSampleSize = sampleSize(max(bounds.outWidth, bounds.outHeight), maxSide) }

        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }

    // The largest power of two that still leaves the image at least maxSide on its longer side, so the final
    // reduction to fit is a small, high-quality one rather than a coarse jump below the size wanted.
    private fun sampleSize(longer: Int, maxSide: Int): Int {
        var sample = 1

        while (longer / (sample * 2) >= maxSide) {
            sample *= 2
        }

        return sample
    }
}
