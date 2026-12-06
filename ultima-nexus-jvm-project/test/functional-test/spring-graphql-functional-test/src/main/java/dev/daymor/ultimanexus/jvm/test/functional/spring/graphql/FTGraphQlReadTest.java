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

package dev.daymor.ultimanexus.jvm.test.functional.spring.graphql;

import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The assertions every generated GraphQL read surface must satisfy.
 *
 * <p>
 * These cover what is easy to get subtly wrong and impossible to see
 * from the generator's output alone: that the schema the engine loaded
 * actually binds to the emitted resolvers, and that the page-size clamp
 * really bounds an unbounded request.
 * </p>
 *
 * {@snippet :
 *
 * class OrderGraphQlFT implements FTGraphQlReadTest {
 *     // accessors only
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    GraphQlTestHarness
 * @since  0.9.0
 */
public interface FTGraphQlReadTest extends GraphQlTestHarness {

    /** A page size far above the clamp, standing in for an unbounded request. */
    int OVERSIZED_PAGE = 100_000;

    /** The ceiling a page request is clamped to, mirroring {@code ConnectionRequest.MAX_PAGE_SIZE}. */
    int MAX_PAGE_SIZE = 100;

    /** The JSON path of every edge's cursor within a connection. */
    String EDGE_CURSORS_PATH = ".edges[*].cursor";

    /**
     * Asserts the collection read answers as a cursor connection.
     */
    @Test
    @DisplayName("The list query answers as a cursor connection")
    default void shouldAnswerAsCursorConnectionWhenListed() {

        final List<String> cursors = getGraphQlTester()
            .document("{ " + getListFieldName() + " { edges { cursor } pageInfo { hasNextPage } } }")
            .execute()
            .path(getListFieldName() + EDGE_CURSORS_PATH)
            .entityList(String.class)
            .get();

        Assertions.assertTrue(cursors != null,
            () -> "the " + getListFieldName() + " query should answer with an edges array");
    }

    /**
     * Asserts an oversized page request is clamped rather than refused,
     * and really does bound what comes back.
     */
    @Test
    @DisplayName("An oversized page request is clamped rather than refused")
    default void shouldClampThePageWhenOversizedRequested() {

        final List<String> cursors = getGraphQlTester()
            .document("{ " + getListFieldName() + "(first: " + OVERSIZED_PAGE + ") { edges { cursor } } }")
            .execute()
            .path(getListFieldName() + EDGE_CURSORS_PATH)
            .entityList(String.class)
            .get();

        // The point is the ceiling, not the row count: an unbounded `first` must not stream the whole table.
        // Reaching this assertion at all also shows the request was answered rather than refused, since an
        // errored response fails the path extraction above.
        Assertions.assertTrue(cursors.size() <= MAX_PAGE_SIZE,
            () -> "an oversized page request should be clamped to at most "
                + MAX_PAGE_SIZE
                + " rows, but returned "
                + cursors.size());
    }

    /**
     * Asserts the schema the engine loaded publishes the entity's type,
     * which is what proves the generated fragment was found and parsed.
     */
    @Test
    @DisplayName("The generated type is present in the served schema")
    default void shouldPublishTheGeneratedTypeWhenIntrospected() {

        final String typeName
            = getGraphQlTester().document("{ __type(name: \"" + getGraphQlTypeName() + "\") " + "{ name } }")
                .execute()
                .path("__type.name")
                .entity(String.class)
                .get();

        Assertions.assertTrue(getGraphQlTypeName().equals(typeName),
            () -> "the served schema should publish type "
                + getGraphQlTypeName()
                + ", but introspection returned "
                + typeName);
    }
}
