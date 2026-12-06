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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.StringJoiner;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiImageRendition;

/**
 * One row's picture in the shared htmx list: what the {@code <img>} of the row's leading cell is drawn
 * from.
 *
 * <p>
 * The addresses are kept relative to the application, and {@link #srcsetLinkedLike(String)} resolves
 * them the way the template's link expression resolved the fallback address. That is the one thing a
 * Thymeleaf link expression cannot do for an attribute holding several addresses, and it is what keeps a
 * thumbnail working when the application is served under a context path.
 * </p>
 *
 * {@snippet :
 *
 * HtmxThumbnail thumbnail = new HtmxThumbnail(rendition, "/api/manifests", "7", "Harbour crossing");
 *
 * String srcset = thumbnail.srcsetLinkedLike(thumbnail.src()); // ".../photoThumbnail/variants/144.webp 144w, ..."
 * }
 *
 * @param  rendition    the rendition set and the thumbnail's box.
 * @param  resourceBase the entity's REST base, API prefix included, such as {@code /api/manifests}.
 * @param  id           the record's identifier, as rendered.
 * @param  alt          what the picture shows.
 * @author              Malcolm Rozé
 * @since               0.9.0
 */
public record HtmxThumbnail(UiImageRendition rendition, String resourceBase, String id, String alt) {

    /**
     * The model key holding each row's thumbnail by the row's identifier; absent from a list whose rows
     * lead with no picture.
     */
    public static final String THUMBNAILS_KEY = "thumbnails";

    /** The row key holding the row's rendered identifier. */
    private static final String ID_KEY = "id";

    /** The row key holding the row's rendered cells. */
    private static final String CELLS_KEY = "cells";

    /**
     * Validates the thumbnail.
     *
     * @param rendition    the rendition set and the thumbnail's box.
     * @param resourceBase the entity's REST base.
     * @param id           the record's identifier.
     * @param alt          what the picture shows.
     */
    public HtmxThumbnail {

        Objects.requireNonNull(rendition, "rendition");
        Objects.requireNonNull(resourceBase, "resourceBase");
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(alt, "alt");
    }

    /**
     * Leads every row of a list model with its record's picture.
     *
     * <p>
     * The thumbnails are added beside the rows, keyed by each row's identifier, rather than into the
     * rows themselves, so the rows the list model built stay exactly as built. The alt text of a row's
     * picture is its first cell — the value the row is known by — or {@code fallbackAlt} when the list
     * shows no column or the row leaves it empty. A row without an identifier has no address to read a
     * picture from and is left without one.
     * </p>
     *
     * {@snippet :
     *
     * Map<String, Object> list = HtmxViewSupport.listModel(title, "/ui/manifests", accessor, columns);
     *
     * model.addAllAttributes(HtmxThumbnail.withThumbnails(list, THUMBNAIL, "/api/manifests", "Manifest"));
     * }
     *
     * @param  model        a list model built by {@link HtmxViewSupport#listModel}.
     * @param  rendition    the rendition set and the thumbnail's box.
     * @param  resourceBase the entity's REST base, API prefix included.
     * @param  fallbackAlt  the alt text of a row with no label to describe its picture by.
     * @return              the same model, now also holding the rows' thumbnails.
     */
    public static Map<String, Object> withThumbnails(
        final Map<String, Object> model, final UiImageRendition rendition, final String resourceBase,
        final String fallbackAlt) {

        final Map<String, HtmxThumbnail> thumbnails = new LinkedHashMap<>();

        if (model.get(HtmxViewSupport.ROWS_KEY) instanceof final List<?> rows) {

            for (final Object each: rows) {

                addThumbnail(thumbnails, each, rendition, resourceBase, fallbackAlt);
            }
        }
        model.put(THUMBNAILS_KEY, Collections.unmodifiableMap(thumbnails));
        return model;
    }

    // A row without an identifier has no address to read a picture from, so it gets no thumbnail.
    private static void addThumbnail(
        final Map<String, HtmxThumbnail> thumbnails, final Object each, final UiImageRendition rendition,
        final String resourceBase, final String fallbackAlt) {

        if (each instanceof final Map<?, ?> row && row.get(ID_KEY) instanceof final String id && !id.isEmpty()) {

            thumbnails.put(id, new HtmxThumbnail(rendition, resourceBase, id, altOf(row.get(CELLS_KEY), fallbackAlt)));
        }
    }

    /**
     * The fallback address, relative to the application, for a client that ignores {@code srcset}.
     *
     * {@snippet :
     *
     * String src = thumbnail.src(); // "/api/manifests/7/photoThumbnail/variants/144.webp"
     * }
     *
     * @return the address, rendered by the template through a link expression.
     */
    public String src() {

        return rendition.src(resourceBase, id);
    }

    /**
     * Every rendition as an HTML {@code srcset}, each address resolved the way the template's link
     * expression resolved {@link #src()}.
     *
     * <p>
     * A link expression resolves one address — adding the application's context path — and a
     * {@code srcset} holds several, so the template resolves the fallback and hands the result back:
     * whatever the link expression put in front of {@link #src()} is put in front of every rendition.
     * </p>
     *
     * {@snippet :
     *
     * String srcset = thumbnail.srcsetLinkedLike("/shop" + thumbnail.src()); // "/shop/api/manifests/7/..."
     * }
     *
     * @param  linkedSrc {@link #src()} as the template's link expression rendered it.
     * @return           the {@code srcset} value.
     */
    public String srcsetLinkedLike(final String linkedSrc) {

        final String src = src();
        final String prefix = prefixOf(linkedSrc, src);
        final StringJoiner candidates = new StringJoiner(", ");

        for (final UiImageRendition.Variant variant: rendition.variants()) {

            candidates.add(prefix + rendition.url(resourceBase, id, variant.name()) + ' ' + variant.width() + 'w');
        }
        return candidates.toString();
    }

    /**
     * The HTML {@code sizes} hint.
     *
     * {@snippet :
     *
     * String sizes = thumbnail.sizes(); // "48px"
     * }
     *
     * @return how wide the thumbnail is drawn.
     */
    public String sizes() {

        return rendition.sizes();
    }

    /**
     * The thumbnail's box width, in CSS pixels.
     *
     * {@snippet :
     *
     * int width = thumbnail.width(); // 48
     * }
     *
     * @return the width.
     */
    public int width() {

        return rendition.boxWidth();
    }

    /**
     * The thumbnail's box height, in CSS pixels, or {@code 0} when each image keeps its own shape.
     *
     * {@snippet :
     *
     * int height = thumbnail.height(); // 48 for a square set
     * }
     *
     * @return the height.
     */
    public int height() {

        return rendition.boxHeight();
    }

    private static String prefixOf(final String linkedSrc, final String src) {

        if (linkedSrc.endsWith(src)) {

            return linkedSrc.substring(0, linkedSrc.length() - src.length());
        }
        return "";
    }

    private static String altOf(final Object cells, final String fallbackAlt) {

        if (cells instanceof final List<?> values
            && !values.isEmpty()
            && values.getFirst() instanceof final String first
            && !first.isBlank()) {

            return first;
        }
        return fallbackAlt;
    }
}
