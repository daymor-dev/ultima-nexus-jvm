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

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The assertions a generated GraphQL count query must satisfy.
 *
 * <p>
 * The count takes the same filter argument as the list query and hands the
 * same neutral filter to the service's count, so it must agree with the list
 * under a filter and count every row without one. Like the filter suite,
 * every test seeds and removes its own rows through the mutations.
 * </p>
 *
 * {@snippet :
 *
 * class OrderGraphQlFT implements FTGraphQlFilterTest, FTGraphQlCountTest {
 *     // accessors only
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTGraphQlFilterTest
 * @since  0.9.0
 */
public interface FTGraphQlCountTest extends GraphQlFilterHarness {

    /**
     * Returns the {@code Query} field name of the count.
     *
     * @return the count field name.
     */
    String getCountFieldName();

    /**
     * Asserts the count agrees with the list under the same filter.
     */
    @Test
    @DisplayName("<entity>Count(filter:) counts the rows the filter matches")
    default void shouldCountTheMatchingRowsWhenCountedWithFilter() {

        final GraphQlFilterDataset dataset = GraphQlFilterSeeding.seed(this);
        final long counted = GraphQlFilterSeeding.count(this, getCountFieldName(),
            "(filter: { "
                + GraphQlFilterSeeding.criterion(this, GraphQlFilterSeeding.EQ_SUFFIX, dataset.other())
                + " })");
        GraphQlFilterSeeding.remove(this, dataset);

        Assertions.assertEquals(1L, counted, "the filtered count should count exactly the matching row");
    }

    /**
     * Asserts the unfiltered count grows by exactly the seeded rows.
     */
    @Test
    @DisplayName("<entity>Count without a filter counts every row")
    default void shouldCountEveryRowWhenCountedWithoutFilter() {

        final long before = GraphQlFilterSeeding.count(this, getCountFieldName(), "");
        final GraphQlFilterDataset dataset = GraphQlFilterSeeding.seed(this);
        final long after = GraphQlFilterSeeding.count(this, getCountFieldName(), "");
        GraphQlFilterSeeding.remove(this, dataset);

        Assertions.assertEquals(GraphQlFilterSeeding.SEEDED_ROWS, after - before,
            "the unfiltered count should include every row");
    }
}
