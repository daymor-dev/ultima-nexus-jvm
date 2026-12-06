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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The table of {@code Idempotency-Key} requests that are running right now, shared by the servlet and the reactive
 * filters.
 *
 * <p>
 * A repeat of a key whose first request has not finished has no stored response to replay yet. Letting it run would
 * apply the write twice, so the filters ask this table first: the first request {@linkplain #acquire acquires} the
 * key, a concurrent request with the same key is told it is a {@linkplain Outcome#DUPLICATE duplicate} and is
 * answered {@code 409 Conflict}, as the IETF {@code Idempotency-Key} draft asks of a retry that arrives while the
 * original is still processed. The first request {@linkplain #release releases} the key when it ends, whatever the
 * outcome.
 * </p>
 *
 * <p>
 * The table is bounded twice. An entry older than the timeout counts as absent, so a request that never reached
 * {@code release} (a crashed thread, a dropped connection) cannot block its key for ever. At most {@code maxEntries}
 * keys are held; when the table is full of live entries a new key is {@linkplain Outcome#SATURATED refused} rather
 * than run unguarded. The table lives in one JVM: behind several instances a shared store narrows the window to the
 * instance, not to the cluster.
 * </p>
 *
 * {@snippet :
 *
 * InFlightKeys inFlight = new InFlightKeys(Duration.ofSeconds(30), 10_000);
 *
 * if (inFlight.acquire(storeKey) == InFlightKeys.Outcome.ACQUIRED) {
 *
 *     try {
 *
 *         // run the request
 *     } finally {
 *
 *         inFlight.release(storeKey);
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class InFlightKeys {

    /** The default time after which a running request no longer holds its key: 30 seconds. */
    public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(30);

    /** The default bound on the keys held at once. */
    public static final int DEFAULT_MAX_ENTRIES = 10_000;

    /**
     * The problem {@code code} of the {@code 409} that refuses a duplicate of a key whose first request still runs; a
     * client retries the same key after {@code Retry-After}.
     */
    public static final String IN_FLIGHT_CODE = "idempotency_in_flight";

    /** The problem {@code code} of the {@code 503} that refuses a new key while too many are running. */
    public static final String SATURATED_CODE = "idempotency_capacity_exceeded";

    /** The problem {@code code} of the {@code 422} that refuses a key reused with a different request body. */
    public static final String KEY_REUSED_CODE = "idempotency_key_reused";

    /** The smallest sensible bound. */
    private static final int MIN_ENTRIES = 1;

    /** The time the entries expire after. */
    private final Duration timeout;

    /** The most keys held at once. */
    private final int maxEntries;

    /** The clock the entries are timed with. */
    private final Clock clock;

    /** The running requests: store key to the instant (epoch milliseconds) its hold expires. */
    private final Map<String, Long> running = new ConcurrentHashMap<>();

    /**
     * Creates a table with the system clock.
     *
     * @param timeout    how long a running request holds its key before the hold lapses.
     * @param maxEntries the most keys held at once.
     */
    public InFlightKeys(final Duration timeout, final int maxEntries) {

        this(timeout, maxEntries, Clock.systemUTC());
    }

    /**
     * Creates a table with the given clock.
     *
     * @param timeout    how long a running request holds its key before the hold lapses.
     * @param maxEntries the most keys held at once.
     * @param clock      the clock the holds are timed with.
     */
    public InFlightKeys(final Duration timeout, final int maxEntries, final Clock clock) {

        this.timeout = Objects.requireNonNull(timeout, "timeout");
        this.clock = Objects.requireNonNull(clock, "clock");

        if (timeout.isNegative() || timeout.isZero()) {

            throw new IllegalArgumentException("timeout must be positive");
        }

        if (maxEntries < MIN_ENTRIES) {

            throw new IllegalArgumentException("maxEntries must be at least " + MIN_ENTRIES);
        }
        this.maxEntries = maxEntries;
    }

    /**
     * Tries to take the key for the request that is about to run.
     *
     * @param  key the store key of the request: it already names the caller, the method, the path and the client
     *             key, so two callers never share one.
     * @return     whether the request may run.
     */
    public Outcome acquire(final String key) {

        Objects.requireNonNull(key, "key");
        final long now = clock.millis();

        if (running.size() >= maxEntries) {

            purgeExpired(now);
        }
        final Long held = running.putIfAbsent(key, now + timeout.toMillis());

        if (held == null) {

            return admitted(key);
        }
        return takeOver(key, held, now);
    }

    // The hold of a request that never released lapses: the first request to find it expired takes the key over.
    private Outcome takeOver(final String key, final long held, final long now) {

        if (held > now) {

            return Outcome.DUPLICATE;
        }

        if (running.replace(key, held, now + timeout.toMillis())) {

            return Outcome.ACQUIRED;
        }
        return acquire(key);
    }

    /**
     * Gives the key back; harmless when the key is not held.
     *
     * @param key the store key passed to {@link #acquire}.
     */
    public void release(final String key) {

        running.remove(Objects.requireNonNull(key, "key"));
    }

    /**
     * Returns how many keys are held, expired ones included until the next purge.
     *
     * @return the number of held keys.
     */
    public int size() {

        return running.size();
    }

    // The bound is checked after the insert, so concurrent requests can never push the table past it together.
    private Outcome admitted(final String key) {

        if (running.size() > maxEntries) {

            running.remove(key);
            return Outcome.SATURATED;
        }
        return Outcome.ACQUIRED;
    }

    // A full table makes room by dropping the holds that lapsed; it never drops a live one.
    private void purgeExpired(final long now) {

        running.values().removeIf(expiry -> expiry <= now);
    }

    /** What {@link #acquire} decided. */
    public enum Outcome {

        /** The request holds the key and may run. */
        ACQUIRED,

        /** Another request holds the key and is still running. */
        DUPLICATE,

        /** The table is full of live holds, so the key cannot be guarded. */
        SATURATED
    }
}
