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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Per-operation Spring L3 cache toggles, nested inside
 * {@link Cached}.
 *
 * <p>
 * The default ({@link CacheTier#ON} on every operation) caches
 * every read endpoint of the entity's generated service and
 * evicts the right cache regions on every write. Set any
 * operation to {@link CacheTier#OFF} to suppress the
 * corresponding {@code @Cacheable} emission while keeping every
 * other operation cached and keeping the JPA L2 tier (controlled
 * by {@link Cached#jpa()}) unchanged.
 * </p>
 *
 * <p>
 * The typical use case is an entity with hot reads but frequent
 * writes where {@code findAll} would have its region-wide
 * eviction thrash the cache: opt {@code findAll} out, keep
 * {@code findById} in. Setting every operation to {@code OFF}
 * is equivalent to {@link Cached#service()} {@code = OFF} (and
 * the framework normalises both shapes at resolution time).
 * </p>
 *
 * <p>
 * The toggles only affect operations the generated service
 * actually exposes. Setting {@link #aggregate()} {@code = OFF}
 * on an entity that does not declare
 * {@code @Queryable(aggregateEnabled = true)} is a no-op (no
 * diagnostic, no emitted annotation).
 * </p>
 *
 * {@snippet :
 * // Cache findById and existsById; bypass findAll because the
 * // entity is updated faster than the cache would help.
 * @GenerateStack
 * @Cached(operations = @CacheOperations(findAll = CacheTier.OFF))
 * public record HotEntity(@Nullable UUID id, String body) {}
 *
 * // Cache reads but not the aggregate endpoint (which the user
 * // narrows further with @Queryable per-aggregator opt-ins).
 * @GenerateStack
 * @Queryable(aggregateEnabled = true)
 * @Cached(operations = @CacheOperations(aggregate = CacheTier.OFF))
 * public record Order(@Nullable UUID id, BigDecimal total) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    Cached#operations()
 * @see    CacheTier
 * @since  0.9.0
 */
@Target({})
@Retention(RetentionPolicy.CLASS)
public @interface CacheOperations {

    /**
     * Whether the generated service's {@code findById} method
     * carries {@code @Cacheable} for the by-id cache region.
     *
     * @return the toggle, defaulting to {@link CacheTier#ON}
     */
    CacheTier findById() default CacheTier.ON;

    /**
     * Whether the generated service's no-arg {@code findAll()}
     * method carries {@code @Cacheable} for the bounded-list
     * region ({@code <entity>-all}).
     *
     * <p>
     * Only the no-arg shape — which returns at most
     * {@code ListReadable.DEFAULT_PAGE_CAP} rows — is cached. The
     * parameter-bound {@code findAll(query)} shape (with explicit
     * page, sort, and filter) is intentionally never cached: its
     * key cardinality would thrash the cache.
     * </p>
     *
     * <p>
     * Region-wide eviction on every write keeps the cache
     * consistent; for entities with frequent writes the cost may
     * exceed the read-side win. Opt out by setting this to
     * {@link CacheTier#OFF}.
     * </p>
     *
     * @return the toggle, defaulting to {@link CacheTier#ON}
     */
    CacheTier findAll() default CacheTier.ON;

    /**
     * Whether the generated service's {@code existsById} method
     * carries {@code @Cacheable} for the by-id cache region.
     *
     * <p>
     * Cached existence checks share the by-id region with
     * {@link #findById()} so a cached {@code findById} hit also
     * satisfies an {@code existsById} request without an extra
     * round trip.
     * </p>
     *
     * @return the toggle, defaulting to {@link CacheTier#ON}
     */
    CacheTier existsById() default CacheTier.ON;

    /**
     * Whether the generated service's aggregate endpoints (when
     * {@code @Queryable(aggregateEnabled = true)} is set) carry
     * {@code @Cacheable} for their per-aggregator cache region.
     *
     * <p>
     * Aggregates re-evaluate over the entire entity collection;
     * caching them is only safe when writes are rare. The default
     * trusts the surrounding write cadence to keep the cache
     * fresh through region-wide eviction.
     * </p>
     *
     * @return the toggle, defaulting to {@link CacheTier#ON}
     */
    CacheTier aggregate() default CacheTier.ON;

    /**
     * Whether the generated service's no-arg {@code count()}
     * method carries {@code @Cacheable} for the count cache region
     * ({@code <entity>-count}).
     *
     * <p>
     * Only the no-arg shape is cached. The parameter-bound
     * {@code countFiltered(filter)} shape is intentionally never
     * cached: each unique filter produces a unique cache key, and
     * caching them would balloon the eviction graph with no
     * payoff.
     * </p>
     *
     * @return the toggle, defaulting to {@link CacheTier#ON}
     */
    CacheTier count() default CacheTier.ON;
}
