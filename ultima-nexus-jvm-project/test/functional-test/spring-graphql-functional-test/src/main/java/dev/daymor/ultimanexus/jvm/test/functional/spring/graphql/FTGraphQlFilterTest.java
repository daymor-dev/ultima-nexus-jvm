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
 * The assertions a generated GraphQL list filter must satisfy.
 *
 * <p>
 * The filter argument binds into the same typed filter record the REST
 * transport binds, so these assertions check what a schema-and-resolver
 * mismatch would silently break: that each operator really narrows the
 * rows, and that criteria combine by conjunction unless {@code or} is set.
 * </p>
 *
 * <p>
 * Every test seeds its own three rows through the entity's create
 * mutation, with values carrying a token unique to that test, and filters
 * on that token. The assertions therefore hold however many rows other
 * suites have left in the shared database. The rows are deleted again
 * through the delete mutation when the entity publishes one, so a suite
 * that counts rows later is not thrown off by them.
 * </p>
 *
 * {@snippet :
 *
 * class OrderGraphQlFT implements FTGraphQlReadTest, FTGraphQlFilterTest {
 *     // accessors only
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTGraphQlCountTest
 * @since  0.9.0
 */
public interface FTGraphQlFilterTest extends GraphQlFilterHarness {

    /** Component-name suffix of the prefix operator. */
    String STARTS_WITH_SUFFIX = "StartsWith";

    /**
     * Asserts equality matches exactly one seeded row.
     */
    @Test
    @DisplayName("filter: { <field>Eq } lists exactly the matching row")
    default void shouldListExactMatchWhenFilteredByEquality() {

        final GraphQlFilterDataset dataset = GraphQlFilterSeeding.seed(this);
        final long matched = GraphQlFilterSeeding.listed(this,
            GraphQlFilterSeeding.criterion(this, GraphQlFilterSeeding.EQ_SUFFIX, dataset.other()));
        GraphQlFilterSeeding.remove(this, dataset);

        Assertions.assertEquals(1L, matched, "the equality filter should list exactly one seeded row");
    }
}
