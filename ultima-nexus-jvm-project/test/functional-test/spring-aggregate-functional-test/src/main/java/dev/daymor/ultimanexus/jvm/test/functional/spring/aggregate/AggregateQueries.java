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

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Builds the aggregate request path and sums the bucket counts a response carries, shared by the aggregate
 * suites.
 *
 * @author Malcolm Rozé
 * @see    FTAggregateTest
 * @since  0.9.0
 */
final class AggregateQueries {

    private AggregateQueries() {

        // Not instantiable
    }

    /**
     * Returns the aggregate endpoint path with the query string appended.
     *
     * @param  test        the suite issuing the request
     * @param  querySuffix the query string, without the leading {@code ?}
     * @return             the request path
     */
    static String uri(final FTTestBase test, final String querySuffix) {

        return test.getBasePath() + FTAggregateTest.AGGREGATE_SUB_PATH + "?" + querySuffix;
    }

    /**
     * Sums the counts of every bucket.
     *
     * @param  counts the bucket counts
     * @return        their sum
     */
    static long sumOf(final List<Integer> counts) {

        long total = 0;

        for (final Integer count: counts) {

            total += count;
        }
        return total;
    }
}
