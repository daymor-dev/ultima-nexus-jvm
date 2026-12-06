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

import java.util.Objects;
import java.util.concurrent.Callable;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;
import org.springframework.cache.Cache;

/**
 * Per-region two-tier Spring {@link Cache} composing a Caffeine
 * near-cache and a Redis far-cache.
 *
 * <p>
 * Read semantics:
 * </p>
 * <ol>
 * <li>Consult near. On hit, return.</li>
 * <li>Consult far. On hit, populate near with the loaded value
 * and return.</li>
 * <li>On miss, return {@code null} (or invoke the value loader
 * supplied to {@link #get(Object, Callable)}).</li>
 * </ol>
 *
 * <p>
 * Write semantics:
 * </p>
 * <ol>
 * <li>Write through to far first (so far is the source of truth
 * even on partial-failure scenarios).</li>
 * <li>Evict the local near entry (the next local read pulls the
 * fresh value back from far).</li>
 * <li>Publish an invalidation message so every other JVM evicts
 * its local near entry for this key.</li>
 * </ol>
 *
 * <p>
 * The {@code clear()} operation evicts every entry in both tiers
 * and publishes a region-wide invalidation message.
 * </p>
 *
 * <p>
 * Spring's {@link Cache#evictIfPresent(Object)} and
 * {@link Cache#invalidate()} optimistic-return paths are
 * propagated as straight {@code evict}/{@code clear} delegations
 * — the publisher fires regardless because remote JVMs cannot
 * observe whether the local near had the entry.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    TwoTierCacheManager
 * @see    NearCacheInvalidationPublisher
 * @since  0.9.0
 */
public final class HybridCache implements Cache {

    /** The cache region name (e.g. {@code "company"}). */
    private final String name;

    /** Local near-cache (Caffeine-backed Spring Cache). */
    private final Cache near;

    /** Distributed far-cache (Redis-backed Spring Cache). */
    private final Cache far;

    /** Publisher firing cross-node near-invalidation messages on every write. */
    private final NearCacheInvalidationPublisher publisher;

    /** Per-tier hit / miss recorder; defaults to a no-op when no {@code MeterRegistry} is on the context. */
    private final HybridCacheMetrics metrics;

    /**
     * Creates a hybrid cache for a single region with no-op
     * metrics. Equivalent to
     * {@link #HybridCache(String, Cache, Cache,
     * NearCacheInvalidationPublisher, HybridCacheMetrics)} with
     * {@link HybridCacheMetrics#noop()}; kept so existing
     * callers (and tests) that do not need the per-tier
     * Micrometer counters continue to compile unchanged.
     *
     * @param name      the cache region name.
     * @param near      the local near-cache.
     * @param far       the distributed far-cache.
     * @param publisher the cross-node invalidation publisher.
     */
    public HybridCache(
        final String name, final Cache near, final Cache far, final NearCacheInvalidationPublisher publisher) {

        this(name, near, far, publisher, HybridCacheMetrics.noop());
    }

    /**
     * Creates a hybrid cache for a single region with a per-tier
     * metrics recorder.
     *
     * @param name      the cache region name.
     * @param near      the local near-cache.
     * @param far       the distributed far-cache.
     * @param publisher the cross-node invalidation publisher.
     * @param metrics   the per-tier metrics recorder; pass
     *                  {@link HybridCacheMetrics#noop()} to opt
     *                  out of Micrometer reporting.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "Spring Cache beans are intentionally shared singletons")
    public HybridCache(
        final String name, final Cache near, final Cache far, final NearCacheInvalidationPublisher publisher,
        final HybridCacheMetrics metrics) {

        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(near, "near");
        Objects.requireNonNull(far, "far");
        Objects.requireNonNull(publisher, "publisher");
        Objects.requireNonNull(metrics, "metrics");
        this.name = name;
        this.near = near;
        this.far = far;
        this.publisher = publisher;
        this.metrics = metrics;
    }

    @Override
    public String getName() {

        return name;
    }

    @Override
    public Object getNativeCache() {

        return this;
    }

    @Override
    @Nullable
    public ValueWrapper get(final Object key) {

        final ValueWrapper nearHit = near.get(key);

        if (nearHit != null) {

            metrics.recordNearHit(name);
            return nearHit;
        }
        metrics.recordNearMiss(name);
        final ValueWrapper farHit = far.get(key);

        if (farHit != null) {

            metrics.recordFarHit(name);
            near.put(key, farHit.get());
        } else {

            metrics.recordFarMiss(name);
        }
        return farHit;
    }

    @Override
    @Nullable
    public <T> T get(final Object key, @Nullable final Class<T> type) {

        final ValueWrapper wrapper = get(key);

        if (wrapper == null) {

            return null;
        }
        final Object value = wrapper.get();

        if (value == null) {

            return null;
        }

        if (type != null && !type.isInstance(value)) {

            throw new IllegalStateException("Cached value is not of required type [" + type.getName() + "]: " + value);
        }
        @SuppressWarnings("unchecked")
        final T typed = (T) value;
        return typed;
    }

    @Override
    @Nullable
    @SuppressWarnings({
        "PMD.AvoidCatchingGenericException", "checkstyle:IllegalCatch"
    })
    public <T> T get(final Object key, final Callable<T> valueLoader) {

        final ValueWrapper wrapper = get(key);

        if (wrapper != null) {

            @SuppressWarnings("unchecked")
            final T cached = (T) wrapper.get();
            return cached;
        }

        try {

            final T loaded = valueLoader.call();
            put(key, loaded);
            return loaded;
        } catch (final Exception ex) {

            throw new ValueRetrievalException(key, valueLoader, ex);
        }
    }

    @Override
    public void put(final Object key, @Nullable final Object value) {

        far.put(key, value);
        near.evict(key);
        publisher.publish(name, key.toString());
    }

    @Override
    public void evict(final Object key) {

        far.evict(key);
        near.evict(key);
        publisher.publish(name, key.toString());
    }

    @Override
    public void clear() {

        far.clear();
        near.clear();
        publisher.publish(name, null);
    }
}
