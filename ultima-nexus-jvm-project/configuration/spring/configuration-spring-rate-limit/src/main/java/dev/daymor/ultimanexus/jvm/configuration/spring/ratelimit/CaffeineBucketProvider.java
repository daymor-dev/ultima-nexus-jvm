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

package dev.daymor.ultimanexus.jvm.configuration.spring.ratelimit;

import java.time.Duration;
import java.util.Objects;

import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.caffeine.Bucket4jCaffeine;
import io.github.bucket4j.distributed.ExpirationAfterWriteStrategy;
import io.github.bucket4j.distributed.proxy.ProxyManager;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.BucketProvider;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitPolicy;

/**
 * In-memory {@link BucketProvider} backed by a Bucket4j
 * {@code CaffeineProxyManager} — the default, single-instance
 * backend.
 *
 * <p>
 * Bucket state lives in a Caffeine cache bounded two ways. Entries expire
 * once enough idle time has passed for a bucket to fully refill, so inactive
 * clients are forgotten automatically; and the cache holds at most a fixed
 * number of buckets, evicting those least likely to be used again beyond
 * it. The size
 * bound is what keeps memory bounded under attack: a bucket key carries the
 * caller's address, so a flood of distinct addresses would otherwise hold one
 * bucket each for as long as their idle window lasts. Each distinct bucket
 * key gets its own token bucket, created lazily on first access. This backend
 * is correct only for a single application instance — clustered deployments
 * must switch to the Redis backend so the bucket state is shared.
 * </p>
 *
 * {@snippet :
 *
 * final BucketProvider buckets = new CaffeineBucketProvider(Duration.ofHours(1), 100_000);
 *
 * final Bucket bucket = buckets.resolveBucket("route:auth:198.51.100.7", policy);
 * }
 *
 * @author Malcolm Rozé
 * @see    BucketProvider
 * @since  0.9.0
 */
public final class CaffeineBucketProvider implements BucketProvider {

    /** The Bucket4j proxy manager holding bucket state in a Caffeine cache. */
    private final ProxyManager<String> proxyManager;

    /**
     * Creates the provider with a Caffeine cache whose entries expire
     * after the supplied idle duration (sized so a fully idle bucket
     * is evicted once it would have completely refilled) and which
     * never holds more than the supplied number of buckets.
     *
     * @param maxIdle    the maximum idle time before a bucket entry is
     *                   evicted; sized from the longest configured
     *                   window so an idle client is forgotten once its
     *                   bucket would be full again.
     * @param maxBuckets the most buckets held at once; those least
     *                   likely to be used again are evicted beyond it.
     */
    public CaffeineBucketProvider(final Duration maxIdle, final long maxBuckets) {

        Objects.requireNonNull(maxIdle, "maxIdle");
        this.proxyManager = Bucket4jCaffeine.<String>builderFor(Caffeine.newBuilder().maximumSize(maxBuckets))
            .expirationAfterWrite(ExpirationAfterWriteStrategy.basedOnTimeForRefillingBucketUpToMax(maxIdle))
            .build();
    }

    @Override
    public Bucket resolveBucket(final String bucketKey, final RateLimitPolicy policy) {

        return proxyManager.getProxy(bucketKey, () -> BucketProvider.configurationFor(policy));
    }
}
