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
 * The standalone {@code GET /count} surface of the filterable suite.
 *
 * <p>
 * The generator mixes this suite in only for an entity the stack serves a count
 * for, by {@code @Queryable(count = true)} or by its operation set.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTFilterableFindAllTest
 * @since  0.9.0
 */
public interface FTFilterableCountTest extends FTFilterableFindAllTest {

    @Test
    @DisplayName("GET /count?<field>Eq=<value> matches the page total for the same filter")
    default void shouldReturnAccurateCountWhenCountEndpointInvoked() {

        seedFilterDataset();
        final FilterScenario scenario = filterScenario();
        requestClient().get()
            .uri(getBasePath() + COUNT_SUB_PATH + "?" + scenario.filterField() + EQ_SUFFIX + "=" + scenario.eqValue())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .isEqualTo(String.valueOf(scenario.eqMatchCount()));
    }

    @Test
    @DisplayName("GET /count without a filter returns the total seeded row count")
    default void shouldReturnTotalCountWhenCountEndpointInvokedWithoutFilter() {

        seedFilterDataset();
        requestClient().get()
            .uri(getBasePath() + COUNT_SUB_PATH)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .isEqualTo(String.valueOf(SEEDED_ROW_COUNT));
    }
}
