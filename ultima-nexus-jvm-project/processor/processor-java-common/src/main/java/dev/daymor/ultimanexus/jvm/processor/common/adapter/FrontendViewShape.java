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

package dev.daymor.ultimanexus.jvm.processor.common.adapter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * The neutral reading of an entity's {@code @ListView} and {@code @DetailView}.
 *
 * <p>
 * Both annotations say the same kind of thing — which fields a view shows, in
 * what order — so they resolve into one record rather than two. An empty
 * component means "unstated", which every renderer reads as its own default
 * rather than as "show nothing": an entity that declares neither annotation and
 * one that declares them empty must generate the same frontend.
 * </p>
 *
 * {@snippet :
 *
 * FrontendViewShape shape = plan.viewShape();
 *
 * List<String> columns = shape.columns();
 * }
 *
 * @param  columns    the fields the list shows, empty to show every displayable
 *                    field.
 * @param  sortable   the fields the list can be sorted by, empty for none.
 * @param  filterable the fields the list can be filtered by, empty for none.
 * @param  pageSize   the rows per page, {@code 0} to leave the renderer's
 *                    default.
 * @param  detail     the fields the detail view shows, empty to show every
 *                    displayable field.
 * @param  steps      the ordered groups the form is split into, empty for a
 *                    single-page form.
 * @param  layout     the shape the list is drawn in — the enum constant name,
 *                    kept as a string so no annotation type leaks into the
 *                    neutral layer.
 * @author            Malcolm Rozé
 * @see               FrontendDirective
 * @since             0.9.0
 */
public record FrontendViewShape(
    List<String> columns, List<String> sortable, List<String> filterable, int pageSize, List<String> detail,
    List<FrontendStep> steps, String layout) {

    /** The layout name of a list drawn as rows of columns — the default. */
    public static final String TABLE_LAYOUT = "TABLE";

    /** The layout name of a list drawn as one card per record. */
    public static final String CARDS_LAYOUT = "CARDS";

    /** The shape an entity that declares neither annotation gets. */
    public static final FrontendViewShape UNSTATED
        = new FrontendViewShape(List.of(), List.of(), List.of(), 0, List.of(), List.of(), TABLE_LAYOUT);

    /**
     * Canonical constructor enforcing non-null components and defensively
     * copying each field list while preserving its order.
     *
     * @param columns    the fields the list shows.
     * @param sortable   the fields the list can be sorted by.
     * @param filterable the fields the list can be filtered by.
     * @param pageSize   the rows per page.
     * @param detail     the fields the detail view shows.
     * @param steps      the ordered groups the form is split into.
     * @param layout     the shape the list is drawn in.
     */
    public FrontendViewShape {

        Objects.requireNonNull(columns, "columns");
        Objects.requireNonNull(sortable, "sortable");
        Objects.requireNonNull(filterable, "filterable");
        Objects.requireNonNull(detail, "detail");
        Objects.requireNonNull(steps, "steps");
        Objects.requireNonNull(layout, "layout");
        steps = Collections.unmodifiableList(new ArrayList<>(steps));
        columns = Collections.unmodifiableList(new ArrayList<>(columns));
        sortable = Collections.unmodifiableList(new ArrayList<>(sortable));
        filterable = Collections.unmodifiableList(new ArrayList<>(filterable));
        detail = Collections.unmodifiableList(new ArrayList<>(detail));
    }

    /**
     * Creates a shape whose form is a single page.
     *
     * @param  columns    the fields the list shows.
     * @param  sortable   the fields the list can be sorted by.
     * @param  filterable the fields the list can be filtered by.
     * @param  pageSize   the rows per page.
     * @param  detail     the fields the detail view shows.
     * @return            the shape.
     */
    public static FrontendViewShape of(
        final List<String> columns, final List<String> sortable, final List<String> filterable, final int pageSize,
        final List<String> detail) {

        return new FrontendViewShape(columns, sortable, filterable, pageSize, detail, List.of(), TABLE_LAYOUT);
    }

    /**
     * Whether the list is drawn as one card per record.
     *
     * @return {@code true} when the entity chose the card layout.
     */
    public boolean isCardLayout() {

        return CARDS_LAYOUT.equals(layout);
    }

    /**
     * Whether the entity stated any view shape at all.
     *
     * @return {@code true} when at least one member was written.
     */
    public boolean isStated() {

        return !UNSTATED.equals(this);
    }
}
