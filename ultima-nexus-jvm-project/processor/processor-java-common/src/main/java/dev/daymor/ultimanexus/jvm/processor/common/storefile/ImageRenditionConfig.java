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

package dev.daymor.ultimanexus.jvm.processor.common.storefile;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import dev.daymor.ultimanexus.jvm.annotation.ImageFormat;
import dev.daymor.ultimanexus.jvm.annotation.ImageRenditions;

/**
 * The image renditions a derived attachment declares with {@code @StoreFile(image = @ImageRenditions(…))},
 * as the processor read them.
 *
 * <p>
 * Kept as written, not yet validated: the aspect is the raw text and the sizes may be empty, repeated or
 * not positive, because the declaration is checked — and each fault reported against it — before anything
 * is generated from it. {@link #variants()} applies the naming rule of {@link ImageFormat#variantName(int)},
 * the same rule the runtime applies, so a constant generated from it names exactly the stored file.
 * </p>
 *
 * {@snippet :
 *
 * ImageRenditionConfig image = attachment.role().image();
 *
 * if (image.declared()) {
 *
 *     List<String> variants = image.variants(); // [144.webp, 512.webp]
 * }
 * }
 *
 * @param  declared whether the attachment declares image renditions at all; when {@code false} every
 *                  other component is meaningless.
 * @param  aspect   the aspect as written, such as {@code 1:1}; empty to keep the source's shape.
 * @param  sizes    the sizes as written, in declaration order.
 * @param  format   the format the renditions are encoded in.
 * @param  quality  the encoding quality as written.
 * @author          Malcolm Rozé
 * @see             AttachmentRole
 * @since           0.9.0
 */
public record ImageRenditionConfig(
    boolean declared, String aspect, List<Integer> sizes, ImageFormat format, int quality) {

    /** The configuration of an attachment declaring no image renditions. */
    private static final ImageRenditionConfig ABSENT
        = new ImageRenditionConfig(false, "", List.of(), ImageFormat.WEBP, ImageRenditions.DEFAULT_QUALITY);

    /**
     * Canonical constructor applying an order-preserving defensive copy of the sizes.
     *
     * @param declared whether image renditions are declared.
     * @param aspect   the aspect as written.
     * @param sizes    the sizes as written.
     * @param format   the format.
     * @param quality  the encoding quality.
     */
    public ImageRenditionConfig {

        sizes = Collections.unmodifiableList(new ArrayList<>(sizes));
    }

    /**
     * Returns the configuration of an attachment declaring no image renditions.
     *
     * @return the absent configuration, never {@code null}.
     */
    public static ImageRenditionConfig absent() {

        return ABSENT;
    }

    /**
     * Returns declared image renditions.
     *
     * @param  aspect  the aspect as written.
     * @param  sizes   the sizes as written.
     * @param  format  the format.
     * @param  quality the encoding quality.
     * @return         the configuration.
     */
    public static ImageRenditionConfig of(
        final String aspect, final List<Integer> sizes, final ImageFormat format, final int quality) {

        return new ImageRenditionConfig(true, aspect, sizes, format, quality);
    }

    /**
     * Whether every rendition keeps the shape of its source.
     *
     * @return {@code true} when no aspect is written.
     */
    public boolean keepsAspect() {

        return aspect.isEmpty();
    }

    /**
     * The names the renditions are stored and read under, in the order of {@link #sizes()}.
     *
     * @return the variant names, such as {@code [144.webp, 512.webp]}; empty when nothing is declared.
     */
    public List<String> variants() {

        return sizes.stream().map(format::variantName).toList();
    }
}
