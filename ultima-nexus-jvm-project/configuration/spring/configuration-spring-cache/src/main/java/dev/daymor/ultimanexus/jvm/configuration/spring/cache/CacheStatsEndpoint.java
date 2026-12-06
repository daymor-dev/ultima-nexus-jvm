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

package dev.daymor.ultimanexus.jvm.configuration.spring.cache;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.boot.actuate.endpoint.annotation.Endpoint;
import org.springframework.boot.actuate.endpoint.annotation.ReadOperation;
import org.springframework.boot.actuate.endpoint.annotation.Selector;

import dev.daymor.ultimanexus.jvm.application.contract.cache.CacheStatistics;
import dev.daymor.ultimanexus.jvm.application.contract.cache.CacheStatisticsProvider;

/**
 * Spring Boot actuator endpoint exposing every registered
 * {@link CacheStatisticsProvider}'s point-in-time snapshot under
 * {@code /actuator/cachestats}.
 *
 * <p>
 * The endpoint walks every {@link CacheStatisticsProvider} bean on
 * the context and emits a per-backend section with the snapshot of
 * each known region. Providers covering the same region (the hybrid
 * backend's near + far + hybrid view) appear as separate sections —
 * the actuator does not de-duplicate by region so operators can see
 * the per-tier breakdown alongside the combined view.
 * </p>
 *
 * <p>
 * The {@code @Selector} variant
 * {@link #statisticsForBackend(String)} narrows the response to a
 * single backend ({@code /actuator/cachestats/{backend}}) so an
 * operator dashboard can poll a specific tier without parsing the
 * full response.
 * </p>
 *
 * <p>
 * The endpoint is read-only — there is no eviction or counter-reset
 * operation. Cache management belongs to the application's own
 * admin endpoints; this surface exists purely for observability.
 * </p>
 *
 * <p>
 * Thread-safe; provider snapshots are pulled on every call.
 * </p>
 *
 * {@snippet :
 * // GET /actuator/cachestats returns:
 * // {
 * // "backends": {
 * // "caffeine": {
 * // "company": { "hits": 42, "misses": 7, "evictions": 0, "size": 5, "hitRatio": 0.857 },
 * // "company-all": { "hits": 12, "misses": 1, "evictions": 0, "size": 1, "hitRatio": 0.923 }
 * // }
 * // }
 * // }
 * }
 *
 * @author Malcolm Rozé
 * @see    CacheStatisticsProvider
 * @since  0.9.0
 */
@Endpoint(id = "cachestats")
public final class CacheStatsEndpoint {

    /** The {@link CacheStatisticsProvider} beans visible on the context. */
    private final List<CacheStatisticsProvider> providers;

    /**
     * Creates the actuator endpoint over the supplied providers.
     *
     * @param providers the providers, never {@code null}; possibly
     *                  empty (the endpoint then returns an empty
     *                  response body).
     */
    public CacheStatsEndpoint(final List<CacheStatisticsProvider> providers) {

        Objects.requireNonNull(providers, "providers");
        this.providers = List.copyOf(providers);
    }

    /**
     * Returns the cache statistics snapshot for every registered
     * backend.
     *
     * @return a map keyed by backend name; each value is a map keyed
     *         by region name to the region's serialised statistics.
     */
    @ReadOperation
    public Map<String, Object> statistics() {

        final Map<String, Map<String, Map<String, Object>>> backends = new LinkedHashMap<>();

        for (final CacheStatisticsProvider provider: providers) {

            backends.put(provider.backend(), regionsFor(provider));
        }
        return Map.of("backends", backends);
    }

    /**
     * Returns the cache statistics snapshot for a single backend,
     * narrowing the response from
     * {@link #statistics()} to one
     * {@link CacheStatisticsProvider#backend()} name.
     *
     * @param  backend the backend short name as registered by a
     *                 {@link CacheStatisticsProvider#backend()}.
     * @return         a map keyed by region name to the region's
     *                 serialised statistics; possibly empty when no
     *                 provider matches the backend name.
     */
    @ReadOperation
    public Map<String, Map<String, Object>> statisticsForBackend(@Selector final String backend) {

        Objects.requireNonNull(backend, "backend");

        for (final CacheStatisticsProvider provider: providers) {

            if (backend.equals(provider.backend())) {

                return regionsFor(provider);
            }
        }
        return Map.of();
    }

    private static Map<String, Map<String, Object>> regionsFor(final CacheStatisticsProvider provider) {

        final Map<String, Map<String, Object>> regions = new LinkedHashMap<>();

        for (final Map.Entry<String, CacheStatistics> entry: provider.snapshot().entrySet()) {

            regions.put(entry.getKey(), serialise(entry.getValue()));
        }
        return regions;
    }

    private static Map<String, Object> serialise(final CacheStatistics stats) {

        final Map<String, Object> body = new LinkedHashMap<>();
        body.put("hits", stats.hits());
        body.put("misses", stats.misses());
        body.put("evictions", stats.evictions());
        body.put("size", stats.size());
        body.put("hitRatio", stats.hitRatio());
        return body;
    }
}
