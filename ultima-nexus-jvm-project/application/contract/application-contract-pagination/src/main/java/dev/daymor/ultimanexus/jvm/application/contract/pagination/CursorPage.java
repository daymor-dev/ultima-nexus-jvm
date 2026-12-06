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
 * Default immutable implementation of {@link CursoredPage} for
 * cursor-mode results.
 *
 * <p>
 * The {@code cursors} list must have the same size as
 * {@code content}: one cursor per row, in the same order. The
 * cursor for row <em>i</em> identifies that specific row's
 * position and can be used as the anchor for subsequent cursor
 * requests via
 * {@link PageRequest#afterCursor(PageRequest.Cursor, long, int, boolean)}
 * or
 * {@link PageRequest#beforeCursor(PageRequest.Cursor, long, int, boolean)}.
 * </p>
 *
 * <p>
 * Construct via {@link #of(List, List, CursorPageRequest)} for
 * totals-free pages or
 * {@link #of(List, List, CursorPageRequest, long)} when the query
 * also produced a total-element count.
 * </p>
 *
 * {@snippet :
 *
 * CursorPage<Company> page = CursorPage.of(rows, rowCursors, cursorReq, 125L);
 * }
 *
 * @param  content             The page content; defensively
 *                             copied.
 * @param  cursors             One cursor per row in
 *                             {@code content}, in the same order;
 *                             defensively copied.
 * @param  pageRequest         The originating cursor request.
 * @param  totalElementsOrNull The total element count, or
 *                             {@code null} when totals were not
 *                             requested. Named
 *                             {@code totalElementsOrNull} so the
 *                             record accessor does not clash with
 *                             the {@code long totalElements()}
 *                             interface contract.
 * @param  <T>                 The type of the page content.
 * @author                     Malcolm Rozé
 * @since                      0.9.0
 */
public record CursorPage<T>(
    List<T> content, List<PageRequest.Cursor> cursors, CursorPageRequest pageRequest,
    @Nullable Long totalElementsOrNull) implements CursoredPage<T> {

    /**
     * Canonical constructor defensively copying the content and
     * cursors, and validating fields.
     */
    public CursorPage {

        Objects.requireNonNull(content, "content");
        Objects.requireNonNull(cursors, "cursors");
        Objects.requireNonNull(pageRequest, "pageRequest");
        content = List.copyOf(content);
        cursors = List.copyOf(cursors);

        if (content.size() != cursors.size()) {

            throw new IllegalArgumentException(
                "content size (" + content.size() + ") must match cursors size (" + cursors.size() + ")");
        }

        if (totalElementsOrNull != null && totalElementsOrNull < 0L) {

            throw new IllegalArgumentException("totalElements must be >= 0, was " + totalElementsOrNull);
        }
    }

    /**
     * Creates a {@code CursorPage} without a total-element count.
     *
     * @param  content     The page content.
     * @param  cursors     One cursor per row.
     * @param  pageRequest The originating cursor request.
     * @param  <T>         The type of the content.
     * @return             A new {@code CursorPage}.
     */
    public static <T> CursorPage<T> of(
        final List<T> content, final List<PageRequest.Cursor> cursors, final CursorPageRequest pageRequest) {

        return new CursorPage<>(content, cursors, pageRequest, null);
    }

    /**
     * Creates a {@code CursorPage} with a total-element count.
     *
     * @param  content       The page content.
     * @param  cursors       One cursor per row.
     * @param  pageRequest   The originating cursor request.
     * @param  totalElements The total element count across all
     *                       pages.
     * @param  <T>           The type of the content.
     * @return               A new {@code CursorPage}.
     */
    public static <T> CursorPage<T> of(
        final List<T> content, final List<PageRequest.Cursor> cursors, final CursorPageRequest pageRequest,
        final long totalElements) {

        return new CursorPage<>(content, cursors, pageRequest, totalElements);
    }

    /**
     * Creates an empty {@code CursorPage} — useful when a cursor
     * request yields no results.
     *
     * @param  pageRequest The originating cursor request.
     * @param  <T>         The type of the content.
     * @return             An empty {@code CursorPage}.
     */
    public static <T> CursorPage<T> empty(final CursorPageRequest pageRequest) {

        final Long emptyTotal;

        if (pageRequest.requestTotal()) {

            emptyTotal = 0L;
        } else {

            emptyTotal = null;
        }
        return new CursorPage<>(List.of(), List.of(), pageRequest, emptyTotal);
    }

    @Override
    public PageRequest.Cursor cursor(final int index) {

        return cursors.get(index);
    }

    @Override
    public boolean hasNext() {

        return !content.isEmpty() && content.size() == pageRequest.size();
    }

    @Override
    public boolean hasPrevious() {

        return !content.isEmpty();
    }

    @Override
    public PageRequest nextPageRequest() {

        if (!hasNext()) {

            throw new IllegalStateException("no next page");
        }
        final PageRequest.Cursor last = cursors.get(cursors.size() - 1);
        return PageRequest.afterCursor(last, pageRequest.page() + 1L, pageRequest.size(), pageRequest.requestTotal());
    }

    @Override
    public PageRequest previousPageRequest() {

        if (!hasPrevious()) {

            throw new IllegalStateException("no previous page");
        }
        final PageRequest.Cursor first = cursors.get(0);
        return PageRequest.beforeCursor(first, Math.max(PageRequest.FIRST_PAGE, pageRequest.page() - 1L),
            pageRequest.size(), pageRequest.requestTotal());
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
    public <R> CursorPage<R> map(final Function<? super T, ? extends R> mapper) {

        final List<R> mapped = new ArrayList<>(content.size());

        for (final T element: content) {

            mapped.add(mapper.apply(element));
        }
        return new CursorPage<>(mapped, cursors, pageRequest, totalElementsOrNull);
    }
}
