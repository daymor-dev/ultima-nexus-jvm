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

import java.util.Objects;

/**
 * One item of a cursor-paginated result, paired with its cursor.
 *
 * <p>
 * The cursor belongs to the edge rather than to the node because it
 * identifies a <em>position</em> in this particular ordering, not a
 * property of the item: the same entity appears at different cursors
 * under different sorts.
 * </p>
 *
 * {@snippet :
 *
 * Edge<Order> edge = new Edge<>(order, "b3JkZXI6MQ");
 * }
 *
 * @param  <T>    the node type.
 * @param  node   the item.
 * @param  cursor the opaque position of this item in the current
 *                ordering.
 * @author        Malcolm Rozé
 * @see           Connection
 * @since         0.9.0
 */
public record Edge<T>(T node, String cursor) {

    /**
     * Canonical constructor enforcing both components.
     *
     * @param node   the item.
     * @param cursor the opaque position.
     */
    public Edge {

        Objects.requireNonNull(node, "node");
        Objects.requireNonNull(cursor, "cursor");
    }
}
