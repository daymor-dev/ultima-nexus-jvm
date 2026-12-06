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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;

import org.springframework.data.redis.core.RedisTemplate;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.InFlightKeys;

/**
 * Redis-backed {@link IdempotencyStore} suitable for clustered,
 * multi-instance deployments where the cached idempotent response
 * must be shared across nodes.
 *
 * <p>
 * Each entry is keyed by the client-supplied {@code Idempotency-Key}
 * prefixed with {@code ultima-nexus:idempotency:} and written with a
 * native Redis time-to-live, so expiry is handled by Redis itself —
 * {@link #lookup(String)} returns {@link Optional#empty()} once the
 * key has been evicted. The supplied {@link RedisTemplate} must be
 * configured with a serializer capable of round-tripping a
 * {@link CachedIdempotentResponse} (for example a JSON serializer).
 * </p>
 *
 * {@snippet :
 * RedisTemplate<String, CachedIdempotentResponse> template = // @replace regex = '// .*' replacement = "..."
 *     configuredTemplate();
 * IdempotencyStore store = new RedisIdempotencyStore(template, Duration.ofMinutes(10), Duration.ofSeconds(30));
 *
 * store.store("a1b2c3", new CachedIdempotentResponse(201, body, "application/json", null));
 * Optional<CachedIdempotentResponse> replay = store.lookup("a1b2c3");
 * }
 *
 * @author Malcolm Rozé
 * @see    IdempotencyStore
 * @see    CachedIdempotentResponse
 * @since  0.9.0
 */
public final class RedisIdempotencyStore implements IdempotencyStore {

    /** Namespace prefix applied to every stored key to avoid collisions. */
    private static final String KEY_PREFIX = "ultima-nexus:idempotency:";

    /** Namespace prefix of a claim, apart from the stored responses. */
    private static final String CLAIM_PREFIX = KEY_PREFIX + "claim:";

    /** The value a claim holds: Redis keeps the key, the value says nothing. */
    private static final CachedIdempotentResponse CLAIM_MARKER
        = new CachedIdempotentResponse(0, new byte[0], null, null);

    /** The Redis operations template used to read and write cached entries. */
    private final RedisTemplate<String, CachedIdempotentResponse> redisTemplate;

    /** The native Redis time-to-live applied to every stored entry. */
    private final Duration ttl;

    /** How long a claim holds its key before Redis expires it. */
    private final Duration claimTimeout;

    /**
     * Creates a Redis-backed store.
     *
     * @param redisTemplate the configured Redis operations template
     *                      (never {@code null}); its value serializer
     *                      must round-trip a
     *                      {@link CachedIdempotentResponse}.
     * @param ttl           the time-to-live applied to every stored
     *                      entry (never {@code null}; must be strictly
     *                      positive).
     * @param claimTimeout  how long a claim of a running request holds
     *                      its key before Redis expires it (never
     *                      {@code null}; must be strictly positive).
     */
    public RedisIdempotencyStore(
        final RedisTemplate<String, CachedIdempotentResponse> redisTemplate, final Duration ttl,
        final Duration claimTimeout) {

        this.redisTemplate = Objects.requireNonNull(redisTemplate, "redisTemplate");
        Objects.requireNonNull(ttl, "ttl");

        if (ttl.isZero() || ttl.isNegative()) {

            throw new IllegalArgumentException("ttl must be strictly positive");
        }
        this.ttl = ttl;
        Objects.requireNonNull(claimTimeout, "claimTimeout");

        if (claimTimeout.isZero() || claimTimeout.isNegative()) {

            throw new IllegalArgumentException("claimTimeout must be strictly positive");
        }
        this.claimTimeout = claimTimeout;
    }

    @Override
    public Optional<CachedIdempotentResponse> lookup(final String idempotencyKey) {

        return Optional.ofNullable(redisTemplate.opsForValue().get(KEY_PREFIX + idempotencyKey));
    }

    @Override
    public void store(final String idempotencyKey, final CachedIdempotentResponse response) {

        redisTemplate.opsForValue().set(KEY_PREFIX + idempotencyKey, response, ttl);
    }

    // SET key value NX PX: Redis creates the key only if it is absent and expires it on its own, in one atomic
    // command, so exactly one of several concurrent claims wins whichever instance sends it.
    @Override
    public InFlightKeys.Outcome claim(final String idempotencyKey) {

        final Boolean claimed
            = redisTemplate.opsForValue().setIfAbsent(CLAIM_PREFIX + idempotencyKey, CLAIM_MARKER, claimTimeout);

        if (claimed == null) {

            throw new IllegalStateException("Redis answered no result to the claim of an Idempotency-Key");
        }

        if (claimed) {

            return InFlightKeys.Outcome.ACQUIRED;
        }
        return InFlightKeys.Outcome.DUPLICATE;
    }

    @Override
    public void release(final String idempotencyKey) {

        redisTemplate.delete(CLAIM_PREFIX + idempotencyKey);
    }
}
