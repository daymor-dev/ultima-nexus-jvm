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

package dev.daymor.ultimanexus.jvm.test.functional.spring.aggregate;

import java.util.List;
import java.util.Objects;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The aggregate endpoint composed with a typed filter parameter.
 *
 * <p>
 * The generator mixes this suite in only for an entity that exposes a filterable scalar to compose with, and
 * supplies it as the scenario's {@link AggregateScenario#filterQueryFragment() filter fragment}.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class CompanyFT implements FTAggregateFilterCompositionTest {
 *
 *     @Override
 *     public AggregateScenario aggregateScenario() {
 *
 *         return new AggregateScenario("status", 4L, 2L, "nameStartsWith=Acme", 3L);
 *     }
 *
 *     // ... other template methods
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTAggregateTest
 * @since  0.9.0
 */
public interface FTAggregateFilterCompositionTest extends FTAggregateTest {

    @Test
    @DisplayName("GET /aggregate composes the typed filter so the buckets sum to the filtered total")
    default void shouldComposeFilterWithAggregateWhenFilterParamPresent() {

        seedAggregateDataset();
        final AggregateScenario scenario = aggregateScenario();
        final String filter = Objects.requireNonNull(scenario.filterQueryFragment(), "filterQueryFragment");
        requestClient().get()
            .uri(AggregateQueries.uri(this,
                QUERY_SCALAR_COUNT + QUERY_GROUP_BY + scenario.groupByField() + "&" + filter))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_BUCKET_COUNTS)
            .value((List<Integer> counts) -> Assertions.assertThat(AggregateQueries.sumOf(counts))
                .isEqualTo(scenario.filteredTotalCount()));
    }
}
