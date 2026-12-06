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

package dev.daymor.ultimanexus.jvm.processor.common.storefile;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * A record's picture as the frontends see it: the attachment a person uploads the image to, and the
 * rendition set the server derives from it.
 *
 * <p>
 * The two halves are what every screen needs at once. The source says what may be picked — its
 * content types — and where a new image is sent; the renditions say which sizes exist, what they are
 * called and what shape they keep, which is what a thumbnail is drawn from and what a crop control
 * frames to. Pairing them once here keeps every renderer from looking the source up again by name.
 * </p>
 *
 * {@snippet :
 * StoreFileConfigs attachments = SourceStoreFileConfigReader.readAll(sourceType);
 *
 * attachments.firstImageRenditionSet().ifPresent(set -> {
 *
 *     String smallest = set.variants().get(0).name(); // "144.webp"
 * });
 * }
 *
 * @param  source     the attachment clients upload the image to.
 * @param  renditions the derived attachment declaring {@code image = @ImageRenditions(…)}.
 * @author            Malcolm Rozé
 * @see               ImageRenditionConfig
 * @since             0.9.0
 */
public record ImageRenditionSet(StoreFileConfig source, StoreFileConfig renditions) {

    /** The separator of the {@code width:height} aspect notation. */
    private static final char ASPECT_SEPARATOR = ':';

    /**
     * Validates that {@code renditions} really is an image rendition set derived from {@code source}.
     *
     * @throws IllegalArgumentException when {@code renditions} declares no image renditions, or is
     *                                  derived from another attachment.
     */
    public ImageRenditionSet {

        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(renditions, "renditions");

        if (!renditions.role().isImageRenditions()) {

            throw new IllegalArgumentException(renditions.name() + " declares no image renditions");
        }

        if (!renditions.role().derivedFrom().equals(source.name())) {

            throw new IllegalArgumentException(renditions.name() + " is not derived from " + source.name());
        }
    }

    /**
     * The declared renditions: sizes, format, shape and quality.
     *
     * @return the rendition declaration.
     */
    public ImageRenditionConfig image() {

        return renditions.role().image();
    }

    /**
     * Every rendition, in declaration order, each with the variant it is read by.
     *
     * @return the renditions, never empty for a valid declaration.
     */
    public List<Variant> variants() {

        final List<Variant> variants = new ArrayList<>(image().sizes().size());

        for (final int size: image().sizes()) {

            variants.add(new Variant(size, image().format().variantName(size), widthOf(size)));
        }
        return Collections.unmodifiableList(variants);
    }

    /**
     * The width part of the declared aspect.
     *
     * @return the width, or {@code 0} when every image keeps its own shape.
     */
    public int aspectWidth() {

        if (image().keepsAspect()) {

            return 0;
        }
        final String aspect = image().aspect();

        return Integer.parseInt(aspect.substring(0, aspect.indexOf(ASPECT_SEPARATOR)).trim());
    }

    /**
     * The height part of the declared aspect.
     *
     * @return the height, or {@code 0} when every image keeps its own shape.
     */
    public int aspectHeight() {

        if (image().keepsAspect()) {

            return 0;
        }
        final String aspect = image().aspect();

        return Integer.parseInt(aspect.substring(aspect.indexOf(ASPECT_SEPARATOR) + 1).trim());
    }

    /**
     * The pixel width of the rendition of {@code size}.
     *
     * <p>
     * A size is the rendition's longer side, so a portrait shape's width is smaller than its size. An
     * image keeping its own shape has no width known in advance; its size is the upper bound and is
     * what is returned.
     * </p>
     *
     * @param  size the rendition's declared size.
     * @return      its width in pixels.
     */
    public int widthOf(final int size) {

        final int width = aspectWidth();
        final int height = aspectHeight();

        if (width == 0 || width >= height) {

            return size;
        }
        return Math.round((float) size * width / height);
    }

    /**
     * One rendition: its declared size, the variant it is read by, and its width in pixels.
     *
     * {@snippet :
     *
     * Variant small = new Variant(144, "144.webp", 144);
     * }
     *
     * @param size  the rendition's longer side in pixels.
     * @param name  the variant name, such as {@code 144.webp}.
     * @param width the rendition's width in pixels, which is what an HTML {@code srcset} describes.
     */
    public record Variant(int size, String name, int width) {

        /**
         * Validates the variant.
         */
        public Variant {

            Objects.requireNonNull(name, "name");
        }
    }
}
