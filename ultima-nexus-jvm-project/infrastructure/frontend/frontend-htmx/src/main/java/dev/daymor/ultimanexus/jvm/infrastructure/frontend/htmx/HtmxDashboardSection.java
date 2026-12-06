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

import java.util.List;
import java.util.Objects;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendDataAccessor;

/**
 * One embedded entity section of an htmx dashboard page.
 *
 * <p>
 * A dashboard composes the read-only list views of several entities onto one
 * page. Each section carries the entity's accessor and columns, so the page is
 * rendered whole in a single response rather than assembled from one lazy
 * request per section — a page that pops its sections in one by one reads as
 * broken, and every section here is data the same request can already fetch.
 * </p>
 *
 * <p>
 * The section is a summary, not the entity's full list view: it offers a link
 * through to that view rather than repeating its per-row controls, so the
 * entity's own page stays the single place a row is edited.
 * </p>
 *
 * {@snippet :
 *
 * HtmxDashboardSection<Warehouse, UUID> warehouses = new HtmxDashboardSection<>("Warehouses", "/ui/warehouses",
 *     accessor, List.of(new HtmxColumn<>("name", "Name", Warehouse::getName)));
 * }
 *
 * @param  <M>      the entity model type
 * @param  <I>      the identifier type
 * @param  title    the section heading shown above the embedded list
 * @param  basePath the entity's htmx list route, linked to from the heading
 * @param  accessor the data accessor the section's rows are read through
 * @param  columns  the columns to render
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
@SuppressFBWarnings(
    value = "EI_EXPOSE_REP",
    justification = "The accessor is a Spring-managed singleton supplied by the container; sharing the reference is "
        + "the intended wiring, not a representation exposure.")
public record HtmxDashboardSection<M, I>(
    String title, String basePath, FrontendDataAccessor<M, I> accessor, List<HtmxColumn<M>> columns) {

    /**
     * Canonical constructor validating the non-null components and defensively
     * copying the columns while preserving their order.
     *
     * @param title    the section heading
     * @param basePath the entity's htmx list route
     * @param accessor the data accessor the rows are read through
     * @param columns  the columns to render
     */
    public HtmxDashboardSection {

        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(basePath, "basePath");
        Objects.requireNonNull(accessor, "accessor");
        Objects.requireNonNull(columns, "columns");
        columns = List.copyOf(columns);
    }
}
