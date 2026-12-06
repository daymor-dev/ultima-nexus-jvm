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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.jspecify.annotations.Nullable;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;

/**
 * Spring {@link CacheManager} composing a Caffeine near-cache
 * {@code CacheManager} and a Redis far-cache {@code CacheManager}
 * into a per-region {@link HybridCache} that delegates reads
 * near-then-far and writes far-then-near (with cross-node
 * invalidation via Redis pub/sub).
 *
 * <p>
 * Caches are created lazily on first {@link #getCache(String)}
 * call, mirroring Spring Boot's {@code CaffeineCacheManager}
 * behaviour. Each call returns the same {@link HybridCache}
 * instance for that region — instances are memoised in an
 * internal {@link ConcurrentMap}.
 * </p>
 *
 * <p>
 * The supplied near and far {@code CacheManager}s are consulted
 * via their own {@code getCache(name)} so each tier preserves
 * its own per-region configuration (TTL / size for Caffeine; TTL
 * for Redis) — the hybrid layer does NOT override those.
 * </p>
 *
 * <p>
 * The publisher fires on every write to the hybrid cache; the
 * matching listener (registered separately by the auto-config
 * layer) drives the cross-node invalidation.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    HybridCache
 * @see    NearCacheInvalidationPublisher
 * @since  0.9.0
 */
public final class TwoTierCacheManager implements CacheManager {

    /** The near-cache manager (typically a {@code CaffeineCacheManager}). */
    private final CacheManager nearCacheManager;

    /** The far-cache manager (typically a {@code RedisCacheManager}). */
    private final CacheManager farCacheManager;

    /** Publisher firing cross-node near-invalidation messages on every write. */
    private final NearCacheInvalidationPublisher publisher;

    /** Per-tier hit / miss recorder threaded into each constructed {@link HybridCache}. */
    private final HybridCacheMetrics metrics;

    /** Memoised hybrid-cache instances keyed by region name. */
    private final ConcurrentMap<String, HybridCache> caches = new ConcurrentHashMap<>();

    /**
     * Creates a two-tier cache manager composing the supplied
     * near and far managers with no-op metrics. Equivalent to the
     * five-argument constructor with
     * {@link HybridCacheMetrics#noop()}.
     *
     * @param nearCacheManager the near-cache manager.
     * @param farCacheManager  the far-cache manager.
     * @param publisher        the cross-node invalidation
     *                         publisher.
     */
    public TwoTierCacheManager(
        final CacheManager nearCacheManager, final CacheManager farCacheManager,
        final NearCacheInvalidationPublisher publisher) {

        this(nearCacheManager, farCacheManager, publisher, HybridCacheMetrics.noop());
    }

    /**
     * Creates a two-tier cache manager composing the supplied
     * near and far managers with a per-tier metrics recorder
     * threaded into every {@link HybridCache} this manager
     * constructs.
     *
     * @param nearCacheManager the near-cache manager.
     * @param farCacheManager  the far-cache manager.
     * @param publisher        the cross-node invalidation
     *                         publisher.
     * @param metrics          the per-tier metrics recorder.
     */
    public TwoTierCacheManager(
        final CacheManager nearCacheManager, final CacheManager farCacheManager,
        final NearCacheInvalidationPublisher publisher, final HybridCacheMetrics metrics) {

        Objects.requireNonNull(nearCacheManager, "nearCacheManager");
        Objects.requireNonNull(farCacheManager, "farCacheManager");
        Objects.requireNonNull(publisher, "publisher");
        Objects.requireNonNull(metrics, "metrics");
        this.nearCacheManager = nearCacheManager;
        this.farCacheManager = farCacheManager;
        this.publisher = publisher;
        this.metrics = metrics;
    }

    @Override
    @Nullable
    public Cache getCache(final String name) {

        final HybridCache existing = caches.get(name);

        if (existing != null) {

            return existing;
        }
        return tryRegister(name);
    }

    @Nullable
    private HybridCache tryRegister(final String name) {

        final HybridCache built = buildHybridCache(name);

        if (built == null) {

            return null;
        }
        final HybridCache prior = caches.putIfAbsent(name, built);

        if (prior == null) {

            return built;
        }
        return prior;
    }

    @Override
    public Collection<String> getCacheNames() {

        final Set<String> merged = new LinkedHashSet<>(nearCacheManager.getCacheNames());
        merged.addAll(farCacheManager.getCacheNames());
        merged.addAll(caches.keySet());
        return Collections.unmodifiableSet(merged);
    }

    @Nullable
    private HybridCache buildHybridCache(final String name) {

        final Cache near = nearCacheManager.getCache(name);
        final Cache far = farCacheManager.getCache(name);

        if (near == null || far == null) {

            return null;
        }
        return new HybridCache(name, near, far, publisher, metrics);
    }
}
