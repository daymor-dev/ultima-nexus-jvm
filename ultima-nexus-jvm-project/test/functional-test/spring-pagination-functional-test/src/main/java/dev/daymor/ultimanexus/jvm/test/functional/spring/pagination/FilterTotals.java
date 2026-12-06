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

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;
import dev.daymor.ultimanexus.jvm.test.functional.spring.pagination.FTFilterableFindAllTest.FilterScenario;

/**
 * Asserts the total-element count a filtered {@code findAll} reports, shared by
 * the per-operator filterable suites.
 *
 * @author Malcolm Rozé
 * @see    FTFilterableFindAllTest
 * @since  0.9.0
 */
final class FilterTotals {

    private FilterTotals() {

        // Not instantiable
    }

    /**
     * Requests the collection with the filter and {@code total=true}, and asserts the reported total.
     *
     * @param test                the suite issuing the request
     * @param scenario            the seeded dataset, naming the total's JSON path
     * @param filterQueryFragment the filter query-string fragment, without the leading {@code ?}
     * @param expectedCount       the total the filter must report
     */
    static void assertTotal(
        final FTTestBase test, final FilterScenario scenario, final String filterQueryFragment,
        final long expectedCount) {

        test.requestClient()
            .get()
            .uri(test.getBasePath() + "?" + filterQueryFragment + "&" + FTFilterableFindAllTest.QUERY_TOTAL_TRUE)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(scenario.totalJsonPath())
            .isEqualTo(expectedCount);
    }
}
