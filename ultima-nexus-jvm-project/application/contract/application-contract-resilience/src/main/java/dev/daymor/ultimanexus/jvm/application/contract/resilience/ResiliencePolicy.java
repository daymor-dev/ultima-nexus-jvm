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

package dev.daymor.ultimanexus.jvm.application.contract.resilience;

import java.time.Duration;
import java.util.Objects;

/**
 * A resolved inbound-resilience policy — the merged, ready-to-apply set of
 * limits protecting one generated operation from being overwhelmed on the
 * request path.
 *
 * <p>
 * The framework resolves a policy by merging the entity's {@code @Resilience}
 * selection (the developer's "this operation uses the {@code strict} policy")
 * with the operator's {@code ultima-nexus.resilience.*} values (the
 * "{@code strict} means eight concurrent calls in prod, two in dev"). The
 * resolved policy names the three limits applied at the operation boundary: how
 * many calls may run at once ({@link #maxConcurrent()}), how long a caller waits
 * for a permit before the operation sheds it ({@link #acquireTimeout()}), and
 * how long a single admitted call may run before it is abandoned
 * ({@link #callTimeout()}).
 * </p>
 *
 * <p>
 * The three limits compose into the load-shedding behaviour: a burst beyond
 * {@code maxConcurrent} queues for up to {@code acquireTimeout}, and whatever
 * still cannot get a permit is shed immediately rather than piling up. Setting
 * {@code acquireTimeout} to {@link Duration#ZERO} sheds instantly (a pure
 * reject policy); leaving {@code maxConcurrent} at {@link #UNLIMITED} disables
 * the bulkhead while still allowing a call timeout.
 * </p>
 *
 * {@snippet :
 *
 * ResiliencePolicy policy = new ResiliencePolicy("strict", 8, Duration.ofMillis(50), Duration.ofSeconds(2));
 *
 * boolean anyLimitApplies = policy.hasAnyLimit();
 * }
 *
 * @param  name           the policy name (the key under
 *                        {@code ultima-nexus.resilience.policy.*} and the value
 *                        of {@code @Resilience.policy()}); never blank
 * @param  maxConcurrent  how many calls may execute concurrently, or
 *                        {@link #UNLIMITED} for no bulkhead; never {@code 0} or
 *                        negative other than {@link #UNLIMITED}
 * @param  acquireTimeout how long a caller waits for a permit before the call is
 *                        shed; {@link Duration#ZERO} sheds immediately
 * @param  callTimeout    how long one admitted call may run before it is
 *                        abandoned, or {@link Duration#ZERO} for no timeout
 * @author                Malcolm Rozé
 * @see                   ResilienceGate
 * @since                 0.9.0
 */
public record ResiliencePolicy(String name, int maxConcurrent, Duration acquireTimeout, Duration callTimeout) {

    /**
     * The reserved name of the fallback policy applied to every guarded
     * operation that names no explicit policy.
     */
    public static final String DEFAULT_NAME = "default";

    /** The {@link #maxConcurrent()} value meaning "no concurrency bound". */
    public static final int UNLIMITED = -1;

    /**
     * Validates the policy.
     *
     * @throws NullPointerException     if {@code name}, {@code acquireTimeout},
     *                                  or {@code callTimeout} is {@code null}
     * @throws IllegalArgumentException if {@code name} is blank, if
     *                                  {@code maxConcurrent} is {@code 0} or
     *                                  negative other than {@link #UNLIMITED},
     *                                  or if either duration is negative
     */
    public ResiliencePolicy {

        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(acquireTimeout, "acquireTimeout");
        Objects.requireNonNull(callTimeout, "callTimeout");

        if (name.isBlank()) {

            throw new IllegalArgumentException("policy name must not be blank");
        }

        if (maxConcurrent != UNLIMITED && maxConcurrent < 1) {

            throw new IllegalArgumentException("maxConcurrent must be positive or ResiliencePolicy.UNLIMITED");
        }

        if (acquireTimeout.isNegative() || callTimeout.isNegative()) {

            throw new IllegalArgumentException("timeouts must not be negative");
        }
    }

    /**
     * Whether a concurrency bound applies under this policy.
     *
     * @return {@code true} when calls are limited to {@link #maxConcurrent()}
     */
    public boolean bounded() {

        return maxConcurrent != UNLIMITED;
    }

    /**
     * Whether an admitted call is abandoned after {@link #callTimeout()}.
     *
     * @return {@code true} when a call timeout applies
     */
    public boolean timed() {

        return !callTimeout.isZero();
    }

    /**
     * Whether any limit actually guards the operation under this policy — when
     * {@code false} the framework leaves the operation unguarded (no proxy).
     *
     * @return {@code true} when a concurrency bound or a call timeout applies
     */
    public boolean hasAnyLimit() {

        return bounded() || timed();
    }

    /**
     * The neutral no-op default: the {@value #DEFAULT_NAME} policy with no
     * concurrency bound and no call timeout.
     *
     * @return an inert default policy
     */
    public static ResiliencePolicy inert() {

        return new ResiliencePolicy(DEFAULT_NAME, UNLIMITED, Duration.ZERO, Duration.ZERO);
    }
}
