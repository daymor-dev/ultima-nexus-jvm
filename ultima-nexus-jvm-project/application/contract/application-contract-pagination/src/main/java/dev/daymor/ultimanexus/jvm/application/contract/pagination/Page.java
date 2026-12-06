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

import java.util.Iterator;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * A page of query results returned in response to a
 * {@link PageRequest}.
 *
 * <p>
 * {@code Page} is an interface rather than a record because
 * {@link #totalElements()} and {@link #totalPages()} are
 * conditionally present: they are populated only when the
 * originating {@link PageRequest#requestTotal()} was {@code true}.
 * Callers must check {@link #hasTotals()} before reading either
 * value; otherwise those methods throw
 * {@link IllegalStateException}.
 * </p>
 *
 * {@snippet :
 * Page<Company> page = service.findAll(PageRequest.ofPage(1));
 *
 * for (Company company: page) {
 *
 *     process(company);
 * }
 *
 * if (page.hasNext()) {
 *
 *     PageRequest next = page.nextPageRequest();
 * }
 * }
 *
 * @param  <T> The type of the page content.
 * @author     Malcolm Rozé
 * @see        PageRequest
 * @see        OffsetPage
 * @since      0.9.0
 */
public interface Page<T> extends Iterable<T> {

    /**
     * Returns the content of this page, in iteration order.
     *
     * @return An immutable list of results; empty if the page is
     *         empty.
     */
    List<T> content();

    /**
     * Returns a sequential {@link Stream} over the page content.
     *
     * @return A stream over {@link #content()}.
     */
    default Stream<T> stream() {

        return content().stream();
    }

    /**
     * Returns a page with the same pagination metadata as this one
     * but whose content has each element converted by the given
     * mapper.
     *
     * <p>
     * The returned page preserves the originating
     * {@link PageRequest}, the navigation flags, and any computed
     * totals; only the element type changes. Cursor-mode pages keep
     * their per-row cursors. This is the contract used to translate
     * a page of application-layer models into a page of wire
     * response objects without recomputing pagination.
     * </p>
     *
     * {@snippet :
     *
     * Page<Company> domainPage = service.findAll(PageRequest.ofPage(1));
     *
     * Page<CompanyResponse> responsePage = domainPage.map(mapper::toResponse);
     * }
     *
     * @param  mapper The element conversion to apply.
     * @param  <R>    The mapped element type.
     * @return        A page over the mapped content.
     */
    <R> Page<R> map(Function<? super T, ? extends R> mapper);

    /**
     * Returns {@code true} if the page has at least one result.
     *
     * @return {@code true} when {@link #numberOfElements()} &gt;
     *         0.
     */
    default boolean hasContent() {

        return numberOfElements() > 0;
    }

    /**
     * Returns the number of elements actually present in the
     * page. For the last page of a result set this is typically
     * less than {@link PageRequest#size()}.
     *
     * @return The size of {@link #content()}.
     */
    default int numberOfElements() {

        return content().size();
    }

    /**
     * Returns {@code true} if a subsequent page exists.
     *
     * @return {@code true} when advancing the cursor or page
     *         number would yield additional results.
     */
    boolean hasNext();

    /**
     * Returns {@code true} if a prior page exists.
     *
     * @return {@code true} when retreating the cursor or page
     *         number would yield prior results.
     */
    boolean hasPrevious();

    /**
     * Returns the {@link PageRequest} that produced this page.
     *
     * @return The originating request.
     */
    PageRequest pageRequest();

    /**
     * Returns a {@link PageRequest} for the next page in this
     * result set.
     *
     * @return                       The next page's request.
     * @throws IllegalStateException if {@link #hasNext()} is
     *                               {@code false}.
     */
    PageRequest nextPageRequest();

    /**
     * Returns a {@link PageRequest} for the previous page in this
     * result set.
     *
     * @return                       The previous page's request.
     * @throws IllegalStateException if {@link #hasPrevious()} is
     *                               {@code false}.
     */
    PageRequest previousPageRequest();

    /**
     * Returns {@code true} when {@link #totalElements()} and
     * {@link #totalPages()} were computed and are safe to call.
     *
     * <p>
     * This is controlled by
     * {@link PageRequest#requestTotal()} on the originating
     * request.
     * </p>
     *
     * @return {@code true} if totals are available.
     */
    boolean hasTotals();

    /**
     * Returns the total number of elements across all pages.
     *
     * @return                       The total element count.
     * @throws IllegalStateException if {@link #hasTotals()} is
     *                               {@code false}.
     */
    long totalElements();

    /**
     * Returns the total number of pages across all pages.
     *
     * @return                       The total page count.
     * @throws IllegalStateException if {@link #hasTotals()} is
     *                               {@code false}.
     */
    long totalPages();

    @Override
    default Iterator<T> iterator() {

        return content().iterator();
    }
}
