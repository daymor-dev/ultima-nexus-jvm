/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.application.contract.job;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * How long a failed job waits before its next attempt, and when it is given
 * up.
 *
 * <p>
 * The wait grows geometrically with each failed attempt and is capped: a job
 * failing because a dependency is briefly restarting is retried quickly,
 * while one failing for an hour is not hammered, and the cap keeps the wait
 * from doubling into days. Reaching {@code maxAttempts} gives the job up —
 * it is kept as {@link JobState#FAILED} with its last error, not dropped.
 * </p>
 *
 * {@snippet :
 *
 * JobRetryPolicy policy = new JobRetryPolicy(5, Duration.ofSeconds(30), 2.0, Duration.ofHours(1));
 *
 * Optional<Instant> next = policy.nextAttemptAt(2, failure, Instant.now());
 * }
 *
 * @param  maxAttempts  how many attempts a job gets in all.
 * @param  initialDelay the wait after the first failed attempt.
 * @param  multiplier   how much each successive wait grows by.
 * @param  maxDelay     the longest wait between two attempts.
 * @author              Malcolm Rozé
 * @see                 JobDefinition#retryPolicy()
 * @since               0.9.0
 */
public record JobRetryPolicy(int maxAttempts, Duration initialDelay, double multiplier, Duration maxDelay) {

    /** The attempt budget a job gets by default. */
    private static final int DEFAULT_MAX_ATTEMPTS = 5;

    /** The default wait after the first failed attempt. */
    private static final Duration DEFAULT_INITIAL_DELAY = Duration.ofSeconds(30);

    /** The default growth factor between successive waits. */
    private static final double DEFAULT_MULTIPLIER = 2.0;

    /** The default ceiling on the wait between two attempts. */
    private static final Duration DEFAULT_MAX_DELAY = Duration.ofHours(1);

    /** The smallest usable attempt budget. */
    private static final int MINIMUM_ATTEMPTS = 1;

    /** The smallest multiplier that does not shrink the wait. */
    private static final double MINIMUM_MULTIPLIER = 1.0;

    /**
     * Canonical constructor enforcing a usable schedule.
     *
     * @param maxAttempts  the attempt budget.
     * @param initialDelay the wait after the first failed attempt.
     * @param multiplier   the growth factor.
     * @param maxDelay     the ceiling on a wait.
     */
    public JobRetryPolicy {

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
     * Returns the policy a job kind gets when its definition names none.
     *
     * {@snippet :
     *
     * JobRetryPolicy policy = JobRetryPolicy.defaultPolicy(); // 5 attempts, 30 s doubling, capped at 1 h
     * }
     *
     * @return the default policy.
     */
    public static JobRetryPolicy defaultPolicy() {

        return new JobRetryPolicy(DEFAULT_MAX_ATTEMPTS, DEFAULT_INITIAL_DELAY, DEFAULT_MULTIPLIER, DEFAULT_MAX_DELAY);
    }

    /**
     * Returns a copy with another attempt budget.
     *
     * {@snippet :
     *
     * JobRetryPolicy three = JobRetryPolicy.defaultPolicy().withMaxAttempts(3);
     * }
     *
     * @param  attempts how many attempts a job gets in all.
     * @return          the adjusted policy.
     */
    public JobRetryPolicy withMaxAttempts(final int attempts) {

        return new JobRetryPolicy(attempts, initialDelay, multiplier, maxDelay);
    }

    /**
     * Returns how long to wait after a number of failed attempts.
     *
     * {@snippet :
     *
     * Duration wait = policy.backoffFor(3); // initialDelay * multiplier^2, capped
     * }
     *
     * @param  failedAttempts how many attempts have failed so far.
     * @return                the wait before the next attempt.
     */
    public Duration backoffFor(final int failedAttempts) {

        if (failedAttempts <= MINIMUM_ATTEMPTS) {

            return initialDelay;
        }
        final double scaled = initialDelay.toMillis() * Math.pow(multiplier, failedAttempts - MINIMUM_MULTIPLIER);

        // Compared as a double before converting: a long enough backoff overflows the millisecond conversion, and the
        // resulting negative duration would make a failing job due at once and retry it in a tight loop.
        if (scaled >= maxDelay.toMillis()) {

            return maxDelay;
        }
        return Duration.ofMillis((long) scaled);
    }

    /**
     * Returns whether a job has used up its attempts.
     *
     * {@snippet :
     *
     * boolean giveUp = policy.exhausted(job.attempts());
     * }
     *
     * @param  attempts how many attempts have been made, the current one
     *                  included.
     * @return          {@code true} when no further attempt is allowed.
     */
    public boolean exhausted(final int attempts) {

        return attempts >= maxAttempts;
    }

    /**
     * Decides when a job whose attempt just failed runs again: at the instant a
     * {@link JobRetryAtException} asked for, otherwise after the backoff.
     *
     * {@snippet :
     *
     * policy.nextAttemptAt(claim.job().attempts(), failure, now)
     *     .ifPresentOrElse(at -> store.retryLater(claim, at, reason, now), () -> store.giveUp(claim, reason, now));
     * }
     *
     * @param  attempts how many attempts have been made, the failed one
     *                  included.
     * @param  failure  what the attempt ended with.
     * @param  now      the current instant.
     * @return          when the next attempt is due, or empty when the job is
     *                  to be given up — its attempts are spent, or the failure
     *                  is not retryable.
     */
    public Optional<Instant> nextAttemptAt(final int attempts, final Throwable failure, final Instant now) {

        if (exhausted(attempts) || !JobFailures.isRetryable(failure)) {

            return Optional.empty();
        }
        return Optional.of(JobFailures.retryAt(failure).orElseGet(() -> now.plus(backoffFor(attempts))));
    }
}
