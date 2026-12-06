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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

import java.util.List;

/**
 * The seam a generated list reads its filters through: the rows a selection leaves, and the filters to draw.
 *
 * <p>
 * Generated per entity whose list declares {@code @ListView(filterable)}, beside its {@link FrontendDataAccessor}.
 * The selection travels to the backend as the filter request's {@code IN} criteria, so the rows are narrowed where
 * they are stored — never by filtering a page the view already holds.
 * </p>
 *
 * {@snippet :
 *
 * List<Ticket> rows = filters.findAllMatching(selection);
 *
 * List<FrontendFacet> facets = filters.facets(selection);
 * }
 *
 * @param  <M> the row type the list shows.
 * @author     Malcolm Rozé
 * @see        FrontendListFilter
 * @since      0.9.0
 */
public interface FrontendFilterAccessor<M> {

    /**
     * Returns the rows the selection leaves.
     *
     * @param  filter the selection; an empty one leaves every row.
     * @return        the matching rows, never {@code null}.
     */
    List<M> findAllMatching(FrontendListFilter filter);

    /**
     * Returns the filters the list offers, each with its values and which are chosen.
     *
     * @param  filter the current selection.
     * @return        the filters, in the order the list declares them.
     */
    List<FrontendFacet> facets(FrontendListFilter filter);
}
