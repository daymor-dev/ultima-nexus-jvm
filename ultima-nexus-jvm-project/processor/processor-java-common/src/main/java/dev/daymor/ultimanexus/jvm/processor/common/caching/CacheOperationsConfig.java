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

package dev.daymor.ultimanexus.jvm.processor.common.caching;

import dev.daymor.ultimanexus.jvm.annotation.CacheTier;

/**
 * Resolved per-operation Spring L3 cache toggles read from the
 * {@code @Cached(operations = @CacheOperations(...))} sub-annotation.
 *
 * <p>
 * Each flag mirrors the corresponding
 * {@link dev.daymor.ultimanexus.jvm.annotation.CacheOperations}
 * attribute: {@code true} means the operation's
 * {@code @Cacheable} emission is enabled, {@code false} means it is
 * suppressed. The Spring service generator consults these flags
 * before emitting the operation's cache annotation; opting an
 * operation out the generated service does not declare is a no-op.
 * </p>
 *
 * <p>
 * The defaults ({@link #all()}) enable every operation; the
 * "everything off" form ({@link #none()}) is functionally
 * equivalent to {@code @Cached(service = CacheTier.OFF)} and the
 * resolver normalises both shapes.
 * </p>
 *
 * @param  findById   whether {@code findById} carries
 *                    {@code @Cacheable} for the by-id region.
 * @param  findAll    whether {@code findAll} carries
 *                    {@code @Cacheable} for the collection region.
 * @param  existsById whether {@code existsById} carries
 *                    {@code @Cacheable} sharing the by-id region.
 * @param  aggregate  whether the aggregate endpoints (when
 *                    {@code @Queryable(aggregateEnabled = true)})
 *                    carry {@code @Cacheable}.
 * @param  count      whether {@code count} / {@code countFiltered}
 *                    carry {@code @Cacheable}.
 * @author            Malcolm Rozé
 * @see               CachedConfig
 * @see               dev.daymor.ultimanexus.jvm.annotation.CacheOperations
 * @since             0.9.0
 */
public record CacheOperationsConfig(
    boolean findById, boolean findAll, boolean existsById, boolean aggregate, boolean count) {

    /** Shared "every operation cached" instance — the default. */
    private static final CacheOperationsConfig ALL = new CacheOperationsConfig(true, true, true, true, true);

    /** Shared "no operation cached" instance — equivalent to service tier OFF. */
    private static final CacheOperationsConfig NONE = new CacheOperationsConfig(false, false, false, false, false);

    /**
     * Returns the shared "every operation cached" instance — the
     * default when the {@code @CacheOperations} sub-annotation is
     * absent or left at every attribute's {@link CacheTier#ON}
     * default.
     *
     * @return the shared all-cached configuration.
     */
    public static CacheOperationsConfig all() {

        return ALL;
    }

    /**
     * Returns the shared "no operation cached" instance — produced
     * when every per-operation attribute is set to
     * {@link CacheTier#OFF}.
     *
     * @return the shared none-cached configuration.
     */
    public static CacheOperationsConfig none() {

        return NONE;
    }

    /**
     * Returns whether the configured set caches at least one
     * operation.
     *
     * @return {@code true} when any operation is cached.
     */
    public boolean any() {

        return findById || findAll || existsById || aggregate || count;
    }
}
