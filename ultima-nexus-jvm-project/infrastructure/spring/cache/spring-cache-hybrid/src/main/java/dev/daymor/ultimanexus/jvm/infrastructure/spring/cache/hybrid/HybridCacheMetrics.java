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

/**
 * Per-tier metrics recorder for the hybrid two-tier cache. Records
 * the per-region near-tier and far-tier hit / miss counts plus the
 * cross-node invalidation publish / receive counts that Spring
 * Boot's standard cache binder cannot produce — it sees only the
 * composite façade and so cannot distinguish a near-cache hit
 * (microsecond latency, no network) from a far-cache hit
 * (millisecond latency, one Redis round-trip) or attribute
 * cross-node evictions to the message bus.
 *
 * <p>
 * Default implementations are {@link #noop() no-ops}; the
 * Micrometer-backed implementation lives in the hybrid auto-config
 * module so this infrastructure module stays free of the
 * Micrometer dependency. Call sites pass the recorder
 * unconditionally; production wiring supplies the Micrometer
 * implementation when {@code micrometer-core} is on the classpath
 * and a {@code MeterRegistry} bean is present, otherwise the
 * default no-op preserves the existing zero-overhead behaviour.
 * </p>
 *
 * <p>
 * Region names are passed through verbatim from the cache layer
 * (lower-snake-cased per {@code NamingConventions}) so the
 * resulting meter tags align with the same region identifiers the
 * codegen emits into {@code @Cacheable.cacheNames} and the
 * runtime properties under {@code ultima-nexus.cache.regions.*}.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    HybridCache
 * @see    NearCacheInvalidationPublisher
 * @see    NearCacheInvalidationListener
 * @since  0.9.0
 */
public interface HybridCacheMetrics {

    /**
     * Records a near-tier hit for {@code region} — the lookup was
     * served from the local Caffeine cache without consulting the
     * far tier.
     *
     * @param region the cache region name.
     */
    void recordNearHit(String region);

    /**
     * Records a near-tier miss for {@code region} — the lookup
     * fell through to the far tier (which may itself hit or miss).
     *
     * @param region the cache region name.
     */
    void recordNearMiss(String region);

    /**
     * Records a far-tier hit for {@code region} — the lookup was
     * served from Redis after a near-tier miss. The framework
     * implicitly populates the near tier with the loaded value on
     * a far-tier hit so the next local read short-circuits.
     *
     * @param region the cache region name.
     */
    void recordFarHit(String region);

    /**
     * Records a far-tier miss for {@code region} — neither tier
     * had the entry. Spring's cache interceptor surfaces the miss
     * to the caller (or invokes the value loader supplied to
     * {@code Cache.get(key, Callable)}).
     *
     * @param region the cache region name.
     */
    void recordFarMiss(String region);

    /**
     * Records a publish of a cross-node invalidation message —
     * this JVM wrote to (or evicted from) {@code region} and
     * notified every peer to drop its local near-cache copy.
     *
     * @param region the cache region name.
     */
    void recordInvalidationPublished(String region);

    /**
     * Records receipt of a cross-node invalidation message — a
     * peer JVM wrote to {@code region} and this JVM dropped its
     * local near-cache copy in response. Self-published messages
     * are filtered out before this method is called.
     *
     * @param region the cache region name.
     */
    void recordInvalidationReceived(String region);

    /**
     * Returns the no-op implementation used when no
     * {@code MeterRegistry} is on the context. Increments are
     * dropped on the floor; field reads return zero.
     *
     * @return the shared no-op recorder.
     */
    static HybridCacheMetrics noop() {

        return NoopHybridCacheMetrics.INSTANCE;
    }
}
