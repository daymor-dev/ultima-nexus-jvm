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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendDataAccessor;

/**
 * Builds the Thymeleaf model for the shared htmx dashboard fragment — the
 * multi-entity page a {@code @GeneratePage} declaration composes.
 *
 * <p>
 * This is the htmx peer of the Vaadin content view's embedded components. Where
 * Vaadin composes a dashboard from list-view component instances, htmx has no
 * component model, so the page is composed as data: each section's rows are
 * rendered into the model here and the whole dashboard arrives in a single
 * response. Fetching each section separately once the page loads would make the
 * dashboard pop its sections in one at a time, and every section is data the
 * same request already has a reader for.
 * </p>
 *
 * <p>
 * A section is a read-only summary that links through to the entity's own list
 * view rather than repeating its per-row controls, so that view stays the single
 * place a row is created, edited, or deleted.
 * </p>
 *
 * {@snippet :
 *
 * Map<String, Object> model = HtmxDashboardSupport.dashboardModel("Operations", blocks, sections);
 * // hand model to the "ultima-nexus-frontend/dashboard" view, which decorates the shared layout
 * }
 *
 * @author Malcolm Rozé
 * @see    HtmxDashboardSection
 * @since  0.9.0
 */
public final class HtmxDashboardSupport {

    /** The shared multi-entity dashboard template and fragment reference. */
    public static final String DASHBOARD_VIEW = "ultima-nexus-frontend/dashboard";

    /** The model key carrying the rendered dashboard sections. */
    private static final String SECTIONS_KEY = "sections";

    private HtmxDashboardSupport() {

        // Not instantiable
    }

    /**
     * Builds the model for the dashboard fragment of a declared multi-entity
     * page.
     *
     * <p>
     * The page renders its content blocks first, then one section per embedded
     * entity in declaration order.
     * </p>
     *
     * @param  title    the page title
     * @param  blocks   the ordered content blocks, empty for a pure dashboard
     * @param  sections the embedded entity sections, in declaration order
     * @return          the Thymeleaf model
     */
    public static Map<String, Object> dashboardModel(
        final String title, final List<HtmxContentBlock> blocks, final List<HtmxDashboardSection<?, ?>> sections) {

        final List<Map<String, Object>> rendered = new ArrayList<>();

        for (final HtmxDashboardSection<?, ?> section: sections) {

            rendered.add(sectionOf(section));
        }
        final Map<String, Object> model = new LinkedHashMap<>(HtmxViewSupport.contentModel(title, blocks));
        model.put(SECTIONS_KEY, rendered);
        return model;
    }

    private static <M, I> Map<String, Object> sectionOf(final HtmxDashboardSection<M, I> section) {

        final List<String> headers = new ArrayList<>();

        for (final HtmxColumn<M> column: section.columns()) {

            headers.add(column.header());
        }
        final FrontendDataAccessor<M, I> accessor = section.accessor();
        final List<Map<String, Object>> rows = new ArrayList<>();

        for (final M entity: accessor.findAllOrdered()) {

            rows.add(HtmxViewSupport.rowOf(entity, accessor, section.columns()));
        }
        final Map<String, Object> entry = new LinkedHashMap<>();
        entry.put(HtmxViewSupport.TITLE_KEY, section.title());
        entry.put(HtmxViewSupport.BASE_PATH_KEY, section.basePath());
        entry.put(HtmxViewSupport.HEADERS_KEY, headers);
        entry.put(HtmxViewSupport.ROWS_KEY, rows);
        return entry;
    }
}
