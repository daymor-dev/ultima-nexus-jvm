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

package dev.daymor.ultimanexus.jvm.configuration.spring.cache.hybrid;

import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid.HybridCacheMetrics;

/**
 * Micrometer-backed {@link HybridCacheMetrics} that publishes
 * per-region, per-tier counters to a {@link MeterRegistry}.
 *
 * <p>
 * Six meter names are emitted; each carries a {@code region} tag
 * (the cache region name) and, on the read-path meters, a
 * {@code tier} tag distinguishing the near and far tiers:
 * </p>
 * <ul>
 * <li>{@code ultima_nexus_cache_hybrid_hits} — {@code tier=near|far}</li>
 * <li>{@code ultima_nexus_cache_hybrid_misses} — {@code tier=near|far}</li>
 * <li>{@code ultima_nexus_cache_hybrid_invalidations_published}</li>
 * <li>{@code ultima_nexus_cache_hybrid_invalidations_received}</li>
 * </ul>
 *
 * <p>
 * Per-{@code (region, tier)} {@link Counter} instances are
 * memoised in a {@link ConcurrentHashMap} so the meter lookup
 * cost is amortised — {@link MeterRegistry#counter} itself
 * traverses a non-trivial registration path on every call.
 * </p>
 *
 * <p>
 * Why per-tier counters matter: Spring Boot's standard
 * {@code CacheMetricsAutoConfiguration} sees only the composite
 * {@code @Primary} {@code TwoTierCacheManager} façade and cannot
 * distinguish a near-cache hit (microsecond local lookup) from a
 * far-cache hit (millisecond Redis round-trip). The hit ratio it
 * reports is the union — useful, but it hides the tier-split
 * that drives the deployment's actual latency profile. Splitting
 * the counters makes the near-hit-rate explicit so operators can
 * tune Caffeine size / TTL with the right signal.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    HybridCacheMetrics
 * @see    HybridCacheAutoConfig
 * @since  0.9.0
 */
public final class MicrometerHybridCacheMetrics implements HybridCacheMetrics {

    /** Meter name for both near-tier and far-tier hits, distinguished by the {@code tier} tag. */
    public static final String HITS_METER = "ultima_nexus_cache_hybrid_hits";

    /** Meter name for both near-tier and far-tier misses, distinguished by the {@code tier} tag. */
    public static final String MISSES_METER = "ultima_nexus_cache_hybrid_misses";

    /** Meter name for cross-node invalidation publishes (this JVM wrote and notified peers). */
    public static final String PUBLISHED_METER = "ultima_nexus_cache_hybrid_invalidations_published";

    /** Meter name for cross-node invalidation receipts (a peer wrote and this JVM dropped its near copy). */
    public static final String RECEIVED_METER = "ultima_nexus_cache_hybrid_invalidations_received";

    /** Tag name distinguishing the near and far tiers. */
    public static final String TIER_TAG = "tier";

    /** Tag name carrying the cache region. */
    public static final String REGION_TAG = "region";

    /** Tag value for the local near tier. */
    public static final String NEAR_TIER = "near";

    /** Tag value for the distributed far tier. */
    public static final String FAR_TIER = "far";

    /** The registry every counter is registered with. */
    private final MeterRegistry registry;

    /** Memoised counters keyed by {@code "<meter>|<tier>|<region>"} to amortise registry lookups. */
    private final ConcurrentMap<String, Counter> counters = new ConcurrentHashMap<>();

    /**
     * Creates a Micrometer-backed metrics recorder bound to
     * {@code registry}.
     *
     * @param registry the meter registry every counter is
     *                 registered with.
     */
    @SuppressFBWarnings(value = "EI_EXPOSE_REP2", justification = "Micrometer's MeterRegistry is a shared singleton")
    public MicrometerHybridCacheMetrics(final MeterRegistry registry) {

        Objects.requireNonNull(registry, "registry");
        this.registry = registry;
    }

    @Override
    public void recordNearHit(final String region) {

        counter(HITS_METER, NEAR_TIER, region).increment();
    }

    @Override
    public void recordNearMiss(final String region) {

        counter(MISSES_METER, NEAR_TIER, region).increment();
    }

    @Override
    public void recordFarHit(final String region) {

        counter(HITS_METER, FAR_TIER, region).increment();
    }

    @Override
    public void recordFarMiss(final String region) {

        counter(MISSES_METER, FAR_TIER, region).increment();
    }

    @Override
    public void recordInvalidationPublished(final String region) {

        invalidationCounter(PUBLISHED_METER, region).increment();
    }

    @Override
    public void recordInvalidationReceived(final String region) {

        invalidationCounter(RECEIVED_METER, region).increment();
    }

    private Counter counter(final String name, final String tier, final String region) {

        final String memoKey = name + '|' + tier + '|' + region;
        return counters.computeIfAbsent(memoKey,
            ignored -> Counter.builder(name).tag(TIER_TAG, tier).tag(REGION_TAG, region).register(registry));
    }

    private Counter invalidationCounter(final String name, final String region) {

        final String memoKey = name + '|' + region;
        return counters.computeIfAbsent(memoKey,
            ignored -> Counter.builder(name).tag(REGION_TAG, region).register(registry));
    }
}
