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
 * The {@code <field>Neq} operator of the filterable suite.
 *
 * <p>
 * The generator mixes this suite in only when the chosen filter field exposes the
 * operator: a field may be curated to a narrower set (for example
 * {@code @Filter(operators = {EQ, STARTS_WITH})}), and a test for an operator the
 * controller does not bind would pass on an ignored query parameter.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTFilterableFindAllTest
 * @since  0.9.0
 */
public interface FTFilterableNeqTest extends FTFilterableFindAllTest {

    @Test
    @DisplayName("GET ?<field>Neq=<value> returns the complement of the exact match")
    default void shouldReachNeqOperatorWhenFilterApplied() {

        seedFilterDataset();
        final FilterScenario scenario = filterScenario();
        FilterTotals.assertTotal(this, scenario, scenario.filterField() + NEQ_SUFFIX + "=" + scenario.eqValue(),
            scenario.neqMatchCount());
    }
}
