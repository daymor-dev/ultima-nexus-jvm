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

import java.util.Objects;

/**
 * A resolved persistence policy — the merged, ready-to-apply set of behaviors
 * for one output port, named so an operator can tune its values per environment
 * and a developer can select it per entity with {@code @PersistencePolicy}.
 *
 * <p>
 * The framework resolves a policy by merging the entity's {@code @PersistencePolicy}
 * selection (the developer's "this entity uses the {@code aggressive} retry
 * policy and reads from the replica") with the operator's
 * {@code ultima-nexus.persistence.*} values (the "{@code aggressive} means five
 * attempts in prod, two in dev"). The resolved policy names which behaviors wrap
 * the port: a {@link #retry() retry} policy (possibly
 * {@link RetryPolicy#disabled() disabled}), whether reads route to a
 * {@link #readReplica() replica}, and whether {@link #portMetrics() port-boundary
 * metrics} are recorded.
 * </p>
 *
 * {@snippet :
 *
 * PersistencePolicy policy = new PersistencePolicy("aggressive",
 *     new RetryPolicy(5, Duration.ofMillis(200), 2.0, Duration.ofSeconds(2), true), true, true);
 *
 * boolean anyBehaviorApplies = policy.hasAnyBehavior();
 * }
 *
 * @param  name        the policy name (the key under {@code ultima-nexus.persistence.*}
 *                     and the value of {@code @PersistencePolicy.retry()}); never
 *                     blank
 * @param  retry       the resolved retry values, or {@link RetryPolicy#disabled()}
 *                     when this policy does not retry
 * @param  readReplica whether side-effect-free reads route to a read replica
 * @param  portMetrics whether port-boundary latency / outcome metrics are recorded
 *                     distinctly from the service-level metrics
 * @author             Malcolm Rozé
 * @see                PersistenceBehavior
 * @see                RetryPolicy
 * @since              0.9.0
 */
public record PersistencePolicy(String name, RetryPolicy retry, boolean readReplica, boolean portMetrics) {

    /**
     * The reserved name of the fallback policy applied to every wrapped port
     * that names no explicit policy.
     */
    public static final String DEFAULT_NAME = "default";

    /**
     * Validates the policy.
     *
     * @throws NullPointerException     if {@code name} or {@code retry} is
     *                                  {@code null}
     * @throws IllegalArgumentException if {@code name} is blank
     */
    public PersistencePolicy {

        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(retry, "retry");

        if (name.isBlank()) {

            throw new IllegalArgumentException("policy name must not be blank");
        }
    }

    /**
     * Whether any behavior actually wraps the port under this policy — when
     * {@code false} the framework leaves the raw port bean untouched (no proxy).
     *
     * @return {@code true} when retry, replica routing, or port metrics apply
     */
    public boolean hasAnyBehavior() {

        return retry.enabled() || readReplica || portMetrics;
    }

    /**
     * The neutral no-op default: the {@value #DEFAULT_NAME} policy with retry
     * disabled, no replica routing, and no port metrics.
     *
     * @return an inert default policy
     */
    public static PersistencePolicy inert() {

        return new PersistencePolicy(DEFAULT_NAME, RetryPolicy.disabled(), false, false);
    }
}
