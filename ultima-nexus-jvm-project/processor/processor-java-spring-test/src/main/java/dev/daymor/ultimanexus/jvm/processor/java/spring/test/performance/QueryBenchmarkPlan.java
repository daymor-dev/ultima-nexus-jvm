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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.performance;

import org.jspecify.annotations.Nullable;

/**
 * The resolved query-benchmark plan for a queryable entity: the concrete request
 * strings the generated performance benchmark exercises against the running
 * application's read endpoints.
 *
 * <p>
 * Each field is {@code null} when the corresponding surface is absent, so the
 * generated benchmark overrides only the hooks the entity actually supports. When
 * every field is {@code null} the entity has no benchmarkable query surface and the
 * emitter adds no query overrides.
 * </p>
 *
 * @param  filteredFindAllQuery the query string for the filtered, paginated
 *                              find-all benchmark (for example
 *                              {@code ?nameStartsWith=Bench&page=1&size=20}), or
 *                              {@code null}
 * @param  aggregateQuery       the sub-path plus query string for the
 *                              grouped-aggregate benchmark (for example
 *                              {@code /aggregate?aggregate=count()&groupBy=status}),
 *                              or {@code null}
 * @param  filteredCountQuery   the sub-path plus query string for the
 *                              filtered-count benchmark (for example
 *                              {@code /count?nameStartsWith=Bench}), or {@code null}
 * @param  seedField            the plain {@code String} field the seed rows vary so
 *                              the filter and count benchmarks match, or
 *                              {@code null} when no filter benchmark applies
 * @param  seedPrefix           the value prefix the seeded rows carry on
 *                              {@link #seedField()} — the prefix the filter query
 *                              matches
 * @author                      Malcolm Rozé
 * @see                         QueryBenchmarkPlanResolver
 * @since                       0.9.0
 */
public record QueryBenchmarkPlan(
    @Nullable String filteredFindAllQuery, @Nullable String aggregateQuery, @Nullable String filteredCountQuery,
    @Nullable String seedField, String seedPrefix) {

    /**
     * Returns whether any query benchmark applies.
     *
     * @return {@code true} when at least one query string is present
     */
    public boolean hasAny() {

        return filteredFindAllQuery != null || aggregateQuery != null || filteredCountQuery != null;
    }
}
