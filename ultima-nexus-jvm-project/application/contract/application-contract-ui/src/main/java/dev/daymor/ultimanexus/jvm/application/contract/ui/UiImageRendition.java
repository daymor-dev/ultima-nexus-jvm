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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.StringJoiner;

/**
 * A record's picture as a generated list draws it: the rendition set it is read from, the sizes the
 * server renders, and the box the thumbnail occupies.
 *
 * <p>
 * Neutral, so both server-rendered frontends draw the same thumbnail from the same declaration: each
 * variant is read by the generated address {@code <resource>/{id}/<attachment>/variants/<variant>}, the
 * whole set is offered as a {@code srcset} with a width descriptor per rendition, and {@link #sizes()}
 * tells the browser how wide the thumbnail is drawn, so it fetches the smallest rendition that stays sharp
 * on the screen's pixel density — never the largest one for every row.
 * </p>
 *
 * <p>
 * The box keeps the rendition set's shape at {@link #THUMBNAIL_SIDE} CSS pixels on its longer side, so a
 * list does not jump as its thumbnails arrive. A set keeping each image's own shape has no height known in
 * advance; its box height is {@code 0}.
 * </p>
 *
 * {@snippet :
 *
 * UiImageRendition thumbnail = UiImageRendition.thumbnail("photoThumbnail",
 *     List.of(new UiImageRendition.Variant("144.webp", 144), new UiImageRendition.Variant("512.webp", 512)), 1, 1);
 *
 * String srcset = thumbnail.srcset("/api/manifests", id);
 * // ".../photoThumbnail/variants/144.webp 144w, .../photoThumbnail/variants/512.webp 512w"
 * }
 *
 * @param  attachment the derived attachment holding the renditions, such as {@code photoThumbnail}.
 * @param  variants   the renditions, each with the width it is rendered at; never empty.
 * @param  boxWidth   the thumbnail's width in CSS pixels.
 * @param  boxHeight  the thumbnail's height in CSS pixels, or {@code 0} when every image keeps its own
 *                    shape.
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
public record UiImageRendition(String attachment, List<Variant> variants, int boxWidth, int boxHeight) {

    /** The longer side a list thumbnail is drawn at, in CSS pixels: a row's height, not a gallery's. */
    public static final int THUMBNAIL_SIDE = 48;

    /** The path segment between an attachment and the variant it serves. */
    private static final String VARIANTS_SEGMENT = "/variants/";

    /** The CSS unit {@link #sizes()} is expressed in. */
    private static final String PIXELS = "px";

    /**
     * Validates the rendition set.
     *
     * @param attachment the derived attachment holding the renditions.
     * @param variants   the renditions; never empty.
     * @param boxWidth   the thumbnail's width in CSS pixels.
     * @param boxHeight  the thumbnail's height in CSS pixels, or {@code 0}.
     */
    public UiImageRendition {

        Objects.requireNonNull(attachment, "attachment");
        variants = List.copyOf(variants);

        if (variants.isEmpty()) {

            throw new IllegalArgumentException("A rendition set renders at least one size");
        }
    }

    /**
     * The list thumbnail of a rendition set, its box sized from the declared shape.
     *
     * {@snippet :
     *
     * List<UiImageRendition.Variant> variants = List.of(new UiImageRendition.Variant("640.webp", 640));
     *
     * UiImageRendition wide = UiImageRendition.thumbnail("bannerRendition", variants, 16, 9); // a 48 × 27 box
     * }
     *
     * @param  attachment   the derived attachment holding the renditions.
     * @param  variants     the renditions, each with its width.
     * @param  aspectWidth  the width part of the declared shape, or {@code 0} when each image keeps its own.
     * @param  aspectHeight the height part of the declared shape, or {@code 0} when each image keeps its own.
     * @return              the thumbnail.
     */
    public static UiImageRendition thumbnail(
        final String attachment, final List<Variant> variants, final int aspectWidth, final int aspectHeight) {

        if (aspectWidth <= 0 || aspectHeight <= 0) {

            return new UiImageRendition(attachment, variants, THUMBNAIL_SIDE, 0);
        }

        final int longer = Math.max(aspectWidth, aspectHeight);
        final int width = Math.round((float) THUMBNAIL_SIDE * aspectWidth / longer);
        final int height = Math.round((float) THUMBNAIL_SIDE * aspectHeight / longer);

        return new UiImageRendition(attachment, variants, width, height);
    }

    /**
     * The address one rendition of a record is read from.
     *
     * {@snippet :
     *
     * String url = thumbnail.url("/api/manifests", id, "144.webp");
     * }
     *
     * @param  resourceBase the entity's REST base, API prefix included, such as {@code /api/manifests}.
     * @param  id           the record's identifier.
     * @param  variant      the rendition, such as {@code 144.webp}.
     * @return              the address.
     */
    public String url(final String resourceBase, final Object id, final String variant) {

        return resourceBase + '/' + pathSegment(id) + '/' + attachment + VARIANTS_SEGMENT + variant;
    }

    /**
     * The fallback source, for a client that ignores {@code srcset}: the smallest rendition at least as
     * wide as the box, so even then a row does not fetch the largest rendition.
     *
     * {@snippet :
     *
     * String src = thumbnail.src("/api/manifests", id);
     * }
     *
     * @param  resourceBase the entity's REST base, API prefix included.
     * @param  id           the record's identifier.
     * @return              the address of the fallback rendition.
     */
    public String src(final String resourceBase, final Object id) {

        final Variant fallback = variants.stream()
            .filter(variant -> variant.width() >= boxWidth)
            .min(Comparator.comparingInt(Variant::width))
            .orElseGet(() -> variants.stream().max(Comparator.comparingInt(Variant::width)).orElseThrow());

        return url(resourceBase, id, fallback.name());
    }

    /**
     * Every rendition of a record as an HTML {@code srcset}, each with its width descriptor.
     *
     * {@snippet :
     *
     * String srcset = thumbnail.srcset("/api/manifests", id);
     * }
     *
     * @param  resourceBase the entity's REST base, API prefix included.
     * @param  id           the record's identifier.
     * @return              the {@code srcset} value.
     */
    public String srcset(final String resourceBase, final Object id) {

        final StringJoiner candidates = new StringJoiner(", ");

        for (final Variant variant: variants) {

            candidates.add(url(resourceBase, id, variant.name()) + ' ' + variant.width() + 'w');
        }
        return candidates.toString();
    }

    /**
     * The HTML {@code sizes} hint: how wide the thumbnail is drawn, which is what lets the browser pick
     * the smallest rendition that stays sharp.
     *
     * {@snippet :
     *
     * String sizes = thumbnail.sizes(); // "48px"
     * }
     *
     * @return the hint.
     */
    public String sizes() {

        return boxWidth + PIXELS;
    }

    // Encoded as a path segment: an identifier chosen by the application may hold a slash or a space,
    // which would otherwise address another resource or break the address. URLEncoder encodes for a
    // form, where a space is '+', so that one character is put back to its path form.
    private static String pathSegment(final Object id) {

        return URLEncoder.encode(String.valueOf(id), StandardCharsets.UTF_8).replace("+", "%20");
    }

    /**
     * One rendition: the variant it is read by and the width it is rendered at.
     *
     * {@snippet :
     *
     * UiImageRendition.Variant small = new UiImageRendition.Variant("144.webp", 144);
     * }
     *
     * @param name  the variant, such as {@code 144.webp}.
     * @param width the rendition's width in pixels, the {@code srcset} width descriptor.
     */
    public record Variant(String name, int width) {

        /**
         * Validates the rendition.
         *
         * @param name  the variant.
         * @param width the width in pixels.
         */
        public Variant {

            Objects.requireNonNull(name, "name");
        }
    }
}
