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

package dev.daymor.ultimanexus.jvm.configuration.spring.mvc.idempotency;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.InFlightKeys;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency.CachedIdempotentResponse;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency.IdempotencyStore;

/**
 * Caffeine-backed default
 * {@link IdempotencyStore}. Single-instance only — clustered
 * deployments should register their own
 * {@code @Bean IdempotencyStore} backed by Redis, Hazelcast, or the
 * primary database; the framework's {@code @ConditionalOnMissingBean}
 * backs off.
 *
 * <p>
 * Default TTL is 10 minutes and default capacity is 10 000 entries —
 * both can be overridden via the constructor or via the
 * {@code ultima-nexus.idempotency.ttl} /
 * {@code .max-size} runtime properties (read by
 * {@link IdempotencyAutoConfig}).
 * </p>
 *
 * @author Malcolm Rozé
 * @see    IdempotencyStore
 * @since  0.9.0
 */
public final class CaffeineIdempotencyStore implements IdempotencyStore {

    /** Default time-to-live for cached entries. */
    public static final Duration DEFAULT_TTL = Duration.ofMinutes(10);

    /** Default cache capacity. */
    public static final long DEFAULT_MAX_SIZE = 10_000L;

    /** Strictly-positive boundary for the {@code maxSize} parameter validation. */
    private static final long MIN_POSITIVE_MAX_SIZE = 1L;

    /** The backing Caffeine cache. */
    private final Cache<String, CachedIdempotentResponse> cache;

    /** The claims of the requests that run right now, in this JVM: the in-memory store is single-instance. */
    private final InFlightKeys claims;

    /**
     * Creates the store with the framework defaults
     * ({@link #DEFAULT_TTL} / {@link #DEFAULT_MAX_SIZE}).
     */
    public CaffeineIdempotencyStore() {

        this(DEFAULT_TTL, DEFAULT_MAX_SIZE, InFlightKeys.DEFAULT_TIMEOUT);
    }

    /**
     * Creates the store with explicit TTL and capacity.
     *
     * @param ttl          the time-to-live for cached entries (never
     *                     {@code null}; must be strictly positive).
     * @param maxSize      the cache capacity (must be strictly positive); it also bounds the claims held at once.
     * @param claimTimeout how long a claim of a running request holds its key before it lapses.
     */
    public CaffeineIdempotencyStore(final Duration ttl, final long maxSize, final Duration claimTimeout) {

        Objects.requireNonNull(ttl, "ttl");

        if (ttl.isZero() || ttl.isNegative()) {

            throw new IllegalArgumentException("ttl must be strictly positive");
        }

        if (maxSize < MIN_POSITIVE_MAX_SIZE) {

            throw new IllegalArgumentException("maxSize must be strictly positive");
        }
        this.cache = Caffeine.newBuilder().expireAfterWrite(ttl).maximumSize(maxSize).build();
        this.claims = new InFlightKeys(claimTimeout, (int) Math.min(maxSize, Integer.MAX_VALUE));
    }

    @Override
    public Optional<CachedIdempotentResponse> lookup(final String idempotencyKey) {

        return Optional.ofNullable(cache.getIfPresent(idempotencyKey));
    }

    @Override
    public void store(final String idempotencyKey, final CachedIdempotentResponse response) {

        cache.put(idempotencyKey, response);
    }

    @Override
    public InFlightKeys.Outcome claim(final String idempotencyKey) {

        return claims.acquire(idempotencyKey);
    }

    @Override
    public void release(final String idempotencyKey) {

        claims.release(idempotencyKey);
    }
}
