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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiImageRendition;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link HtmxThumbnail}, verifying which rows get a picture, what it is described by, and
 * that every rendition address is resolved the way the template resolved the fallback one.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HtmxThumbnailTest {

    /** The entity's REST base, API prefix included. */
    private static final String BASE = "/api/manifests";

    /** What a row with no label describes its picture by. */
    private static final String FALLBACK = "Manifest";

    /** The label of the fixture row. */
    private static final String LABEL = "Harbour crossing";

    /** The context path the application is served under. */
    private static final String CONTEXT_PATH = "/shop";

    /** The identifier of the fixture row. */
    private static final String ID = "7";

    /** The row key of the rendered identifier. */
    private static final String ID_KEY = "id";

    /** The row key of the rendered cells. */
    private static final String CELLS_KEY = "cells";

    /** The square rendition set of two sizes. */
    private static final UiImageRendition RENDITION = UiImageRendition.thumbnail("photoThumbnail",
        List.of(new UiImageRendition.Variant("144.webp", 144), new UiImageRendition.Variant("512.webp", 512)), 1, 1);

    @Test
    void shouldDescribeEachPictureByItsRowsFirstCellWhenTheRowHasOne() {

        final Map<String, Object> model = model(row(ID, List.of(LABEL, "3")));

        final HtmxThumbnail thumbnail
            = (HtmxThumbnail) thumbnails(HtmxThumbnail.withThumbnails(model, RENDITION, BASE, FALLBACK)).get(ID);

        assertThat(thumbnail.alt()).isEqualTo(LABEL);
    }

    @Test
    void shouldDescribeThePictureByTheFallbackWhenTheRowShowsNoLabel() {

        final Map<String, Object> model = model(row(ID, List.of("", "3")));

        final HtmxThumbnail thumbnail
            = (HtmxThumbnail) thumbnails(HtmxThumbnail.withThumbnails(model, RENDITION, BASE, FALLBACK)).get(ID);

        assertThat(thumbnail.alt()).isEqualTo(FALLBACK);
    }

    @Test
    void shouldGiveNoPictureToRowWhenItHasNoIdentifier() {

        final Map<String, Object> model = model(row("", List.of("Draft")));

        assertThat(thumbnails(HtmxThumbnail.withThumbnails(model, RENDITION, BASE, FALLBACK))).isEmpty();
    }

    @Test
    void shouldResolveEveryRenditionLikeTheFallbackWhenServedUnderContextPath() {

        final HtmxThumbnail thumbnail = new HtmxThumbnail(RENDITION, BASE, ID, FALLBACK);

        final String srcset = thumbnail.srcsetLinkedLike(CONTEXT_PATH + thumbnail.src());

        assertThat(srcset).isEqualTo(CONTEXT_PATH
            + BASE
            + "/7/photoThumbnail/variants/144.webp 144w, "
            + CONTEXT_PATH
            + BASE
            + "/7/photoThumbnail/variants/512.webp 512w");
    }

    @Test
    void shouldCarryTheBoxAndTheSizesHintOfTheRenditionSet() {

        final HtmxThumbnail thumbnail = new HtmxThumbnail(RENDITION, BASE, ID, FALLBACK);

        assertThat(thumbnail.width()).isEqualTo(UiImageRendition.THUMBNAIL_SIDE);
        assertThat(thumbnail.height()).isEqualTo(UiImageRendition.THUMBNAIL_SIDE);
        assertThat(thumbnail.sizes()).isEqualTo(RENDITION.sizes());
    }

    private static Map<String, Object> row(final String id, final List<String> cells) {

        final Map<String, Object> row = new LinkedHashMap<>();
        row.put(ID_KEY, id);
        row.put(CELLS_KEY, cells);

        return row;
    }

    private static Map<String, Object> model(final Map<String, Object> row) {

        final Map<String, Object> model = new LinkedHashMap<>();
        model.put(HtmxViewSupport.ROWS_KEY, List.of(row));

        return model;
    }

    private static Map<?, ?> thumbnails(final Map<String, Object> model) {

        return (Map<?, ?>) model.get(HtmxThumbnail.THUMBNAILS_KEY);
    }
}
