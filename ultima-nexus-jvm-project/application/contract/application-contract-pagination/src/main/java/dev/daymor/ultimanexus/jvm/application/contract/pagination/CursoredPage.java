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

package dev.daymor.ultimanexus.jvm.application.contract.pagination;

/**
 * A {@link Page} whose boundaries are identified by cursor values
 * rather than numeric offsets, with one {@link PageRequest.Cursor}
 * per result in the page.
 *
 * <p>
 * Cursor-based pagination reduces the possibility of missed or
 * duplicate results when records are inserted, deleted, or updated
 * in the database between page requests. The
 * {@link #nextPageRequest()} and {@link #previousPageRequest()}
 * methods produce requests that advance past or retreat before the
 * boundary rows of this page.
 * </p>
 *
 * {@snippet :
 *
 * CursoredPage<Company> page = service.findAll(PageRequest.ofSize(20));
 *
 * if (page.hasNext()) {
 *
 *     PageRequest next = page.nextPageRequest();
 *     CursoredPage<Company> nextPage = service.findAll(next);
 * }
 * }
 *
 * @param  <T> The type of the page content.
 * @author     Malcolm Rozé
 * @see        Page
 * @see        PageRequest.Cursor
 * @since      0.9.0
 */
public interface CursoredPage<T> extends Page<T> {

    /**
     * Returns the cursor identifying the result at the specified
     * position within this page.
     *
     * @param  index                     0-indexed position into
     *                                   the page content.
     * @return                           The cursor for the row at
     *                                   {@code index}.
     * @throws IndexOutOfBoundsException if {@code index} is out
     *                                   of range of
     *                                   {@link #content()}.
     */
    PageRequest.Cursor cursor(int index);
}
