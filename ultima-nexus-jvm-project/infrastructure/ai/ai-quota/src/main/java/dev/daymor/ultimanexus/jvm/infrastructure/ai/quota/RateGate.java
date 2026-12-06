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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.quota;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.locks.ReentrantLock;

import org.jspecify.annotations.Nullable;

/**
 * The in-memory half of the governor for one model: the spacing between calls, the tokens of the last minute and
 * the run of consecutive 429 answers.
 *
 * <p>
 * Both are per instance by nature (a second instance has its own pace), so they live in memory; the daily count
 * and any block, which must be shared, live in the database.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class RateGate {

    /** The length of the token window, in seconds. */
    private static final long WINDOW_SECONDS = 60L;

    /** Guards the fields; a lock rather than {@code synchronized} so waiting never pins a virtual thread. */
    private final ReentrantLock lock = new ReentrantLock();

    /** The earliest instant the next call may start. */
    private Instant nextSlot = Instant.MIN;

    /** How many 429 answers came in a row since the last success. */
    private int consecutiveRateLimits;

    /** The tokens counted in the last minute. */
    private final Deque<TokenUse> tokenUses = new ArrayDeque<>();

    /**
     * Claims the next call slot.
     *
     * @param  now      The current instant.
     * @param  interval The spacing between two calls.
     * @param  maxWait  The longest a call may be delayed.
     * @return          The claim: the delay when granted, or the instant the next slot opens when refused.
     */
    Claim claim(final Instant now, final Duration interval, final Duration maxWait) {

        lock.lock();

        try {

            Instant start = now;

            if (nextSlot.isAfter(now)) {

                start = nextSlot;
            }

            final Duration delay = Duration.between(now, start);

            if (delay.compareTo(maxWait) > 0) {

                return new Claim(null, start);
            }

            nextSlot = start.plus(interval);

            return new Claim(delay, start);
        } finally {

            lock.unlock();
        }
    }

    /**
     * Counts tokens against the minute window, refusing when they would not fit.
     *
     * @param  now    The current instant.
     * @param  tokens The tokens the call is expected to use.
     * @param  cap    The tokens a minute allows.
     * @return        Whether the tokens fit and are now counted.
     */
    boolean reserveTokens(final Instant now, final long tokens, final long cap) {

        lock.lock();

        try {

            final Instant windowStart = now.minusSeconds(WINDOW_SECONDS);

            while (!tokenUses.isEmpty() && !tokenUses.peekFirst().at().isAfter(windowStart)) {

                tokenUses.removeFirst();
            }

            long used = 0;

            for (final TokenUse use: tokenUses) {

                used += use.tokens();
            }

            if (used + tokens > cap) {

                return false;
            }

            tokenUses.addLast(new TokenUse(now, tokens));

            return true;
        } finally {

            lock.unlock();
        }
    }

    /**
     * Counts tokens the provider reported beyond the estimate, without any cap check: the call already happened.
     *
     * @param now    The current instant.
     * @param tokens The extra tokens.
     */
    void addTokens(final Instant now, final long tokens) {

        lock.lock();

        try {

            tokenUses.addLast(new TokenUse(now, tokens));
        } finally {

            lock.unlock();
        }
    }

    /**
     * Counts one more consecutive 429.
     *
     * @return The length of the run, this answer included.
     */
    int rateLimited() {

        lock.lock();

        try {

            consecutiveRateLimits++;

            return consecutiveRateLimits;
        } finally {

            lock.unlock();
        }
    }

    /** Ends a run of 429 answers. */
    void succeeded() {

        lock.lock();

        try {

            consecutiveRateLimits = 0;
        } finally {

            lock.unlock();
        }
    }

    /**
     * One count of tokens at an instant.
     *
     * @param at     When the tokens were counted.
     * @param tokens How many.
     */
    private record TokenUse(Instant at, long tokens) {}

    /**
     * The outcome of claiming a slot.
     *
     * @param delay   How long to wait first, or {@code null} when the slot is too far away.
     * @param opensAt When the slot opens.
     */
    record Claim(@Nullable Duration delay, Instant opensAt) {

        boolean granted() {

            return delay != null;
        }
    }
}
