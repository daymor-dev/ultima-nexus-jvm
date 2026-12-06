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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A request for a single, well-specified page of query results.
 *
 * <p>
 * {@code PageRequest} is sealed to permit two implementations:
 * {@link OffsetPageRequest} for traditional page-number /
 * page-size pagination, and {@link CursorPageRequest} for
 * cursor-based pagination where the boundary between pages is
 * defined by the key values of a result row rather than a numeric
 * offset.
 * </p>
 *
 * <p>
 * Callers construct instances via static factories:
 * </p>
 *
 * {@snippet :
 *
 * PageRequest offset = PageRequest.ofPage(2, 20, true);
 *
 * PageRequest firstPage = PageRequest.ofSize(50);
 *
 * PageRequest afterCursor = PageRequest.afterCursor(cursor, 1, 20, true);
 *
 * PageRequest withoutCount = PageRequest.ofPage(1).withoutTotal();
 * }
 *
 * @author Malcolm Rozé
 * @see    OffsetPageRequest
 * @see    CursorPageRequest
 * @see    Page
 * @since  0.9.0
 */
public sealed interface PageRequest permits OffsetPageRequest, CursorPageRequest {

    /** Default page size when none is specified. */
    int DEFAULT_SIZE = 10;

    /** Page number of the first page (pages are 1-indexed). */
    long FIRST_PAGE = 1L;

    /**
     * Returns the 1-indexed page number being requested. For
     * cursor-based requests, this is the logical page number
     * relative to the cursor anchor.
     *
     * @return The requested page number, always &ge;
     *         {@value #FIRST_PAGE}.
     */
    long page();

    /**
     * Returns the maximum number of results per page.
     *
     * @return The page size, always &gt; 0.
     */
    int size();

    /**
     * Returns a copy of this request with the given page size.
     *
     * @param  maxPageSize The new page size.
     * @return             A new {@code PageRequest} with the given
     *                     size.
     */
    PageRequest size(int maxPageSize);

    /**
     * Returns the pagination mode: offset, cursor-next, or
     * cursor-previous.
     *
     * @return The pagination mode, never {@code null}.
     */
    Mode mode();

    /**
     * Returns {@code true} when the adapter should also compute
     * the total-element count (and therefore total-page count)
     * for the matching query.
     *
     * @return {@code true} to request {@code totalElements} /
     *         {@code totalPages} on the returned {@link Page};
     *         {@code false} to skip the count query for
     *         performance.
     */
    boolean requestTotal();

    /**
     * Returns the cursor bounding this request, if any. Always
     * empty for {@link Mode#OFFSET} requests.
     *
     * @return The cursor, or {@link Optional#empty()} for offset
     *         requests.
     */
    Optional<Cursor> cursor();

    /**
     * Returns a copy of this request with {@code requestTotal}
     * set to {@code true}.
     *
     * @return A new {@code PageRequest} that will populate
     *         totals.
     */
    PageRequest withTotal();

    /**
     * Returns a copy of this request with {@code requestTotal}
     * set to {@code false}.
     *
     * @return A new {@code PageRequest} that will skip the count
     *         query.
     */
    PageRequest withoutTotal();

    /**
     * Creates an offset request for the given page, with default
     * size {@value #DEFAULT_SIZE} and totals enabled.
     *
     * @param  pageNumber The 1-indexed page number.
     * @return            An offset-mode {@code PageRequest}.
     */
    static PageRequest ofPage(final long pageNumber) {

        return new OffsetPageRequest(pageNumber, DEFAULT_SIZE, true);
    }

    /**
     * Creates an offset request with explicit page, size, and
     * totals setting.
     *
     * @param  pageNumber   The 1-indexed page number.
     * @param  maxPageSize  The page size.
     * @param  requestTotal {@code true} to populate totals on the
     *                      response.
     * @return              An offset-mode {@code PageRequest}.
     */
    static PageRequest ofPage(final long pageNumber, final int maxPageSize, final boolean requestTotal) {

        return new OffsetPageRequest(pageNumber, maxPageSize, requestTotal);
    }

    /**
     * Creates an offset request for the first page with the given
     * size.
     *
     * @param  maxPageSize The page size.
     * @return             An offset-mode {@code PageRequest} for
     *                     page {@value #FIRST_PAGE}.
     */
    static PageRequest ofSize(final int maxPageSize) {

        return new OffsetPageRequest(FIRST_PAGE, maxPageSize, true);
    }

    /**
     * Creates an initial cursor-mode request — the very first
     * page when no cursor is yet known. The persistence backend
     * chooses the starting position (typically the first row in
     * the requested sort order).
     *
     * @param  maxPageSize  The page size.
     * @param  requestTotal {@code true} to populate totals on the
     *                      response.
     * @return              A cursor-next {@code PageRequest}
     *                      with no boundary cursor.
     */
    static PageRequest initialCursor(final int maxPageSize, final boolean requestTotal) {

        return new CursorPageRequest(FIRST_PAGE, maxPageSize, requestTotal, Mode.CURSOR_NEXT, null);
    }

    /**
     * Creates a cursor-next request positioned after the given
     * cursor.
     *
     * @param  cursor       The cursor to advance past.
     * @param  pageNumber   The logical page number relative to the
     *                      cursor anchor (typically {@code 1} for
     *                      "the page immediately after the
     *                      cursor").
     * @param  maxPageSize  The page size.
     * @param  requestTotal {@code true} to populate totals on the
     *                      response.
     * @return              A cursor-next {@code PageRequest}.
     */
    static PageRequest afterCursor(
        final Cursor cursor, final long pageNumber, final int maxPageSize, final boolean requestTotal) {

        return new CursorPageRequest(pageNumber, maxPageSize, requestTotal, Mode.CURSOR_NEXT, cursor);
    }

    /**
     * Creates a cursor-previous request positioned before the
     * given cursor.
     *
     * @param  cursor       The cursor to retreat before.
     * @param  pageNumber   The logical page number relative to the
     *                      cursor anchor.
     * @param  maxPageSize  The page size.
     * @param  requestTotal {@code true} to populate totals on the
     *                      response.
     * @return              A cursor-previous {@code PageRequest}.
     */
    static PageRequest beforeCursor(
        final Cursor cursor, final long pageNumber, final int maxPageSize, final boolean requestTotal) {

        return new CursorPageRequest(pageNumber, maxPageSize, requestTotal, Mode.CURSOR_PREVIOUS, cursor);
    }

    /**
     * The pagination strategy used by a {@link PageRequest}.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    enum Mode {

        /** Traditional offset-based pagination. */
        OFFSET,

        /** Cursor-based pagination, advancing past a cursor. */
        CURSOR_NEXT,

        /** Cursor-based pagination, retreating before a cursor. */
        CURSOR_PREVIOUS;

        /**
         * Returns {@code true} if this mode is cursor-based
         * (either direction).
         *
         * @return {@code true} for {@link #CURSOR_NEXT} or
         *         {@link #CURSOR_PREVIOUS}.
         */
        public boolean isCursor() {

            return this != OFFSET;
        }
    }

    /**
     * An opaque cursor identifying a position in a result set via
     * the key values of a boundary row.
     *
     * <p>
     * A {@code Cursor} wraps a property-keyed map of values
     * matching the sort keys of the query, plus a tiebreaker
     * (typically the entity ID) that uniquely orders rows tied on
     * the primary cursor field. The map preserves the property
     * order of the originating sort so persistence adapters can
     * reconstruct keyset comparisons. Implementations are
     * responsible for serialising cursors to and from opaque
     * strings at the HTTP boundary; the contract itself does not
     * mandate a wire format.
     * </p>
     *
     * {@snippet :
     *
     * PageRequest.Cursor cursor = PageRequest.Cursor.forKeyset(Map.of(
     *
     *     "name", "Alice",
     *
     *     "id", UUID.randomUUID()));
     *
     * PageRequest req = PageRequest.afterCursor(cursor, 1, 20, true);
     * }
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    interface Cursor {

        /**
         * Returns the number of key entries in this cursor.
         *
         * @return The cursor size, always &ge; 1.
         */
        int size();

        /**
         * Returns the key value at the specified position in the
         * underlying ordered keyset.
         *
         * @param  index                     0-indexed position
         *                                   into the key values.
         * @return                           The key value at
         *                                   {@code index}.
         * @throws IndexOutOfBoundsException if {@code index} is
         *                                   out of range.
         */
        Object get(int index);

        /**
         * Returns all key values as an unmodifiable list, in
         * sort-key order with the tiebreaker last.
         *
         * @return An immutable list of key values.
         */
        List<Object> elements();

        /**
         * Returns the keyset as an unmodifiable, insertion-ordered
         * property-name to value map. The first entries match the
         * primary cursor sort fields and the last entry is the
         * tiebreaker (typically the entity id).
         *
         * @return An unmodifiable, ordered keyset map.
         */
        Map<String, Object> keyset();

        /**
         * Creates a {@code Cursor} from a property-keyed,
         * insertion-ordered keyset map.
         *
         * @param  keyset The ordered keyset, indexed by property
         *                name. Must not be empty.
         * @return        A new {@code Cursor} wrapping the given
         *                keyset.
         */
        static Cursor forKeyset(final Map<String, ?> keyset) {

            if (keyset.isEmpty()) {

                throw new IllegalArgumentException("cursor must have at least one key entry");
            }
            return new KeyValueCursor(new LinkedHashMap<>(keyset));
        }
    }
}
