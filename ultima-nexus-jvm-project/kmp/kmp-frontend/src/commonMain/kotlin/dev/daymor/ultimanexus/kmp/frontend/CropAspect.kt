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

/**
 * The shape a crop keeps: a width-to-height proportion in whole numbers, such as `1:1` or `16:9`.
 *
 * The same notation `@ImageRenditions(aspect = …)` declares on the server, so a generated screen crops to exactly the
 * shape the server renders — what the person frames is what every rendition shows.
 *
 * ```kotlin
 * val wide = CropAspect.parse("16:9") // CropAspect(width = 16, height = 9)
 * wide.ratio                          // 1.777…
 * wide.notation                       // "16:9"
 * ```
 *
 * @property width the proportion's width, positive.
 * @property height the proportion's height, positive.
 */
public data class CropAspect(val width: Int, val height: Int) {

    init {
        require(width > 0 && height > 0) { "A crop aspect needs a positive width and height, not $width:$height" }
    }

    /** Width divided by height: above 1 for a landscape shape, below 1 for a portrait one. */
    public val ratio: Float
        get() = width.toFloat() / height

    /** The shape written the way it is declared, such as `16:9`; also how a shape choice is labelled on screen. */
    public val notation: String
        get() = "$width:$height"

    public companion object {

        /** The square, the commonest shape: covers, avatars, thumbnails. */
        public val SQUARE: CropAspect = CropAspect(1, 1)

        /**
         * The shapes photographs and screens are commonly cut to, landscape and portrait: `1:1`, `4:3`, `3:4`, `16:9`
         * and `9:16`.
         *
         * What an application offers next to a free crop when it lets the person choose (see [ImageCropper]).
         */
        public val PRESETS: List<CropAspect> =
            listOf(SQUARE, CropAspect(4, 3), CropAspect(3, 4), CropAspect(16, 9), CropAspect(9, 16))

        /**
         * Reads the `width:height` notation.
         *
         * @param notation the declared aspect, such as `"1:1"`; empty means "keep each image's own shape".
         * @return the aspect, or `null` when [notation] is empty — nothing to crop to.
         * @throws IllegalArgumentException when [notation] is neither empty nor two positive whole numbers.
         */
        public fun parse(notation: String): CropAspect? {
            if (notation.isEmpty()) {
                return null
            }
            val parts = notation.split(':')
            require(parts.size == 2) { "A crop aspect is width:height, not \"$notation\"" }
            val width = requireNotNull(parts[0].trim().toIntOrNull()) { "Not a whole-number width: \"$notation\"" }
            val height = requireNotNull(parts[1].trim().toIntOrNull()) { "Not a whole-number height: \"$notation\"" }

            return CropAspect(width, height)
        }
    }
}
