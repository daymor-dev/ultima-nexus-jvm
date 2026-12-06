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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ImageFormat;

/**
 * The set of image renditions one attachment renders: their shape, their sizes, their format and the
 * quality they are encoded at.
 *
 * <p>
 * What {@code @ImageRenditions} declares, as the value an {@link ImageRenditionPort} renders. Each size
 * yields one rendition whose longer side has exactly that many pixels, cropped to the {@link #aspect()}
 * when there is one and keeping the source's shape when there is none, and named by
 * {@link #variant(int)} — {@code 144.webp} — which is also the variant it is read by at
 * {@code GET …/{id}/<attachment>/variants/144.webp}.
 * </p>
 *
 * {@snippet :
 *
 * ImageRenditionSpec covers = ImageRenditionSpec.of("1:1", ImageFormat.WEBP, 82, 144, 512, 840);
 *
 * List<String> variants = covers.variants(); // [144.webp, 512.webp, 840.webp]
 * }
 *
 * @param  aspect  the shape every rendition is cropped to; {@code null} to keep the source's.
 * @param  sizes   the sizes to render, each the longer side in pixels, distinct and positive, in the
 *                 order the renditions are returned.
 * @param  format  the format every rendition is encoded in.
 * @param  quality the encoding quality, from {@code 1} to {@code 100}; ignored by a lossless format.
 * @author         Malcolm Rozé
 * @see            ImageRenditionPort
 * @since          0.9.0
 */
public record ImageRenditionSpec(@Nullable AspectRatio aspect, List<Integer> sizes, ImageFormat format, int quality) {

    /** The lowest encoding quality. */
    private static final int LOWEST_QUALITY = 1;

    /** The highest encoding quality. */
    private static final int HIGHEST_QUALITY = 100;

    /**
     * Canonical constructor refusing a set that could not be rendered or read back, and copying the sizes.
     *
     * @param aspect  the shape, or {@code null} to keep the source's.
     * @param sizes   the sizes to render.
     * @param format  the format.
     * @param quality the encoding quality.
     */
    public ImageRenditionSpec {

        Objects.requireNonNull(format, "format");
        sizes = List.copyOf(sizes);

        if (sizes.isEmpty()) {

            throw new IllegalArgumentException("An image rendition set renders at least one size.");
        }
        requirePositiveAndDistinct(sizes);

        if (quality < LOWEST_QUALITY || quality > HIGHEST_QUALITY) {

            throw new IllegalArgumentException(
                "An image rendition quality is from " + LOWEST_QUALITY + " to " + HIGHEST_QUALITY + ": " + quality);
        }
    }

    /**
     * The same set encoded at another quality, such as the one a deployment configures.
     *
     * {@snippet :
     *
     * ImageRenditionSpec lighter = SPEC.withQuality(70);
     * }
     *
     * @param  encodingQuality          the encoding quality, from 1 to 100.
     * @return                          the set at that quality.
     * @throws IllegalArgumentException when the quality is out of range.
     */
    public ImageRenditionSpec withQuality(final int encodingQuality) {

        return new ImageRenditionSpec(aspect, sizes, format, encodingQuality);
    }

    /**
     * Returns the set a declaration describes, with the aspect as it is written.
     *
     * {@snippet :
     *
     * ImageRenditionSpec thumbnails = ImageRenditionSpec.of("", ImageFormat.JPEG, 80, 320);
     * }
     *
     * @param  aspect                   the aspect as {@code width:height}, or empty to keep the source's shape.
     * @param  format                   the format.
     * @param  quality                  the encoding quality.
     * @param  sizes                    the sizes to render.
     * @return                          the set.
     * @throws IllegalArgumentException when the aspect is malformed or the sizes or quality are invalid.
     */
    public static
        ImageRenditionSpec of(final String aspect, final ImageFormat format, final int quality, final int... sizes) {

        final List<Integer> listed = new ArrayList<>(sizes.length);

        for (final int size: sizes) {

            listed.add(size);
        }

        return new ImageRenditionSpec(ratioOf(aspect), listed, format, quality);
    }

    /**
     * Whether each rendition keeps the shape of its source rather than being cropped.
     *
     * @return {@code true} when no aspect is declared.
     */
    public boolean keepsAspect() {

        return aspect == null;
    }

    /**
     * The name of the rendition of the given size, which is also the variant it is read by.
     *
     * @param  size the rendition's size.
     * @return      the name, such as {@code 144.webp}.
     */
    public String variant(final int size) {

        return format.variantName(size);
    }

    /**
     * The names of every rendition, in the order of {@link #sizes()}.
     *
     * @return the names, such as {@code [144.webp, 512.webp]}.
     */
    public List<String> variants() {

        return sizes.stream().map(this::variant).toList();
    }

    private static @Nullable AspectRatio ratioOf(final String aspect) {

        if (aspect.isEmpty()) {

            return null;
        }

        return AspectRatio.parse(aspect);
    }

    private static void requirePositiveAndDistinct(final List<Integer> sizes) {

        final Set<Integer> seen = new HashSet<>();

        for (final int size: sizes) {

            if (size <= 0) {

                throw new IllegalArgumentException("An image rendition size is a positive number of pixels: " + size);
            }

            if (!seen.add(size)) {

                throw new IllegalArgumentException("An image rendition size is listed twice, so two renditions "
                    + "would share the name it is read by: "
                    + size);
            }
        }
    }
}
