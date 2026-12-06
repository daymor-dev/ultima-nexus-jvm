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

import java.util.Locale;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The case-insensitive contains operator of the GraphQL list filter.
 *
 * <p>
 * The generator mixes this suite in only when the chosen filter field exposes the operator.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTGraphQlFilterTest
 * @since  0.9.0
 */
public interface FTGraphQlFilterCaseInsensitiveTest extends FTGraphQlFilterTest {

    /**
     * Asserts the case-insensitive contains operator ignores case.
     */
    @Test
    @DisplayName("filter: { <field>IContains } matches regardless of case")
    default void shouldIgnoreCaseWhenFilteredByCaseInsensitiveContains() {

        final GraphQlFilterDataset dataset = GraphQlFilterSeeding.seed(this);
        final long matched = GraphQlFilterSeeding.listed(this,
            GraphQlFilterSeeding.criterion(this, "IContains", dataset.prefix().toLowerCase(Locale.ROOT)));
        GraphQlFilterSeeding.remove(this, dataset);

        Assertions.assertEquals(2L, matched, "the case-insensitive filter should match the prefix whatever its case");
    }
}
