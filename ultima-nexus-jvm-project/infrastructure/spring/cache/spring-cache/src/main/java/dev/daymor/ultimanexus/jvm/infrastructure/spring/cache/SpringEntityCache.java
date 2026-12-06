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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.cache;

import java.io.Serializable;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

import org.springframework.cache.Cache;

import dev.daymor.ultimanexus.jvm.application.contract.cache.CacheStatistics;
import dev.daymor.ultimanexus.jvm.application.contract.cache.EntityCache;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Thin Spring-{@link Cache} bridge implementing the framework's
 * vendor-neutral
 * {@link dev.daymor.ultimanexus.jvm.application.contract.cache.EntityCache}
 * SPI for an entity.
 *
 * <p>
 * The framework's generated services do NOT call this bridge —
 * they consume Spring's {@code @Cacheable} / {@code @CachePut} /
 * {@code @CacheEvict} annotations directly, which Spring's cache
 * interceptor binds to the application's {@code CacheManager}.
 * This class exists for code that needs explicit cache access
 * outside the interceptor flow:
 * </p>
 * <ul>
 * <li>Cache warm-up tasks (pre-load immutable reference data at
 * startup).</li>
 * <li>Manual region-wide invalidation triggered by an admin
 * endpoint or scheduled job.</li>
 * <li>Framework code (the hybrid two-tier coordinator, the
 * natural-id lookup service) that needs to read or write the cache
 * directly without an AOP-intercepted method call.</li>
 * <li>Non-Spring runtime backends (a future jOOQ /
 * Micronaut-based processor) that implement the
 * {@link EntityCache} port directly against their own cache
 * abstraction.</li>
 * </ul>
 *
 * <p>
 * Statistics are NOT exposed here — Spring's {@code Cache}
 * interface does not standardise a statistics surface and the
 * underlying provider's statistics live behind provider-specific
 * APIs (Caffeine's {@code CacheStats}, JCache's
 * {@code CacheStatisticsMXBean}, ...). Callers wanting hit/miss
 * counts SHOULD subscribe to Micrometer's
 * {@code CacheMeterBinder} bindings auto-wired by Spring Boot
 * instead. This bridge therefore returns
 * {@link CacheStatistics#empty()} from
 * {@link #statistics()} — empty stats, not a contract violation.
 * </p>
 *
 * <p>
 * Thread-safe; safe to register as a Spring bean. Spring's
 * {@code Cache} implementations are themselves thread-safe per
 * the {@code Cache} contract.
 * </p>
 *
 * {@snippet :
 *
 * Cache underlying = cacheManager.getCache("company");
 *
 * SpringEntityCache<UUID, CompanyEntity> cache = new SpringEntityCache<>("company", underlying, CompanyEntity.class);
 *
 * Optional<CompanyEntity> hit = cache.get("123e4567-e89b-12d3-a456-426614174000");
 *
 * CompanyEntity loaded = cache.getOrLoad("123e4567-...", () -> repository.findById(uuid).orElseThrow());
 * }
 *
 * @param  <I> the entity's identifier type — {@link Comparable} and
 *             {@link Serializable} like every framework identifier.
 * @param  <M> the entity domain type, must extend
 *             {@link Identifiable} with the matching identifier.
 * @author     Malcolm Rozé
 * @see        EntityCache
 * @since      0.9.0
 */
public final class SpringEntityCache<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    implements EntityCache<I, M> {

    /** Constructor-parameter name reused in {@link Objects#requireNonNull(Object, String)} messages. */
    private static final String KEY_PARAM = "key";

    /** The region name this bridge fronts. */
    private final String regionName;

    /** The underlying Spring cache. */
    private final Cache delegate;

    /** The entity class — used by {@link Cache#get(Object, Class)} for type-safe retrieval. */
    private final Class<M> entityType;

    /**
     * Creates a Spring cache bridge for the given region.
     *
     * @param regionName the region name, never {@code null} or
     *                   blank.
     * @param delegate   the underlying Spring cache, never
     *                   {@code null}.
     * @param entityType the entity class, never {@code null}.
     */
    public SpringEntityCache(final String regionName, final Cache delegate, final Class<M> entityType) {

        Objects.requireNonNull(regionName, "region");

        if (regionName.isBlank()) {

            throw new IllegalArgumentException("region must not be blank");
        }
        this.regionName = regionName;
        this.delegate = Objects.requireNonNull(delegate, "delegate");
        this.entityType = Objects.requireNonNull(entityType, "entityType");
    }

    @Override
    public String region() {

        return regionName;
    }

    @Override
    public Optional<M> get(final String key) {

        Objects.requireNonNull(key, KEY_PARAM);
        return Optional.ofNullable(delegate.get(key, entityType));
    }

    @Override
    public M getOrLoad(final String key, final Supplier<? extends M> loader) {

        Objects.requireNonNull(key, KEY_PARAM);
        Objects.requireNonNull(loader, "loader");
        return Objects.requireNonNull(delegate.get(key, loader::get), "loader produced null");
    }

    @Override
    public void put(final String key, final M value) {

        Objects.requireNonNull(key, KEY_PARAM);
        Objects.requireNonNull(value, "value");
        delegate.put(key, value);
    }

    @Override
    public void evict(final String key) {

        Objects.requireNonNull(key, KEY_PARAM);
        delegate.evict(key);
    }

    @Override
    public void evictAll() {

        delegate.clear();
    }

    @Override
    public CacheStatistics statistics() {

        return CacheStatistics.empty();
    }
}
