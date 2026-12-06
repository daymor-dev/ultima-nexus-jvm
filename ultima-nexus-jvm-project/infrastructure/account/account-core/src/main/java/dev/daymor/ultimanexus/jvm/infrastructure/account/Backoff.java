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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.time.Duration;
import java.util.Objects;

/**
 * The lock applied after repeated failed password checks: a few free attempts, then a lock that starts short and
 * doubles with every further failure up to a cap.
 *
 * <p>
 * It is never permanent: a permanent lock lets anyone lock any account out. It counts per account, not per address,
 * so a guesser cannot spread attempts to get around it.
 * </p>
 *
 * {@snippet :
 *
 * Duration lock = Backoff.defaults().lockAfter(5);
 * }
 *
 * @param  freeAttempts failures tolerated before any lock.
 * @param  base         the first lock's duration, doubled for each failure beyond the free ones.
 * @param  cap          the longest lock applied.
 * @author              Malcolm Rozé
 * @since               0.9.0
 */
public record Backoff(int freeAttempts, Duration base, Duration cap) {

    /** Failures tolerated by default before any lock. */
    private static final int DEFAULT_FREE_ATTEMPTS = 3;

    /** The most doublings computed, so the multiplier cannot overflow. */
    private static final int MAX_DOUBLINGS = 20;

    /** The cap by default, in minutes. */
    private static final long DEFAULT_CAP_MINUTES = 15;

    /**
     * Canonical constructor enforcing a sane schedule.
     *
     * @param freeAttempts failures tolerated before any lock.
     * @param base         the first lock's duration.
     * @param cap          the longest lock applied.
     */
    public Backoff {

        Objects.requireNonNull(base, "base");
        Objects.requireNonNull(cap, "cap");

        if (freeAttempts < 0) {

            throw new IllegalArgumentException("The free attempts cannot be negative.");
        }

        if (base.isZero() || base.isNegative()) {

            throw new IllegalArgumentException("The first lock must last longer than zero.");
        }

        if (cap.compareTo(base) < 0) {

            throw new IllegalArgumentException("The longest lock cannot be shorter than the first.");
        }
    }

    /**
     * The schedule the module applies unless configured otherwise: three free attempts, a one second lock that
     * doubles, capped at fifteen minutes.
     *
     * {@snippet :
     *
     * Backoff backoff = Backoff.defaults();
     * }
     *
     * @return the default schedule.
     */
    public static Backoff defaults() {

        return new Backoff(DEFAULT_FREE_ATTEMPTS, Duration.ofSeconds(1), Duration.ofMinutes(DEFAULT_CAP_MINUTES));
    }

    /**
     * How long to lock after a number of consecutive failures.
     *
     * {@snippet :
     *
     * Duration lock = backoff.lockAfter(failures);
     * }
     *
     * @param  failures the consecutive failures, counting the one just recorded.
     * @return          the lock, or {@link Duration#ZERO} while the failures are within the free attempts.
     */
    public Duration lockAfter(final int failures) {

        if (failures <= freeAttempts) {

            return Duration.ZERO;
        }
        final int doublings = Math.min(failures - freeAttempts - 1, MAX_DOUBLINGS);
        final Duration lock = base.multipliedBy(1L << doublings);

        if (lock.compareTo(cap) > 0) {

            return cap;
        }
        return lock;
    }
}
