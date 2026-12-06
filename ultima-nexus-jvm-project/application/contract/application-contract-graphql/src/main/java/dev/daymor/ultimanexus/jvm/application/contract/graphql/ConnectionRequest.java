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

package dev.daymor.ultimanexus.jvm.application.contract.graphql;

import org.jspecify.annotations.Nullable;

/**
 * What a caller asked for when reading a cursor-paginated field.
 *
 * <p>
 * The GraphQL cursor-connection convention names the forward arguments
 * {@code first}/{@code after} and the backward ones {@code last}/{@code
 * before}. This record is the neutral reading of those four, resolved
 * once so a resolver never re-parses raw arguments.
 * </p>
 *
 * <p>
 * A page size is always clamped to {@link #MAX_PAGE_SIZE}. An unbounded
 * {@code first} is the standard GraphQL denial-of-service vector — one
 * query asking for every row — so the ceiling is enforced in the neutral
 * contract rather than left to each transport to remember.
 * </p>
 *
 * {@snippet :
 *
 * ConnectionRequest request = ConnectionRequest.forward(20, afterCursor);
 *
 * int size = request.resolvedSize();
 * }
 *
 * @param  first  how many items to take from the start, or {@code null}.
 * @param  after  the cursor to start after, or {@code null}.
 * @param  last   how many items to take from the end, or {@code null}.
 * @param  before the cursor to end before, or {@code null}.
 * @author        Malcolm Rozé
 * @see           Connection
 * @since         0.9.0
 */
public record ConnectionRequest(
    @Nullable Integer first, @Nullable String after, @Nullable Integer last, @Nullable String before) {

    /** The largest page a single request may ask for. */
    public static final int MAX_PAGE_SIZE = 100;

    /** The page size applied when the caller named none. */
    public static final int DEFAULT_PAGE_SIZE = 20;

    /**
     * Creates a forward-paging request.
     *
     * @param  first how many items to take.
     * @param  after the cursor to start after, or {@code null} to start
     *               at the beginning.
     * @return       the request.
     */
    public static ConnectionRequest forward(final @Nullable Integer first, final @Nullable String after) {

        return new ConnectionRequest(first, after, null, null);
    }

    /**
     * Creates a backward-paging request.
     *
     * @param  last   how many items to take from the end.
     * @param  before the cursor to end before, or {@code null} to end at
     *                the last item.
     * @return        the request.
     */
    public static ConnectionRequest backward(final @Nullable Integer last, final @Nullable String before) {

        return new ConnectionRequest(null, null, last, before);
    }

    /**
     * Returns whether the caller is paging backward.
     *
     * @return {@code true} when a backward argument was supplied.
     */
    public boolean isBackward() {

        return last != null || before != null;
    }

    /**
     * Returns the page size to apply, defaulted and clamped.
     *
     * <p>
     * A missing size becomes {@link #DEFAULT_PAGE_SIZE}; a size above
     * {@link #MAX_PAGE_SIZE} is clamped rather than rejected, so a
     * client asking for too much still gets a usable answer; a
     * non-positive size falls back to the default because zero or
     * negative has no meaning as a page.
     * </p>
     *
     * @return the effective page size.
     */
    public int resolvedSize() {

        final Integer requested;

        if (isBackward()) {

            requested = last;
        } else {

            requested = first;
        }

        if (requested == null || requested <= 0) {

            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(requested, MAX_PAGE_SIZE);
    }

    /**
     * Returns the cursor the page is anchored at, in whichever direction
     * the caller is paging.
     *
     * @return the anchoring cursor, or {@code null} to start from the
     *         end of the ordering.
     */
    public @Nullable String resolvedCursor() {

        if (isBackward()) {

            return before;
        }
        return after;
    }
}
