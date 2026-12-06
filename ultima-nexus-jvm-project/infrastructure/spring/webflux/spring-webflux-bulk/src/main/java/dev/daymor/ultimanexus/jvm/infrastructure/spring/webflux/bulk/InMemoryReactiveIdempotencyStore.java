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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.bulk;

import java.time.Clock;
import java.time.Duration;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.locks.ReentrantLock;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.InFlightKeys;

/**
 * Bounded in-memory {@link ReactiveIdempotencyStore}: at most {@code maxEntries} responses, each forgotten
 * {@code ttl} after it was stored, the oldest first when the bound is reached.
 *
 * <p>
 * Every operation is a short in-memory step under a lock, so none of them blocks on I/O. The store is per
 * application instance: a retry that reaches another instance is not replayed. Register a bean of
 * {@link ReactiveIdempotencyStore} backed by a shared store for a multi-instance deployment.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveIdempotencyStore store
 *     = new InMemoryReactiveIdempotencyStore(Duration.ofMinutes(10), 10_000, Duration.ofSeconds(30));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class InMemoryReactiveIdempotencyStore implements ReactiveIdempotencyStore {

    /** The smallest sensible bound. */
    private static final long MIN_ENTRIES = 1;

    /** The remembered responses in the order they were stored, each with its expiry. */
    private final Map<String, Entry> entries = new LinkedHashMap<>();

    /** How long a response is remembered. */
    private final Duration ttl;

    /** The most responses remembered at once. */
    private final long maxEntries;

    /** The time source. */
    private final Clock clock;

    /** The claims of the requests that run right now, in this JVM. */
    private final InFlightKeys claims;

    /** Guards {@link #entries}; held only for in-memory steps, never across I/O. */
    private final ReentrantLock lock = new ReentrantLock();

    /**
     * Creates the store on the system clock.
     *
     * @param ttl          how long a response is remembered; positive.
     * @param maxEntries   the most responses remembered at once; positive.
     * @param claimTimeout how long a claim of a running request holds its key before it lapses; positive.
     */
    public InMemoryReactiveIdempotencyStore(final Duration ttl, final long maxEntries, final Duration claimTimeout) {

        this(ttl, maxEntries, claimTimeout, Clock.systemUTC());
    }

    /**
     * Creates the store on a given clock.
     *
     * @param ttl          how long a response is remembered; positive.
     * @param maxEntries   the most responses remembered at once; positive.
     * @param claimTimeout how long a claim of a running request holds its key before it lapses; positive.
     * @param clock        the time source.
     */
    public InMemoryReactiveIdempotencyStore(
        final Duration ttl, final long maxEntries, final Duration claimTimeout, final Clock clock) {

        this.ttl = Objects.requireNonNull(ttl, "ttl");
        this.clock = Objects.requireNonNull(clock, "clock");

        if (ttl.isZero() || ttl.isNegative()) {

            throw new IllegalArgumentException("ttl must be positive");
        }

        if (maxEntries < MIN_ENTRIES) {

            throw new IllegalArgumentException("maxEntries must be positive");
        }
        this.maxEntries = maxEntries;
        this.claims = new InFlightKeys(claimTimeout, (int) Math.min(maxEntries, Integer.MAX_VALUE), clock);
    }

    @Override
    public Mono<CachedReactiveResponse> lookup(final String key) {

        return Mono.fromSupplier(() -> find(key));
    }

    @Override
    public Mono<Void> store(final String key, final CachedReactiveResponse response) {

        return Mono.fromRunnable(() -> put(key, response));
    }

    @Override
    public Mono<InFlightKeys.Outcome> claim(final String key) {

        return Mono.fromSupplier(() -> claims.acquire(key));
    }

    @Override
    public Mono<Void> release(final String key) {

        return Mono.fromRunnable(() -> claims.release(key));
    }

    private @Nullable CachedReactiveResponse find(final String key) {

        lock.lock();

        try {

            return findLocked(key);
        } finally {

            lock.unlock();
        }
    }

    private @Nullable CachedReactiveResponse findLocked(final String key) {

        final Entry entry = entries.get(key);

        if (entry == null) {

            return null;
        }

        if (entry.expiresAtMillis() <= clock.millis()) {

            entries.remove(key);
            return null;
        }
        return entry.response();
    }

    private void put(final String key, final CachedReactiveResponse response) {

        lock.lock();

        try {

            putLocked(key, response);
        } finally {

            lock.unlock();
        }
    }

    private void putLocked(final String key, final CachedReactiveResponse response) {

        entries.remove(key);
        dropExpired();

        while (entries.size() >= maxEntries) {

            final Iterator<String> oldest = entries.keySet().iterator();
            oldest.next();
            oldest.remove();
        }
        entries.put(key, new Entry(response, clock.millis() + ttl.toMillis()));
    }

    private void dropExpired() {

        final long now = clock.millis();
        entries.values().removeIf(entry -> entry.expiresAtMillis() <= now);
    }

    private record Entry(CachedReactiveResponse response, long expiresAtMillis) {

    }
}
