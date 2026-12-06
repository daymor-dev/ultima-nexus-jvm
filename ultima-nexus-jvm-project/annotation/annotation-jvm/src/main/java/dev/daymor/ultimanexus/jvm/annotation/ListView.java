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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Shapes the list view of an entity's generated frontend.
 *
 * <p>
 * Without it the generated list shows every displayable field in declaration
 * order, which is the right default for a small record and the wrong one as soon
 * as an entity grows. {@code @ListView} states the intent — these columns, in
 * this order, sortable by these — and every renderer derives its own list from
 * it: the Vaadin grid, the htmx table, and the Compose list all read the same
 * declaration.
 * </p>
 *
 * <p>
 * Naming a field that the entity does not declare is an error rather than a
 * silently missing column, because a typo in a column name is otherwise
 * invisible until someone opens the page.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @GenerateFrontend
 * @ListView(columns = {
 *     "title", "status"
 * }, sortable = "title")
 * public record BlogPost(@Nullable UUID id, String title, String body, Status status) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    GenerateFrontend
 * @see    DetailView
 * @see    ListLayout
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface ListView {

    /**
     * The fields shown as columns, in the order given. Defaults to an empty
     * array, which shows every displayable field in declaration order.
     *
     * @return the column field names.
     */
    String[] columns() default {};

    /**
     * The fields the list can be sorted by. Defaults to an empty array, which
     * offers no sorting.
     *
     * @return the sortable field names.
     */
    String[] sortable() default {};

    /**
     * The fields the list can be filtered by. Defaults to an empty array, which
     * offers no filtering.
     *
     * @return the filterable field names.
     */
    String[] filterable() default {};

    /**
     * The shape the list is drawn in. Defaults to {@link ListLayout#TABLE}.
     *
     * @return the list's layout.
     */
    ListLayout layout() default ListLayout.TABLE;

    /**
     * How many rows a page of the list holds. Defaults to {@code 0}, which
     * leaves the renderer's own default in place.
     *
     * @return the page size.
     */
    int pageSize() default 0;
}
