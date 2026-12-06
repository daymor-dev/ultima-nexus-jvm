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
 * Where a page sits within a cursor-paginated result.
 *
 * <p>
 * This is the {@code PageInfo} of the GraphQL cursor-connection
 * convention: it tells a client whether more data exists in either
 * direction and gives it the cursors to ask for it. An empty page carries
 * {@code null} cursors and reports no further pages, which is what lets a
 * client stop cleanly rather than loop on an empty result.
 * </p>
 *
 * {@snippet :
 *
 * PageInfo info = new PageInfo(true, false, "b3JkZXI6MQ", "b3JkZXI6MjA");
 *
 * if (info.hasNextPage()) {
 *
 *     // request the next page after info.endCursor()
 * }
 * }
 *
 * @param  hasNextPage     whether more items follow this page.
 * @param  hasPreviousPage whether items precede this page.
 * @param  startCursor     the first item's cursor, or {@code null} when
 *                         the page is empty.
 * @param  endCursor       the last item's cursor, or {@code null} when the
 *                         page is empty.
 * @author                 Malcolm Rozé
 * @see                    Connection
 * @since                  0.9.0
 */
public record PageInfo(
    boolean hasNextPage, boolean hasPreviousPage, @Nullable String startCursor, @Nullable String endCursor) {

    /** The page info of a result with no items at all. */
    public static final PageInfo EMPTY = new PageInfo(false, false, null, null);
}
