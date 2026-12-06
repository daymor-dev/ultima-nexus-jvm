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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * A page of a cursor-paginated GraphQL result.
 *
 * <p>
 * This is the cursor-connection shape GraphQL clients expect: the items
 * arrive as {@link Edge edges} carrying their cursors, and
 * {@link PageInfo} says whether more exist in either direction. Cursor
 * paging is used rather than offsets because an offset shifts whenever a
 * row is inserted or removed, so a client walking a busy list with
 * offsets silently skips and repeats items.
 * </p>
 *
 * <p>
 * {@code totalCount} is optional: counting an arbitrarily filtered set
 * costs a second query that most callers never read, so a resolver that
 * does not compute it reports {@code -1} rather than paying for it or
 * lying.
 * </p>
 *
 * {@snippet :
 *
 * Connection<Order> page = Connection.of(edges, pageInfo);
 *
 * for (Edge<Order> edge: page.edges()) {
 *
 *     process(edge.node());
 * }
 * }
 *
 * @param  <T>        the node type.
 * @param  edges      the items with their cursors, iteration-stable.
 * @param  pageInfo   where this page sits in the result.
 * @param  totalCount the total matching items, or {@code -1} when not
 *                    computed.
 * @author            Malcolm Rozé
 * @see               Edge
 * @see               PageInfo
 * @since             0.9.0
 */
public record Connection<T>(List<Edge<T>> edges, PageInfo pageInfo, long totalCount) {

    /** Reported as the total when a resolver did not count the full result. */
    public static final long COUNT_NOT_COMPUTED = -1L;

    /**
     * Canonical constructor copying the edges into an iteration-stable,
     * unmodifiable list.
     *
     * @param edges      the items with their cursors.
     * @param pageInfo   the page position.
     * @param totalCount the total matching items, or {@code -1}.
     */
    public Connection {

        Objects.requireNonNull(edges, "edges");
        Objects.requireNonNull(pageInfo, "pageInfo");
        edges = Collections.unmodifiableList(new ArrayList<>(edges));
    }

    /**
     * Creates a connection whose total was not computed.
     *
     * @param  <T>      the node type.
     * @param  edges    the items with their cursors.
     * @param  pageInfo the page position.
     * @return          the connection.
     */
    public static <T> Connection<T> of(final List<Edge<T>> edges, final PageInfo pageInfo) {

        return new Connection<>(edges, pageInfo, COUNT_NOT_COMPUTED);
    }

    /**
     * Creates an empty connection.
     *
     * @param  <T> the node type.
     * @return     a connection with no edges and no further pages.
     */
    public static <T> Connection<T> empty() {

        return new Connection<>(List.of(), PageInfo.EMPTY, 0L);
    }

    /**
     * Returns the nodes without their cursors.
     *
     * @return the items in page order.
     */
    public List<T> nodes() {

        final List<T> nodes = new ArrayList<>(edges.size());

        for (final Edge<T> edge: edges) {

            nodes.add(edge.node());
        }
        return Collections.unmodifiableList(nodes);
    }
}
