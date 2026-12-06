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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.thymeleaf.context.Context;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiImageRendition;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the rendered list template.
 *
 * <p>
 * These render the real template rather than asserting on its source, because
 * a Thymeleaf condition that never matches is indistinguishable from a correct
 * one when read.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HtmxListTemplateTest {

    /**
     * The list fragment under test.
     * The fragment rather than the page: the surrounding layout resolves
     * context-relative asset links, which need a servlet context these tests
     * deliberately do not stand up.
     */
    private static final String LIST_TEMPLATE = "ultima-nexus-frontend/list";

    /** The fragment within it, selected so the surrounding layout is not resolved. */
    private static final String LIST_FRAGMENT = "list";

    /** The columns the fixture displays. */
    private static final List<String> HEADERS = List.of("Title", "Track number");

    /** What an empty list says instead of showing nothing. */
    private static final String EMPTY_MESSAGE = "Nothing here yet.";

    /** The row key saying whether the viewer may write the row. */
    private static final String WRITABLE = "writable";

    /** The edit link a writable row carries. */
    private static final String EDIT_LINK = "ui/tracks/form/1";

    /** The delete control's label. */
    private static final String DELETE_LABEL = ">Delete<";

    /** The attribute the empty state spans its columns with, up to its value. */
    private static final String COLSPAN = "colspan=\"";

    /** The single row a populated fixture holds. */
    private static final String ROW_TITLE = "So What";

    /** The rendition set a thumbnail fixture draws from: two square sizes. */
    private static final UiImageRendition RENDITION = UiImageRendition.thumbnail("coverRendition",
        List.of(new UiImageRendition.Variant("144.webp", 144), new UiImageRendition.Variant("512.webp", 512)), 1, 1);

    /**
     * The REST base the thumbnails are read from, relative for the reason the route base is: a
     * context-relative link needs a servlet context these tests do not stand up.
     */
    private static final String RESOURCE_BASE = "api/tracks";

    // The single populated row, plus whatever the case adds to it.
    private static Map<String, Object> row(final Map<String, Object> extra) {

        final Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", "1");
        row.put("cells", List.of(ROW_TITLE, "4"));
        row.putAll(extra);

        return row;
    }

    private static String render(final List<Map<String, Object>> rows) {

        return ShippedTemplates.engine().process(LIST_TEMPLATE, Set.of(LIST_FRAGMENT), context(rows));
    }

    // The list with every row leading with its picture, as the generated controller of an entity with
    // image renditions builds it.
    private static String renderWithThumbnails(final List<Map<String, Object>> rows) {

        final Context context = context(rows);
        final Map<String, Object> model = new LinkedHashMap<>();
        model.put(HtmxViewSupport.ROWS_KEY, rows);
        HtmxThumbnail.withThumbnails(model, RENDITION, RESOURCE_BASE, "Track");
        context.setVariable(HtmxThumbnail.THUMBNAILS_KEY, model.get(HtmxThumbnail.THUMBNAILS_KEY));

        return ShippedTemplates.engine().process(LIST_TEMPLATE, Set.of(LIST_FRAGMENT), context);
    }

    private static Context context(final List<Map<String, Object>> rows) {

        final Context context = new Context();
        context.setVariable("title", "Tracks");
        // Relative rather than context-relative: a "/..." link needs a servlet context, and these
        // tests deliberately stand none up — the empty state under test carries no link at all.
        context.setVariable("basePath", "ui/tracks");
        context.setVariable("headers", HEADERS);
        context.setVariable("rows", rows);
        context.setVariable("actions", List.of());
        context.setVariable("liveStreamPath", "");

        return context;
    }

    @Test
    void shouldSayTheListIsEmptyRatherThanShowHeadersAboveNothing() {

        final String html = render(List.of());

        assertThat(html).as("a header row above nothing reads as a page that failed to load")
            .contains(EMPTY_MESSAGE)
            .contains("class=\"un-empty\"");
    }

    @Test
    void shouldSpanTheEmptyMessageAcrossEveryColumnAndTheActionsOne() {

        final String html = render(List.of());

        assertThat(html).as("a message in one cell would sit under the first column alone")
            .contains(COLSPAN + (HEADERS.size() + 1) + "\"");
    }

    @Test
    void shouldShowNoEmptyMessageWhenTheListHasRows() {

        final String html = render(List.of(row(Map.of())));

        assertThat(html).doesNotContain(EMPTY_MESSAGE).contains(ROW_TITLE);
    }

    @Test
    void shouldOfferEditAndDeleteOnWritableRow() {

        final String html = render(List.of(row(Map.of(WRITABLE, true))));

        assertThat(html).contains(EDIT_LINK).contains(DELETE_LABEL);
    }

    // An owned row outside the viewer's write scope: the server answers "not found" to either
    // action, so offering them would be a dead end rather than a choice.
    @Test
    void shouldOfferNoWriteActionOnRowTheViewerCannotWrite() {

        final String html = render(List.of(row(Map.of(WRITABLE, false))));

        assertThat(html).contains(ROW_TITLE).doesNotContain(EDIT_LINK).doesNotContain(DELETE_LABEL);
    }

    @Test
    void shouldLeadEachRowWithItsPictureAtEveryRenditionWhenTheEntityHasImageRenditions() {

        final String html = renderWithThumbnails(List.of(row(Map.of())));

        assertThat(html)
            .contains("srcset=\""
                + RESOURCE_BASE
                + "/1/coverRendition/variants/144.webp 144w, "
                + RESOURCE_BASE
                + "/1/coverRendition/variants/512.webp 512w\"")
            .contains("sizes=\"" + RENDITION.sizes() + "\"")
            .contains("loading=\"lazy\"")
            .contains("decoding=\"async\"")
            .contains("alt=\"" + ROW_TITLE + "\"");
    }

    @Test
    void shouldSpanTheEmptyMessageAcrossThePictureColumnTooWhenTheEntityHasImageRenditions() {

        final String html = renderWithThumbnails(List.of());

        assertThat(html).contains(COLSPAN + (HEADERS.size() + 2) + "\"");
    }
}
