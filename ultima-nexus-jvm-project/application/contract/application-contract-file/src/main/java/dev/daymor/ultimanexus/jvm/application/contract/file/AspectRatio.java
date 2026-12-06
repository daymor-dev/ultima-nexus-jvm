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

package dev.daymor.ultimanexus.jvm.application.contract.file;

import dev.daymor.ultimanexus.jvm.annotation.ImageRenditions;

/**
 * The shape an image rendition is cropped to, as a ratio of whole numbers.
 *
 * <p>
 * A rendition's size names its longer side; the ratio decides the shorter one, rounded to the nearest
 * pixel and never below one. {@code 16:9} at {@code 512} is therefore {@code 512×288}, and {@code 9:16} at
 * {@code 512} is {@code 288×512}.
 * </p>
 *
 * {@snippet :
 *
 * AspectRatio wide = AspectRatio.parse("16:9");
 *
 * int height = wide.heightAt(512); // 288
 * }
 *
 * @param  width  the ratio's width term, positive.
 * @param  height the ratio's height term, positive.
 * @author        Malcolm Rozé
 * @see           ImageRenditionSpec
 * @since         0.9.0
 */
public record AspectRatio(int width, int height) {

    /** The separator between the two terms of a written ratio. */
    private static final char SEPARATOR = ':';

    /**
     * Canonical constructor refusing a ratio with a term that is not positive.
     *
     * @param width  the width term.
     * @param height the height term.
     */
    public AspectRatio {

        if (width <= 0 || height <= 0) {

            throw new IllegalArgumentException("An aspect ratio's terms are positive: " + width + SEPARATOR + height);
        }
    }

    /**
     * Reads a ratio written as {@code width:height}.
     *
     * {@snippet :
     *
     * AspectRatio square = AspectRatio.parse("1:1");
     * }
     *
     * @param  ratio                    the written ratio, such as {@code 1:1} or {@code 16:9}.
     * @return                          the ratio.
     * @throws IllegalArgumentException when the text is not two positive whole numbers joined by a colon.
     */
    public static AspectRatio parse(final String ratio) {

        if (!ratio.matches(ImageRenditions.ASPECT_PATTERN)) {

            throw new IllegalArgumentException(
                "An aspect ratio is written width:height, each a positive whole number, such as 1:1 or 16:9: " + ratio);
        }
        final int separator = ratio.indexOf(SEPARATOR);

        return new AspectRatio(Integer.parseInt(ratio.substring(0, separator)),
            Integer.parseInt(ratio.substring(separator + 1)));
    }

    /**
     * The width of a rendition of this shape whose longer side is {@code longerSide}.
     *
     * @param  longerSide the rendition's size in pixels.
     * @return            its width in pixels.
     */
    public int widthAt(final int longerSide) {

        if (width >= height) {

            return longerSide;
        }

        return shorterSide(longerSide, width, height);
    }

    /**
     * The height of a rendition of this shape whose longer side is {@code longerSide}.
     *
     * @param  longerSide the rendition's size in pixels.
     * @return            its height in pixels.
     */
    public int heightAt(final int longerSide) {

        if (height >= width) {

            return longerSide;
        }

        return shorterSide(longerSide, height, width);
    }

    /**
     * Returns the ratio as it is written, {@code width:height}.
     *
     * @return the written ratio, such as {@code 16:9}.
     */
    @Override
    public String toString() {

        return String.valueOf(width) + SEPARATOR + height;
    }

    private static int shorterSide(final int longerSide, final int shorterTerm, final int longerTerm) {

        return (int) Math.max(1L, Math.round((double) longerSide * shorterTerm / longerTerm));
    }
}
