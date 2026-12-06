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
import java.util.UUID;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * Publishes near-cache invalidation messages over Redis pub/sub
 * so every other JVM running the framework's hybrid cache evicts
 * the matching key from its local Caffeine near-cache.
 *
 * <p>
 * One instance per JVM. Holds the JVM's
 * instance identifier (a UUID generated at startup) so listeners
 * can drop self-published messages without action.
 * </p>
 *
 * <p>
 * Failures publishing (e.g. Redis unreachable) are swallowed and
 * logged at WARN — the alternative is propagating an exception
 * into the cache write path, which would surface as a 500 to the
 * end user. The framework's hybrid documentation explicitly
 * states this trade-off: partition between a JVM and Redis at the
 * moment of an invalidation means other JVMs keep serving the
 * stale near value until their near TTL expires.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    InvalidationMessage
 * @see    NearCacheInvalidationListener
 * @since  0.9.0
 */
public final class NearCacheInvalidationPublisher {

    /** Redis template used to publish on the configured channel. */
    private final StringRedisTemplate redisTemplate;

    /** The pub/sub channel name. */
    private final String channel;

    /** This JVM's instance identifier — stamped on every published message. */
    private final UUID originIdentifier;

    /** Counter recorder; defaults to a no-op when no {@code MeterRegistry} is on the context. */
    private final HybridCacheMetrics metrics;

    /**
     * Creates a publisher bound to a Redis template and channel
     * with no-op metrics. Kept for callers that do not need the
     * Micrometer-backed publish counter.
     *
     * @param redisTemplate the Spring Data Redis template.
     * @param channel       the pub/sub channel name (e.g.
     *                      {@code "ultima-nexus.cache.invalidate"}).
     * @param origin        this JVM's instance identifier.
     */
    public NearCacheInvalidationPublisher(
        final StringRedisTemplate redisTemplate, final String channel, final UUID origin) {

        this(redisTemplate, channel, origin, HybridCacheMetrics.noop());
    }

    /**
     * Creates a publisher bound to a Redis template, channel, and
     * per-tier metrics recorder.
     *
     * @param redisTemplate the Spring Data Redis template.
     * @param channel       the pub/sub channel name.
     * @param origin        this JVM's instance identifier.
     * @param metrics       the per-tier metrics recorder.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "Spring Data Redis template is an intentionally shared singleton")
    public NearCacheInvalidationPublisher(
        final StringRedisTemplate redisTemplate, final String channel, final UUID origin,
        final HybridCacheMetrics metrics) {

        Objects.requireNonNull(redisTemplate, "redisTemplate");
        Objects.requireNonNull(channel, "channel");
        Objects.requireNonNull(origin, "origin");
        Objects.requireNonNull(metrics, "metrics");
        this.redisTemplate = redisTemplate;
        this.channel = channel;
        this.originIdentifier = origin;
        this.metrics = metrics;
    }

    /**
     * Publishes an invalidation for a single key.
     *
     * @param region the cache region.
     * @param key    the specific key to invalidate. A {@code null}
     *               key signals region-wide eviction.
     */
    public void publish(final String region, @Nullable final String key) {

        final InvalidationMessage message = new InvalidationMessage(originIdentifier, region, key);
        redisTemplate.convertAndSend(channel, message.encode());
        metrics.recordInvalidationPublished(region);
    }

    /**
     * Returns this publisher's JVM instance identifier — exposed
     * so the matching listener can drop self-published messages.
     *
     * @return the JVM instance identifier.
     */
    public UUID origin() {

        return originIdentifier;
    }
}
