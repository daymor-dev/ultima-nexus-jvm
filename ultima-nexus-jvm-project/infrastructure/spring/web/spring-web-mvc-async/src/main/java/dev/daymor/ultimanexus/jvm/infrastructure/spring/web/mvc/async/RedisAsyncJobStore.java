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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.async;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.redis.core.RedisTemplate;

import dev.daymor.ultimanexus.jvm.application.contract.async.AsyncJob;

/**
 * Redis-backed {@link AsyncJobStore} for clustered, multi-instance
 * deployments where the async job state must be shared across nodes so a
 * poll request load-balanced to a different node still resolves the job.
 *
 * <p>
 * Each job is keyed by its identifier prefixed with
 * {@code ultima-nexus:async-job:} and written with a native Redis
 * time-to-live, so a completed job is reclaimed automatically after the
 * caller's polling window. The supplied {@link RedisTemplate} must be
 * configured with a serializer capable of round-tripping an
 * {@link AsyncJob}.
 * </p>
 *
 * {@snippet :
 * RedisTemplate<String, AsyncJob> template = configuredTemplate();
 * AsyncJobStore store = new RedisAsyncJobStore(template, Duration.ofMinutes(30));
 *
 * store.save(AsyncJob.pending(id));
 * Optional<AsyncJob> job = store.find(id);
 * }
 *
 * @author Malcolm Rozé
 * @see    AsyncJobStore
 * @since  0.9.0
 */
public final class RedisAsyncJobStore implements AsyncJobStore {

    /** Namespace prefix applied to every stored key to avoid collisions. */
    private static final String KEY_PREFIX = "ultima-nexus:async-job:";

    /** The Redis operations template used to read and write jobs. */
    private final RedisTemplate<String, AsyncJob> redisTemplate;

    /** The native Redis time-to-live applied to every stored job. */
    private final Duration ttl;

    /**
     * Creates a Redis-backed store.
     *
     * @param redisTemplate the configured Redis operations template; its
     *                      value serializer must round-trip an
     *                      {@link AsyncJob}.
     * @param ttl           the time-to-live applied to every stored job
     *                      (must be strictly positive).
     */
    public RedisAsyncJobStore(final RedisTemplate<String, AsyncJob> redisTemplate, final Duration ttl) {

        this.redisTemplate = Objects.requireNonNull(redisTemplate, "redisTemplate");
        Objects.requireNonNull(ttl, "ttl");

        if (ttl.isZero() || ttl.isNegative()) {

            throw new IllegalArgumentException("ttl must be strictly positive");
        }
        this.ttl = ttl;
    }

    @Override
    public void save(final AsyncJob job) {

        redisTemplate.opsForValue().set(KEY_PREFIX + job.id(), job, ttl);
    }

    @Override
    public Optional<AsyncJob> find(final UUID id) {

        return Optional.ofNullable(redisTemplate.opsForValue().get(KEY_PREFIX + id));
    }
}
