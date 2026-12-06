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

package dev.daymor.ultimanexus.jvm.application.contract.webhook;

import java.time.Duration;
import java.util.Objects;

/**
 * How long to wait before re-attempting a failed delivery, and when to stop.
 *
 * <p>
 * The delay grows geometrically with each attempt and is capped, which is
 * the shape every reliable-webhook implementation converges on: an endpoint
 * that is briefly restarting is retried quickly, while one that has been
 * down for hours is not hammered. Capping matters as much as growing —
 * without it the delay doubles into days and an event that could still be
 * useful never arrives.
 * </p>
 *
 * <p>
 * Reaching {@code maxAttempts} dead-letters the delivery rather than
 * dropping it, so an endpoint that stays broken stops consuming capacity
 * without the events it missed being lost.
 * </p>
 *
 * {@snippet :
 *
 * WebhookRetryPolicy policy = WebhookRetryPolicy.defaultPolicy();
 *
 * Duration wait = policy.backoffFor(3); // third attempt
 *
 * boolean giveUp = policy.exhausted(3);
 * }
 *
 * @param  maxAttempts  how many attempts a delivery gets before it is
 *                      dead-lettered.
 * @param  initialDelay the wait before the second attempt.
 * @param  multiplier   how much each successive wait grows by.
 * @param  maxDelay     the longest wait between two attempts.
 * @author              Malcolm Rozé
 * @see                 WebhookDeliveryStatus#DEAD_LETTERED
 * @since               0.9.0
 */
public record WebhookRetryPolicy(int maxAttempts, Duration initialDelay, double multiplier, Duration maxDelay) {

    /** The attempt budget a delivery gets by default. */
    private static final int DEFAULT_MAX_ATTEMPTS = 6;

    /** The default wait before the second attempt. */
    private static final Duration DEFAULT_INITIAL_DELAY = Duration.ofSeconds(30);

    /** The default growth factor between successive waits. */
    private static final double DEFAULT_MULTIPLIER = 3.0;

    /** The default ceiling on the wait between two attempts. */
    private static final Duration DEFAULT_MAX_DELAY = Duration.ofHours(2);

    /** The smallest usable attempt budget. */
    private static final int MINIMUM_ATTEMPTS = 1;

    /** The smallest multiplier that does not shrink the delay. */
    private static final double MINIMUM_MULTIPLIER = 1.0;

    /**
     * Canonical constructor enforcing a usable schedule.
     *
     * @param maxAttempts  the attempt budget.
     * @param initialDelay the wait before the second attempt.
     * @param multiplier   the growth factor.
     * @param maxDelay     the ceiling on a wait.
     */
    public WebhookRetryPolicy {

        Objects.requireNonNull(initialDelay, "initialDelay");
        Objects.requireNonNull(maxDelay, "maxDelay");

        if (maxAttempts < MINIMUM_ATTEMPTS) {

            throw new IllegalArgumentException("maxAttempts must be at least 1");
        }

        if (multiplier < MINIMUM_MULTIPLIER) {

            throw new IllegalArgumentException("multiplier must be at least 1.0");
        }

        if (initialDelay.isNegative() || maxDelay.isNegative()) {

            throw new IllegalArgumentException("delays must not be negative");
        }
    }

    /**
     * Returns the policy applied when the application configures none.
     *
     * @return the default policy.
     */
    public static WebhookRetryPolicy defaultPolicy() {

        return new WebhookRetryPolicy(DEFAULT_MAX_ATTEMPTS, DEFAULT_INITIAL_DELAY, DEFAULT_MULTIPLIER,
            DEFAULT_MAX_DELAY);
    }

    /**
     * Returns how long to wait after a given number of failed attempts.
     *
     * @param  attempts how many attempts have already failed.
     * @return          the wait before the next attempt.
     */
    public Duration backoffFor(final int attempts) {

        if (attempts <= MINIMUM_ATTEMPTS) {

            return initialDelay;
        }
        final double scaled = initialDelay.toMillis() * Math.pow(multiplier, attempts - MINIMUM_MULTIPLIER);

        // Compared as a double before converting: a long enough backoff overflows the millisecond conversion, and the
        // resulting negative duration would make an exhausted delivery due immediately and retry in a tight loop.
        if (scaled >= maxDelay.toMillis()) {

            return maxDelay;
        }
        return Duration.ofMillis((long) scaled);
    }

    /**
     * Returns whether a delivery has used up its attempt budget.
     *
     * @param  attempts how many attempts have been made.
     * @return          {@code true} when the delivery should be
     *                  dead-lettered.
     */
    public boolean exhausted(final int attempts) {

        return attempts >= maxAttempts;
    }
}
