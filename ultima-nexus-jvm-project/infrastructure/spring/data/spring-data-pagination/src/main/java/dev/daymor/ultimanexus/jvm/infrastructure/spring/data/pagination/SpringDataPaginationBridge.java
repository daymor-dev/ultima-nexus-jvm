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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.pagination;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.KeysetScrollPosition;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.ScrollPosition;
import org.springframework.data.domain.Window;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorPage;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPage;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Sort;

/**
 * Translates between the framework-agnostic pagination contract
 * and Spring Data's native pagination types.
 *
 * <p>
 * This class is the boundary where framework
 * {@link PageRequest} and
 * {@link dev.daymor.ultimanexus.jvm.application.contract.pagination.Order}
 * meet Spring Data {@link Pageable},
 * {@link org.springframework.data.domain.Sort},
 * {@link KeysetScrollPosition}, {@link Limit} and
 * {@link Window}. Offset-mode requests translate to
 * {@code Pageable}; cursor-mode requests translate to a
 * {@code KeysetScrollPosition} + {@code Limit} + {@code Sort}
 * triple consumed by Spring Data 4 keyset-scrolling repository
 * methods.
 * </p>
 *
 * <p>
 * <strong>Type-name collision:</strong> framework
 * {@code Sort} / {@code PageRequest} / {@code Page} share simple
 * names with Spring Data's {@code org.springframework.data.domain.*}
 * counterparts. Because Java has no {@code import as}, framework
 * types are imported (they dominate signatures) and Spring Data
 * types are referenced by fully-qualified name in method bodies.
 * </p>
 *
 * {@snippet :
 *
 * Pageable pageable = SpringDataPaginationBridge.toPageable(PageRequest.ofSize(20), order);
 *
 * KeysetScrollPosition position = SpringDataPaginationBridge.toScrollPosition(cursorRequest);
 *
 * Limit limit = SpringDataPaginationBridge.toLimit(cursorRequest);
 *
 * Page<Company> framework = SpringDataPaginationBridge.fromSpringPage(springPage, request);
 *
 * Page<Company> cursorPage = SpringDataPaginationBridge.fromWindow(window, cursorRequest);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.CouplingBetweenObjects")
public final class SpringDataPaginationBridge {

    /**
     * Synthetic sort-key surfaced by the framework's full-text
     * search infrastructure. The Spring Data sort skips entries
     * carrying this property because they are translated to a
     * JPA {@code ORDER BY ts_rank(...)} clause emitted directly
     * by the filtered-find specification.
     */
    private static final String SEARCH_RANK_SORT_KEY = "_searchRank";

    private SpringDataPaginationBridge() {

        // Not instantiable
    }

    /**
     * Translates a framework {@link PageRequest} with an
     * {@link dev.daymor.ultimanexus.jvm.application.contract.pagination.Order}
     * into a Spring Data {@link Pageable}.
     *
     * <p>
     * Cursor-mode requests are not handled here; persistence
     * adapters route them to
     * {@link #toScrollPosition(CursorPageRequest)} and
     * {@link #toLimit(PageRequest)} instead.
     * </p>
     *
     * @param  request                  The framework page
     *                                  request.
     * @param  order                    The framework ordering;
     *                                  may be unsorted.
     * @param  <T>                      The entity type the
     *                                  ordering is bound to.
     * @return                          A Spring Data
     *                                  {@link Pageable}.
     * @throws IllegalArgumentException if {@code request} is not
     *                                  offset-mode.
     */
    public static <T> Pageable toPageable(final PageRequest request, final Order<T> order) {

        if (!(request instanceof final OffsetPageRequest offset)) {

            throw new IllegalArgumentException("toPageable requires an OffsetPageRequest, got " + request.mode());
        }
        final org.springframework.data.domain.Sort springSort = toSpringSort(order);
        return org.springframework.data.domain.PageRequest.of((int) offset.zeroIndexedPage(), offset.size(),
            springSort);
    }

    /**
     * Translates a framework {@link CursorPageRequest} into a
     * Spring Data {@link KeysetScrollPosition} carrying both the
     * keyset and scrolling direction.
     *
     * <p>
     * The initial cursor request — one whose
     * {@link PageRequest#cursor()} is empty — is mapped to
     * {@link ScrollPosition#keyset()}. Subsequent requests
     * derived from a previous page's
     * {@link Page#nextPageRequest()} or
     * {@link Page#previousPageRequest()} carry a populated
     * {@link PageRequest.Cursor#keyset()} and translate to
     * {@link ScrollPosition#forward(Map)} or
     * {@link ScrollPosition#backward(Map)} respectively.
     * </p>
     *
     * @param  request The cursor request.
     * @return         A Spring Data
     *                 {@link KeysetScrollPosition}.
     */
    public static KeysetScrollPosition toScrollPosition(final CursorPageRequest request) {

        return toScrollPosition(request, null);
    }

    /**
     * Translates a {@link CursorPageRequest} into a Spring Data
     * {@link KeysetScrollPosition}, re-inflating a flattened
     * {@code @EmbeddedId} keyset back into its embeddable form (via the
     * {@link CursorIdCodecHolder} registered for {@code entityClass})
     * before Spring Data builds the keyset predicate.
     *
     * @param  request     the cursor page request
     * @param  entityClass the entity class, or {@code null} to skip
     *                     embedded-id inflation (plain scalar id)
     * @return             the Spring Data scroll position
     */
    public static
        KeysetScrollPosition toScrollPosition(final CursorPageRequest request, final @Nullable Class<?> entityClass) {

        return request.cursor().map(cursor -> {

            final Map<String, Object> keys
                = new LinkedHashMap<>(CursorIdCodecHolder.inflate(entityClass, cursor.keyset()));

            if (request.mode() == PageRequest.Mode.CURSOR_PREVIOUS) {

                return ScrollPosition.backward(keys);
            }
            return ScrollPosition.forward(keys);
        }).orElseGet(ScrollPosition::keyset);
    }

    /**
     * Translates a framework {@link PageRequest} into a Spring
     * Data {@link Limit} expressing the maximum page size.
     *
     * @param  request The framework page request.
     * @return         A Spring Data {@link Limit} of
     *                 {@code request.size()}.
     */
    public static Limit toLimit(final PageRequest request) {

        return Limit.of(request.size());
    }

    /**
     * Translates a framework {@link Order} into a Spring Data
     * {@link org.springframework.data.domain.Sort}, skipping any
     * synthetic sort-key entries that the persistence adapter
     * handles via a hand-built {@code ORDER BY} clause (e.g.
     * {@code _searchRank}).
     *
     * @param  order The framework ordering; may be unsorted.
     * @param  <T>   The entity type the ordering is bound to.
     * @return       A Spring Data
     *               {@link org.springframework.data.domain.Sort}.
     */
    public static <T> org.springframework.data.domain.Sort toSpringSort(final Order<T> order) {

        if (order.isUnsorted()) {

            return org.springframework.data.domain.Sort.unsorted();
        }
        final List<org.springframework.data.domain.Sort.Order> springOrders = new ArrayList<>(order.sorts().size());

        for (final Sort<? super T> sort: order) {

            if (SEARCH_RANK_SORT_KEY.equals(sort.property())) {

                continue;
            }
            springOrders.add(toSpringOrder(sort));
        }

        if (springOrders.isEmpty()) {

            return org.springframework.data.domain.Sort.unsorted();
        }
        return org.springframework.data.domain.Sort.by(springOrders);
    }

    /**
     * Translates a Spring Data {@link org.springframework.data.domain.Page}
     * into a framework {@link OffsetPage}.
     *
     * <p>
     * When {@link PageRequest#requestTotal()} is {@code false}
     * the total-elements count from the Spring Data page is
     * dropped on the floor; callers who paid for the count by
     * enabling totals get it back. Spring Data always computes
     * totals by design, so this is a lossy opt-out, not a
     * performance optimisation.
     * </p>
     *
     * @param  springPage The Spring Data page.
     * @param  request    The originating framework request.
     * @param  <E>        The entity type.
     * @return            A framework {@link OffsetPage}
     *                    preserving totals when requested.
     */
    public static <
        E> Page<E> fromSpringPage(final org.springframework.data.domain.Page<E> springPage, final PageRequest request) {

        if (request.requestTotal()) {

            return OffsetPage.of(springPage.getContent(), request, springPage.getTotalElements());
        }
        return OffsetPage.of(springPage.getContent(), request);
    }

    /**
     * Translates a Spring Data {@link Window} into a framework
     * {@link CursorPage}, extracting one cursor per row from the
     * window's {@link Window#positionAt(int)} accessor.
     *
     * <p>
     * Per-row cursors carry the property-keyed keyset returned by
     * {@link KeysetScrollPosition#getKeys()} so that subsequent
     * {@link Page#nextPageRequest()} /
     * {@link Page#previousPageRequest()} requests round-trip
     * faithfully through {@link #toScrollPosition(CursorPageRequest)}.
     * </p>
     *
     * @param  window  The Spring Data window.
     * @param  request The originating cursor request.
     * @param  <E>     The entity type.
     * @return         A framework {@link CursorPage} (totals
     *                 always {@code null} — Spring Data does not
     *                 compute totals for keyset queries).
     */
    public static <E> Page<E> fromWindow(final Window<E> window, final CursorPageRequest request) {

        return fromWindow(window, request, null);
    }

    /**
     * Maps a Spring Data {@link Window} into a framework
     * {@link CursorPage}, flattening each row's {@code @EmbeddedId}
     * keyset value into its inner scalar columns (via the
     * {@link CursorIdCodecHolder} registered for {@code entityClass}) so
     * the cursor token can encode it.
     *
     * @param  window      The Spring Data window.
     * @param  request     The originating cursor request.
     * @param  entityClass The entity class, or {@code null} for a plain
     *                     scalar id (no embedded-id flattening).
     * @param  <E>         The entity type.
     * @return             A framework {@link CursorPage}.
     */
    public static <E> Page<E> fromWindow(
        final Window<E> window, final CursorPageRequest request, final @Nullable Class<?> entityClass) {

        final List<E> content = window.getContent();
        final List<PageRequest.Cursor> cursors = new ArrayList<>(content.size());

        for (int index = 0; index < content.size(); index++) {

            cursors.add(toFrameworkCursor(window.positionAt(index), entityClass));
        }
        return CursorPage.of(content, cursors, request);
    }

    private static
        PageRequest.Cursor toFrameworkCursor(final ScrollPosition position, final @Nullable Class<?> entityClass) {

        if (!(position instanceof final KeysetScrollPosition keyset)) {

            throw new IllegalStateException(
                "expected KeysetScrollPosition from cursor-mode window, got " + position.getClass().getName());
        }
        return PageRequest.Cursor.forKeyset(CursorIdCodecHolder.flatten(entityClass, keyset.getKeys()));
    }

    private static <T> org.springframework.data.domain.Sort.Order toSpringOrder(final Sort<? super T> sort) {

        final org.springframework.data.domain.Sort.Direction direction;

        if (sort.isAscending()) {

            direction = org.springframework.data.domain.Sort.Direction.ASC;
        } else {

            direction = org.springframework.data.domain.Sort.Direction.DESC;
        }
        final org.springframework.data.domain.Sort.Order springOrder
            = new org.springframework.data.domain.Sort.Order(direction, sort.property());

        if (sort.ignoreCase()) {

            return springOrder.ignoreCase();
        }
        return springOrder;
    }
}
