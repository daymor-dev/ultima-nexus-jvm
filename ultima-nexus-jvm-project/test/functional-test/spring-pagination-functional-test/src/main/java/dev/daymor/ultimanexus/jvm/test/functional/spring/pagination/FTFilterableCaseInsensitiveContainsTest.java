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

import java.util.Locale;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The case-insensitive {@code <field>IContains} operator of the filterable suite.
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
public interface FTFilterableCaseInsensitiveContainsTest extends FTFilterableFindAllTest {

    @Test
    @DisplayName("GET ?<field>IContains=<lower> matches case-insensitively")
    default void shouldReachCaseInsensitiveContainsOperator() {

        seedFilterDataset();
        final FilterScenario scenario = filterScenario();
        FilterTotals.assertTotal(this, scenario,
            scenario.filterField() + I_CONTAINS_SUFFIX + "=" + scenario.prefixValue().toLowerCase(Locale.ROOT),
            scenario.startsWithMatchCount());
    }
}
