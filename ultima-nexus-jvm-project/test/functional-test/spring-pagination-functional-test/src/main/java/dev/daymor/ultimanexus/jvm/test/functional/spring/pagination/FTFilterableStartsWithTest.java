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

package dev.daymor.ultimanexus.jvm.test.functional.spring.pagination;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The {@code <field>StartsWith} operator of the filterable suite, and the two
 * tests that compose it with {@code Eq} under the {@code or} flag.
 *
 * <p>
 * The generator mixes this suite in only when the chosen filter field exposes the
 * operator.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTFilterableFindAllTest
 * @since  0.9.0
 */
public interface FTFilterableStartsWithTest extends FTFilterableFindAllTest {

    @Test
    @DisplayName("GET ?<field>StartsWith=<prefix> returns prefix matches")
    default void shouldReachStartsWithOperatorWhenFilterApplied() {

        seedFilterDataset();
        final FilterScenario scenario = filterScenario();
        FilterTotals.assertTotal(this, scenario,
            scenario.filterField() + STARTS_WITH_SUFFIX + "=" + scenario.prefixValue(),
            scenario.startsWithMatchCount());
    }

    @Test
    @DisplayName("GET ?<field>Eq=<value>&<field>StartsWith=<prefix>&or=true returns the disjunction")
    default void shouldComposeCriteriaWithDisjunctionWhenOrFlagPresent() {

        seedFilterDataset();
        final FilterScenario scenario = filterScenario();
        FilterTotals.assertTotal(this, scenario, eqAndStartsWith(scenario) + "&" + OR_FLAG_TRUE,
            scenario.orMatchCount());
    }

    @Test
    @DisplayName("GET ?<field>Eq=<value>&<field>StartsWith=<prefix> defaults to conjunction and matches none")
    default void shouldDefaultToConjunctionWhenOrFlagAbsent() {

        seedFilterDataset();
        final FilterScenario scenario = filterScenario();
        FilterTotals.assertTotal(this, scenario, eqAndStartsWith(scenario), 0L);
    }

    private static String eqAndStartsWith(final FilterScenario scenario) {

        return scenario.filterField()
            + EQ_SUFFIX
            + "="
            + scenario.eqValue()
            + "&"
            + scenario.filterField()
            + STARTS_WITH_SUFFIX
            + "="
            + scenario.prefixValue();
    }
}
