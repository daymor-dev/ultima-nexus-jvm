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
 * The inequality operator of the GraphQL list filter, narrowed by a prefix.
 *
 * <p>
 * The generator mixes this suite in only when the chosen filter field exposes the operator and the prefix
 * operator it is combined with.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTGraphQlFilterTest
 * @since  0.9.0
 */
public interface FTGraphQlFilterNeqTest extends FTGraphQlFilterTest {

    /**
     * Asserts inequality narrows a prefix match down to the other row.
     */
    @Test
    @DisplayName("filter: { <field>Neq, <field>StartsWith } excludes the named row")
    default void shouldExcludeTheNamedRowWhenFilteredByInequality() {

        final GraphQlFilterDataset dataset = GraphQlFilterSeeding.seed(this);
        final String criteria = GraphQlFilterSeeding.criterion(this, "Neq", dataset.alpha())
            + GraphQlFilterSeeding.SEPARATOR
            + GraphQlFilterSeeding.criterion(this, STARTS_WITH_SUFFIX, dataset.prefix());
        final long matched = GraphQlFilterSeeding.listed(this, criteria);
        GraphQlFilterSeeding.remove(this, dataset);

        Assertions.assertEquals(1L, matched, "the inequality should leave one of the two prefix matches");
    }
}
