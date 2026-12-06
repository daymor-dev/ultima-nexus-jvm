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

package dev.daymor.ultimanexus.jvm.application.contract.cache;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Vendor-neutral application-layer SPI that enumerates the
 * {@link CacheStatistics} snapshot for every region a cache backend
 * currently knows about.
 *
 * <p>
 * Implementations exist per backend module — the Caffeine,
 * Redis and Hybrid auto-configs each register their own provider
 * bean. The framework's {@code /actuator/cachestats} endpoint
 * aggregates every {@link CacheStatisticsProvider} bean on the
 * context to produce a single response body. When multiple
 * providers report the same region (e.g. the hybrid backend's
 * near + far tiers), the actuator simply lists every
 * {@code (backend, region)} pair so an operator can see the per-tier
 * breakdown without losing detail.
 * </p>
 *
 * <p>
 * The SPI lives in {@code application-contract-cache} so a
 * non-Spring runtime (a future {@code processor-java-micronaut}
 * stack) can implement and expose the same shape without dragging
 * any Spring type onto the application's classpath.
 * </p>
 *
 * <p>
 * Implementations MUST be thread-safe; the actuator endpoint may
 * be invoked concurrently from multiple operator dashboards.
 * Implementations SHOULD return cheap snapshots — every method on
 * this SPI is expected to complete in microseconds; an
 * implementation that needs an expensive {@code SCAN} or
 * {@code KEYS} call (Redis) MUST short-circuit to
 * {@link CacheStatistics#empty()} rather than block the actuator
 * thread.
 * </p>
 *
 * {@snippet :
 * CacheStatisticsProvider provider = ...; // injected
 * Set<String> regions = provider.regionNames();
 *
 * for (String region : regions) {
 *
 *     CacheStatistics stats = provider.statisticsFor(region).orElse(CacheStatistics.empty());
 *     System.out.printf("%s -> hits=%d misses=%d ratio=%.2f%n", region, stats.hits(), stats.misses(),
 *         stats.hitRatio());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    CacheStatistics
 * @since  0.9.0
 */
public interface CacheStatisticsProvider {

    /**
     * Returns a stable short name identifying the backend this
     * provider speaks for — {@code "caffeine"}, {@code "redis"},
     * {@code "hybrid"}, ... — used by the actuator endpoint to
     * group regions under their backend in the response body.
     *
     * @return the backend short name, never {@code null} or blank.
     */
    String backend();

    /**
     * Returns the region names this backend currently knows about.
     *
     * <p>
     * The returned set is a snapshot — callers MUST NOT mutate it;
     * implementations MAY return an immutable view backed by their
     * provider's live region map.
     * </p>
     *
     * @return the region names, never {@code null}; possibly empty
     *         when the backend has not yet created any region.
     */
    Set<String> regionNames();

    /**
     * Returns the current {@link CacheStatistics} snapshot for the
     * given region, or empty when the backend has no such region.
     *
     * @param  region the region name as returned by
     *                {@link #regionNames()}.
     * @return        the current statistics snapshot, or empty when
     *                the region is unknown.
     */
    Optional<CacheStatistics> statisticsFor(String region);

    /**
     * Returns a snapshot of every region's statistics as a single
     * map, computed by visiting {@link #regionNames()} and pulling
     * {@link #statisticsFor(String)} for each.
     *
     * <p>
     * Default implementation provided so providers only have to
     * implement the two primitive methods above; backends with a
     * cheaper bulk-fetch path MAY override.
     * </p>
     *
     * @return a map keyed by region name, never {@code null};
     *         possibly empty.
     */
    default Map<String, CacheStatistics> snapshot() {

        return regionNames().stream()
            .map(region -> Map.entry(region, statisticsFor(region).orElseGet(CacheStatistics::empty)))
            .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
    }
}
