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

import java.io.Serializable;
import java.util.Optional;
import java.util.function.Supplier;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Vendor-neutral application-layer cache port for an entity.
 *
 * <p>
 * Bridges the framework's generated services to whatever
 * concrete cache backend the deployment selects (Caffeine, Redis,
 * Hazelcast, Infinispan, JCache, …) without forcing the
 * generated code or the application layer to depend on any of
 * them. Spring-stack users will not typically see this port
 * directly — the {@code processor-java-spring-stack} generator
 * emits Spring's own {@code @Cacheable} / {@code @CacheEvict}
 * annotations on generated service methods, and the
 * {@code infrastructure-spring-cache} module owns the bridge
 * between the framework's {@link CacheRegion} naming and Spring's
 * {@code CacheManager}.
 * </p>
 *
 * <p>
 * This port exists for two consumer categories:
 * </p>
 * <ul>
 * <li><b>Non-Spring backends</b> — a future
 * {@code processor-java-jooq} or
 * {@code processor-java-micronaut} stack implements this port
 * against its native cache abstraction without dragging Spring's
 * {@code @Cacheable} interceptor into the generated code.</li>
 * <li><b>Framework runtime code</b> that needs explicit cache
 * access outside the {@code @Cacheable} interceptor flow (cache
 * warm-up tasks, region-wide manual invalidations, the
 * hybrid two-tier {@code TwoTierCacheManager}
 * implementation).</li>
 * </ul>
 *
 * <p>
 * Implementations MUST be thread-safe. Implementations MUST treat
 * a {@code null} value retrieved from the cache as a real cached
 * "no value" hit when the caller's
 * {@code dev.daymor.ultimanexus.jvm.annotation.Cached#cacheNulls()}
 * is {@code true}, and as a miss otherwise — the runtime makes
 * that determination based on the resolved {@code CachedConfig}.
 * </p>
 *
 * <p>
 * Implementations MUST honour the region's configured TTL and
 * eviction policy (set on the underlying provider at startup via
 * {@code ultima-nexus.cache.regions.<region>.ttl}). The port does
 * not expose per-write TTL overrides; per-region tuning belongs
 * on the provider configuration, not the call site.
 * </p>
 *
 * {@snippet :
 * EntityCache<UUID, Company> cache = ...; // injected
 * String key = keyGenerator.toKey(companyId);
 * Company company = cache.getOrLoad(key, () -> repository.findById(companyId).orElseThrow());
 * }
 *
 * @param  <I> the entity's identifier type — {@link Comparable} and
 *             {@link Serializable} like every framework identifier.
 * @param  <M> the entity domain type, must extend
 *             {@link Identifiable} with the matching identifier.
 * @author     Malcolm Rozé
 * @see        CacheKeyGenerator
 * @see        CacheRegion
 * @see        CacheStatistics
 * @since      0.9.0
 */
public interface EntityCache<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Returns the canonical region name this cache fronts (see
     * {@link CacheRegion}).
     *
     * @return the region name, never {@code null} or empty.
     */
    String region();

    /**
     * Returns the cached value for the key, or empty when absent.
     *
     * <p>
     * Empty also covers the explicit "cached null" case when the
     * runtime is configured to suppress null caching — callers
     * cannot distinguish "never cached" from "cached null" at this
     * boundary; that distinction lives in the runtime policy
     * controlled by {@code @Cached(cacheNulls = …)}.
     * </p>
     *
     * @param  key the cache key produced by
     *             {@link CacheKeyGenerator#toKey(Comparable)}.
     * @return     the cached value, or empty when the key is absent.
     */
    Optional<M> get(String key);

    /**
     * Returns the cached value for the key, computing it via the
     * supplied loader on a miss and caching the loaded value
     * before returning it.
     *
     * <p>
     * Implementations SHOULD provide cache-stampede protection
     * (only one concurrent loader per missing key) when the
     * underlying provider supports it — the framework's Spring
     * bridge does so via {@code @Cacheable(sync = true)}; pure
     * port implementations are free to choose their own
     * coordination strategy.
     * </p>
     *
     * @param  key    the cache key produced by
     *                {@link CacheKeyGenerator#toKey(Comparable)}.
     * @param  loader the loader to invoke on a miss.
     * @return        the cached or newly-loaded value, never
     *                {@code null}.
     */
    M getOrLoad(String key, Supplier<? extends M> loader);

    /**
     * Stores the value under the key. Replaces any prior value.
     *
     * @param key   the cache key produced by
     *              {@link CacheKeyGenerator#toKey(Comparable)}.
     * @param value the value to store, never {@code null}.
     */
    void put(String key, M value);

    /**
     * Removes the entry for the key. A no-op when the key is
     * absent.
     *
     * @param key the cache key produced by
     *            {@link CacheKeyGenerator#toKey(Comparable)}.
     */
    void evict(String key);

    /**
     * Removes every entry from the region.
     *
     * <p>
     * Region-wide eviction is the framework's choice for bulk and
     * filtered writes (covered in {@code @Cached}'s eviction
     * matrix) — per-id eviction inside a loop is O(N) round trips
     * on a distributed cache, which costs more than the eventual
     * read-side miss the wholesale evict produces.
     * </p>
     */
    void evictAll();

    /**
     * Returns the provider's current cache statistics, or
     * {@link CacheStatistics#empty()} when the provider does not
     * track them.
     *
     * @return the current statistics snapshot, never {@code null}.
     */
    CacheStatistics statistics();
}
