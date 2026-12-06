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
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.distributed.ExpirationAfterWriteStrategy;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import io.github.bucket4j.redis.lettuce.Bucket4jLettuce;
import io.lettuce.core.api.async.RedisAsyncCommands;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.BucketProvider;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitPolicy;

/**
 * Distributed {@link BucketProvider} backed by Bucket4j's
 * compare-and-swap Lettuce proxy manager, so bucket state is shared
 * across every application instance through Redis.
 *
 * <p>
 * Each distinct bucket key maps to a Redis entry holding the
 * serialized token-bucket state; the CAS protocol keeps concurrent
 * consumption from different instances correct without distributed
 * locks. Entries expire once enough idle time passes for the bucket
 * to refill to its maximum, so Redis does not accumulate state for
 * inactive clients. This backend is the correct choice for clustered
 * deployments where a per-instance Caffeine cache would let a client
 * exceed the global limit by spreading requests across instances.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    BucketProvider
 * @see    CaffeineBucketProvider
 * @since  0.9.0
 */
public final class RedisBucketProvider implements BucketProvider {

    /** The tokens one request spends. */
    private static final long ONE_TOKEN = 1L;

    /** The Bucket4j proxy manager backed by Redis through Lettuce. */
    private final ProxyManager<String> proxyManager;

    /**
     * Creates the provider over the supplied Lettuce async command
     * API, expiring idle bucket entries after the given duration.
     *
     * @param commands       the Lettuce async commands bound to a
     *                       {@code String}-keyed, {@code byte[]}-valued
     *                       connection.
     * @param entryKeepAfter the idle duration after which an
     *                       untouched bucket entry is evicted from
     *                       Redis (sized from the longest configured
     *                       window).
     */
    public RedisBucketProvider(final RedisAsyncCommands<String, byte[]> commands, final Duration entryKeepAfter) {

        Objects.requireNonNull(commands, "commands");
        Objects.requireNonNull(entryKeepAfter, "entryKeepAfter");
        this.proxyManager = Bucket4jLettuce.casBasedBuilder(commands)
            .expirationAfterWrite(ExpirationAfterWriteStrategy.basedOnTimeForRefillingBucketUpToMax(entryKeepAfter))
            .build();
    }

    @Override
    public Bucket resolveBucket(final String bucketKey, final RateLimitPolicy policy) {

        return proxyManager.getProxy(bucketKey, () -> BucketProvider.configurationFor(policy));
    }

    // Lettuce's compare-and-swap manager speaks Redis asynchronously, so the reactive filters wait on the
    // reply without holding an event-loop thread for the round trip.
    @Override
    public CompletionStage<ConsumptionProbe> tryConsume(final String bucketKey, final RateLimitPolicy policy) {

        return proxyManager.asAsync()
            .builder()
            .build(bucketKey, () -> CompletableFuture.completedFuture(BucketProvider.configurationFor(policy)))
            .tryConsumeAndReturnRemaining(ONE_TOKEN);
    }
}
