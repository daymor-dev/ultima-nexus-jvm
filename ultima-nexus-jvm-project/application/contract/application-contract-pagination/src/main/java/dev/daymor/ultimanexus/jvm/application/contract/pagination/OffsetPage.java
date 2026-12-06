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

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

/**
 * Default immutable implementation of {@link Page} for
 * offset-mode results.
 *
 * <p>
 * Construct via {@link #of(List, PageRequest)} for totals-free
 * pages or {@link #of(List, PageRequest, long)} when the query
 * also produced a total-element count.
 * </p>
 *
 * <p>
 * The {@code totalElementsOrNull} record component is
 * {@code null} when {@link PageRequest#requestTotal()} was
 * {@code false} on the originating request — {@link #hasTotals()}
 * then returns {@code false} and {@link #totalElements()} /
 * {@link #totalPages()} throw {@link IllegalStateException}. The
 * component is named {@code totalElementsOrNull} so the record's
 * auto-generated accessor does not clash with the
 * {@code long totalElements()} interface contract.
 * </p>
 *
 * {@snippet :
 *
 * Page<Company> page = OffsetPage.of(repository.findAll(), PageRequest.ofPage(1, 20, true), 125L);
 * }
 *
 * @param  content             The page content; defensively
 *                             copied.
 * @param  pageRequest         The originating request.
 * @param  totalElementsOrNull The total element count, or
 *                             {@code null} when totals were not
 *                             requested.
 * @param  <T>                 The type of the page content.
 * @author                     Malcolm Rozé
 * @since                      0.9.0
 */
public record OffsetPage<T>(List<T> content, PageRequest pageRequest, @Nullable Long totalElementsOrNull)
    implements Page<T> {

    /**
     * Canonical constructor defensively copying the content and
     * validating fields.
     */
    public OffsetPage {

        Objects.requireNonNull(content, "content");
        Objects.requireNonNull(pageRequest, "pageRequest");
        content = List.copyOf(content);

        if (totalElementsOrNull != null && totalElementsOrNull < 0L) {

            throw new IllegalArgumentException("totalElements must be >= 0, was " + totalElementsOrNull);
        }
    }

    /**
     * Creates an {@code OffsetPage} without a total-element
     * count.
     *
     * @param  content     The page content.
     * @param  pageRequest The originating request.
     * @param  <T>         The type of the content.
     * @return             A new {@code OffsetPage}.
     */
    public static <T> OffsetPage<T> of(final List<T> content, final PageRequest pageRequest) {

        return new OffsetPage<>(content, pageRequest, null);
    }

    /**
     * Creates an {@code OffsetPage} with a total-element count.
     *
     * @param  content       The page content.
     * @param  pageRequest   The originating request.
     * @param  totalElements The total element count across all
     *                       pages.
     * @param  <T>           The type of the content.
     * @return               A new {@code OffsetPage}.
     */
    public static <T> OffsetPage<T> of(final List<T> content, final PageRequest pageRequest, final long totalElements) {

        return new OffsetPage<>(content, pageRequest, totalElements);
    }

    /**
     * Creates an empty {@code OffsetPage} — useful when a query
     * returns no results.
     *
     * @param  pageRequest The originating request.
     * @param  <T>         The type of the content.
     * @return             An empty {@code OffsetPage}.
     */
    public static <T> OffsetPage<T> empty(final PageRequest pageRequest) {

        final Long emptyTotal;

        if (pageRequest.requestTotal()) {

            emptyTotal = 0L;
        } else {

            emptyTotal = null;
        }
        return new OffsetPage<>(List.of(), pageRequest, emptyTotal);
    }

    @Override
    public boolean hasNext() {

        if (hasTotals()) {

            return pageRequest.page() < totalPages();
        }
        return content.size() == pageRequest.size();
    }

    @Override
    public boolean hasPrevious() {

        return pageRequest.page() > PageRequest.FIRST_PAGE;
    }

    @Override
    public PageRequest nextPageRequest() {

        if (!hasNext()) {

            throw new IllegalStateException("no next page");
        }
        return PageRequest.ofPage(pageRequest.page() + 1L, pageRequest.size(), pageRequest.requestTotal());
    }

    @Override
    public PageRequest previousPageRequest() {

        if (!hasPrevious()) {

            throw new IllegalStateException("no previous page");
        }
        return PageRequest.ofPage(pageRequest.page() - 1L, pageRequest.size(), pageRequest.requestTotal());
    }

    @Override
    public boolean hasTotals() {

        return totalElementsOrNull != null;
    }

    @Override
    public long totalElements() {

        if (totalElementsOrNull == null) {

            throw new IllegalStateException("totals were not requested; call hasTotals() first");
        }
        return totalElementsOrNull;
    }

    @Override
    public long totalPages() {

        final long total = totalElements();
        final int size = pageRequest.size();
        return (total + size - 1L) / size;
    }

    @Override
    public <R> Page<R> map(final Function<? super T, ? extends R> mapper) {

        final List<R> mapped = new ArrayList<>(content.size());

        for (final T element: content) {

            mapped.add(mapper.apply(element));
        }
        return new OffsetPage<>(mapped, pageRequest, totalElementsOrNull);
    }
}
