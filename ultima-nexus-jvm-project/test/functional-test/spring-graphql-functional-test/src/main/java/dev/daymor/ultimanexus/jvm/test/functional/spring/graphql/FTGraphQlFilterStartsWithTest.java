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
 * The prefix operator of the GraphQL list filter, and the two tests that combine it with equality.
 *
 * <p>
 * The generator mixes this suite in only when the chosen filter field exposes the operator.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTGraphQlFilterTest
 * @since  0.9.0
 */
public interface FTGraphQlFilterStartsWithTest extends FTGraphQlFilterTest {

    /**
     * Asserts the prefix operator matches the two rows sharing the prefix.
     */
    @Test
    @DisplayName("filter: { <field>StartsWith } lists the prefix matches")
    default void shouldListPrefixMatchesWhenFilteredByStartsWith() {

        final GraphQlFilterDataset dataset = GraphQlFilterSeeding.seed(this);
        final long matched = GraphQlFilterSeeding.listed(this,
            GraphQlFilterSeeding.criterion(this, STARTS_WITH_SUFFIX, dataset.prefix()));
        GraphQlFilterSeeding.remove(this, dataset);

        Assertions.assertEquals(2L, matched, "the prefix filter should list the two rows sharing the prefix");
    }

    /**
     * Asserts criteria combine by conjunction when {@code or} is absent.
     */
    @Test
    @DisplayName("filter: { <field>Eq, <field>StartsWith } is a conjunction and matches none")
    default void shouldCombineByConjunctionWhenOrFlagAbsent() {

        final GraphQlFilterDataset dataset = GraphQlFilterSeeding.seed(this);
        final long matched = GraphQlFilterSeeding.listed(this, bothAnchors(dataset));
        GraphQlFilterSeeding.remove(this, dataset);

        Assertions.assertEquals(0L, matched, "criteria should combine by conjunction when or is not set");
    }

    /**
     * Asserts criteria combine by disjunction when {@code or} is set.
     */
    @Test
    @DisplayName("filter: { <field>Eq, <field>StartsWith, or: true } is a disjunction")
    default void shouldCombineByDisjunctionWhenOrFlagSet() {

        final GraphQlFilterDataset dataset = GraphQlFilterSeeding.seed(this);
        final long matched = GraphQlFilterSeeding.listed(this, bothAnchors(dataset) + ", or: true");
        GraphQlFilterSeeding.remove(this, dataset);

        Assertions.assertEquals(GraphQlFilterSeeding.SEEDED_ROWS, matched,
            "criteria should combine by disjunction when or is set");
    }

    private String bothAnchors(final GraphQlFilterDataset dataset) {

        return GraphQlFilterSeeding.criterion(this, GraphQlFilterSeeding.EQ_SUFFIX, dataset.other())
            + GraphQlFilterSeeding.SEPARATOR
            + GraphQlFilterSeeding.criterion(this, STARTS_WITH_SUFFIX, dataset.prefix());
    }
}
