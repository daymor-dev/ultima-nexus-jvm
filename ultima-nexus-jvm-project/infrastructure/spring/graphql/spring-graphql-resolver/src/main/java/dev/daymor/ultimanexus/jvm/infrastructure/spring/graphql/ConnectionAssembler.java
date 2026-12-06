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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.graphql;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.application.contract.graphql.Connection;
import dev.daymor.ultimanexus.jvm.application.contract.graphql.Edge;
import dev.daymor.ultimanexus.jvm.application.contract.graphql.PageInfo;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorEncoder;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursoredPage;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;

/**
 * Renders a framework {@link Page} as a GraphQL cursor
 * {@link Connection}.
 *
 * <p>
 * A keyset-paged result already knows the cursor of each row, so those
 * cursors are used directly and a client paging forward resumes exactly
 * where it stopped even if rows were inserted meanwhile. An offset-paged
 * result has no per-row cursor to offer; its edges carry the row's
 * ordinal position instead, which is still a valid opaque cursor for a
 * client but shifts if the underlying data changes — the reason keyset
 * paging is the framework's default for large reads.
 * </p>
 *
 * {@snippet :
 *
 * Connection<Order> connection = assembler.assemble(page);
 * }
 *
 * @author Malcolm Rozé
 * @see    Connection
 * @since  0.9.0
 */
public final class ConnectionAssembler {

    /** Encodes a keyset cursor into the opaque token a client echoes back. */
    private final CursorEncoder cursorEncoder;

    /**
     * Creates an assembler encoding cursors with the given encoder.
     *
     * @param cursorEncoder the cursor encoder.
     */
    public ConnectionAssembler(final CursorEncoder cursorEncoder) {

        this.cursorEncoder = Objects.requireNonNull(cursorEncoder, "cursorEncoder");
    }

    /**
     * Renders the page as a cursor connection.
     *
     * @param  <T>  the node type.
     * @param  page the page to render.
     * @return      the connection a GraphQL client receives.
     */
    public <T> Connection<T> assemble(final Page<T> page) {

        Objects.requireNonNull(page, "page");
        final List<T> content = page.content();

        if (content.isEmpty()) {

            return new Connection<>(List.of(), PageInfo.EMPTY, totalOf(page));
        }
        final List<Edge<T>> edges = new ArrayList<>(content.size());

        for (int index = 0; index < content.size(); index++) {

            edges.add(new Edge<>(content.get(index), cursorAt(page, index)));
        }
        final PageInfo pageInfo
            = new PageInfo(page.hasNext(), page.hasPrevious(), edges.getFirst().cursor(), edges.getLast().cursor());
        return new Connection<>(edges, pageInfo, totalOf(page));
    }

    private String cursorAt(final Page<?> page, final int index) {

        if (page instanceof final CursoredPage<?> cursored) {

            return cursorEncoder.encode(cursored.cursor(index));
        }
        return String.valueOf(index);
    }

    private static long totalOf(final Page<?> page) {

        if (page.hasTotals()) {

            return page.totalElements();
        }
        return Connection.COUNT_NOT_COMPUTED;
    }
}
