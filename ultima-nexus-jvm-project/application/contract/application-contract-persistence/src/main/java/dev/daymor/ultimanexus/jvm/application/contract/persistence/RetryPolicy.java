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

package dev.daymor.ultimanexus.jvm.application.contract.persistence;

import java.time.Duration;
import java.util.Objects;

/**
 * Vendor-neutral description of a retry policy — the tunable values an operator
 * sets per named policy under {@code ultima-nexus.persistence.retry.<name>},
 * carried into the persistence-behavior chain without referencing any concrete
 * retry engine.
 *
 * <p>
 * A Spring binding maps this record onto the framework's native
 * {@code org.springframework.boot.retry.RetryPolicySettings} /
 * {@code org.springframework.core.retry.RetryTemplate}; a future non-Spring base
 * maps it onto its own engine. Keeping the numbers here (and out of the
 * {@code @PersistencePolicy} annotation, which only names a policy) is the
 * configuration-as-environment half of the split: the developer decides
 * <em>which</em> policy an entity uses, the operator decides <em>what</em> the
 * policy's values are per environment.
 * </p>
 *
 * {@snippet :
 * RetryPolicy aggressive = new RetryPolicy(5, Duration.ofMillis(200), 2.0, Duration.ofSeconds(2), true);
 *
 * if (aggressive.enabled()) {
 *
 *     // wrap the write call in a retry using these values
 * }
 * }
 *
 * @param  maxAttempts    the total number of attempts including the first — a
 *                        value of {@code 1} disables retry, must be at least
 *                        {@code 1}
 * @param  initialBackoff the delay before the second attempt, doubled (times
 *                        {@code multiplier}) each subsequent attempt up to
 *                        {@code maxBackoff}; must not be negative
 * @param  multiplier     the exponential-backoff multiplier applied between
 *                        attempts; must be at least {@code 1.0}
 * @param  maxBackoff     the ceiling the escalating backoff never exceeds; must
 *                        not be negative
 * @param  jitter         whether a random jitter is applied to each backoff to
 *                        avoid a retry stampede across concurrent callers
 * @author                Malcolm Rozé
 * @see                   PersistencePolicy
 * @since                 0.9.0
 */
public record RetryPolicy(
    int maxAttempts, Duration initialBackoff, double multiplier, Duration maxBackoff, boolean jitter) {

    /** The smallest permitted total attempt count — a single attempt disables retry. */
    private static final int MIN_ATTEMPTS = 1;

    /** The smallest permitted backoff multiplier — below it the backoff would shrink between attempts. */
    private static final double MIN_MULTIPLIER = 1.0;

    /** Trailing fragment shared by the range-validation messages. */
    private static final String WAS = ", was ";

    /**
     * Validates the retry values.
     *
     * @throws NullPointerException     if a duration is {@code null}
     * @throws IllegalArgumentException if the numbers are out of range
     */
    public RetryPolicy {

        Objects.requireNonNull(initialBackoff, "initialBackoff");
        Objects.requireNonNull(maxBackoff, "maxBackoff");

        if (maxAttempts < MIN_ATTEMPTS) {

            throw new IllegalArgumentException("maxAttempts must be at least " + MIN_ATTEMPTS + WAS + maxAttempts);
        }

        if (multiplier < MIN_MULTIPLIER) {

            throw new IllegalArgumentException("multiplier must be at least " + MIN_MULTIPLIER + WAS + multiplier);
        }

        if (initialBackoff.isNegative() || maxBackoff.isNegative()) {

            throw new IllegalArgumentException("backoff durations must not be negative");
        }
    }

    /**
     * Whether this policy actually retries — {@code false} when
     * {@code maxAttempts} is {@code 1}, in which case the behavior chain skips
     * the retry wrap entirely.
     *
     * @return {@code true} when more than one attempt is allowed
     */
    public boolean enabled() {

        return maxAttempts > 1;
    }

    /**
     * A single-attempt, retry-disabled policy — the neutral "no retry" default
     * a chain uses when no retry values are configured.
     *
     * @return a policy that never retries
     */
    public static RetryPolicy disabled() {

        return new RetryPolicy(1, Duration.ZERO, 1.0, Duration.ZERO, false);
    }
}
