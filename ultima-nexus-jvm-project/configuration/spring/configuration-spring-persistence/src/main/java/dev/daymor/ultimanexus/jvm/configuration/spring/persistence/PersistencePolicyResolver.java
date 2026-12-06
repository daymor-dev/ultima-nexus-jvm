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

package dev.daymor.ultimanexus.jvm.configuration.spring.persistence;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistencePolicy;
import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistencePortBinding;
import dev.daymor.ultimanexus.jvm.application.contract.persistence.RetryPolicy;
import dev.daymor.ultimanexus.jvm.configuration.spring.persistence.PersistenceProperties.RetryProperties;

/**
 * Merges a per-entity {@link PersistencePortBinding} (the developer's
 * {@code @PersistencePolicy} selection) with the operator's
 * {@link PersistenceProperties} values into a ready-to-apply
 * {@link ResolvedPolicy} — the point where "which policy" meets "what the policy's
 * values are".
 *
 * <p>
 * The retry-policy name on the binding selects an entry from
 * {@code ultima-nexus.persistence.retry.<name>}; an empty name selects the
 * {@code default} entry, and a name absent from configuration degrades to
 * {@code default} with a single warning that names the missing policy — a typo
 * never fails the build or the boot. Replica routing and port metrics are opt-in
 * booleans on the binding, gated by the corresponding configuration
 * ({@code read-replica.enabled} for routing; a metrics backend on the classpath
 * for metrics).
 * </p>
 *
 * {@snippet :
 *
 * PersistencePolicyResolver resolver = new PersistencePolicyResolver(properties);
 *
 * ResolvedPolicy resolved = resolver.resolve(binding, replicaEnabled, metricsAvailable);
 * }
 *
 * @author Malcolm Rozé
 * @see    PersistencePolicy
 * @since  0.9.0
 */
public final class PersistencePolicyResolver {

    /** Logs the fall-back warning when a named policy is undefined. */
    private static final Logger LOG = LoggerFactory.getLogger(PersistencePolicyResolver.class);

    /** The operator-tuned persistence values. */
    private final PersistenceProperties properties;

    /**
     * Creates a resolver over the given persistence properties.
     *
     * @param properties the operator-tuned {@code ultima-nexus.persistence.*}
     *                   values.
     */
    public PersistencePolicyResolver(final PersistenceProperties properties) {

        this.properties = Objects.requireNonNull(properties, "properties");
    }

    /**
     * Resolves the effective policy and its retryable-exception set for one port
     * binding.
     *
     * @param  binding      the entity's policy selection.
     * @param  availability which backend behaviors are installed.
     * @return              the resolved policy plus its retryable-exception types.
     */
    public ResolvedPolicy resolve(final PersistencePortBinding binding, final Availability availability) {

        final String requested = binding.policyName();
        final RetryProperties retryProperties = lookupRetry(requested);
        final RetryPolicy retryPolicy = toRetryPolicy(retryProperties);
        final String effectiveName = effectiveName(requested);

        final PersistencePolicy policy = new PersistencePolicy(effectiveName, retryPolicy,
            binding.readReplica() && availability.replica(), binding.portMetrics() && availability.metrics());
        return new ResolvedPolicy(policy, RetryableExceptions.resolve(retryProperties.on()));
    }

    private static String effectiveName(final String requested) {

        if (requested.isBlank()) {

            return PersistencePolicy.DEFAULT_NAME;
        }
        return requested;
    }

    private RetryProperties lookupRetry(final String requested) {

        if (requested.isBlank()) {

            return defaultRetry();
        }
        final RetryProperties named = properties.retry().get(requested);

        if (named == null) {

            LOG.warn("Persistence retry policy '{}' is not defined under ultima-nexus.persistence.retry.*;"
                + " falling back to the 'default' policy.", requested);
            return defaultRetry();
        }
        return named;
    }

    private RetryProperties defaultRetry() {

        final RetryProperties configured = properties.retry().get(PersistencePolicy.DEFAULT_NAME);

        if (configured != null) {

            return configured;
        }
        return new RetryProperties(1, Duration.ZERO, 1.0, Duration.ZERO, false, List.of());
    }

    private static RetryPolicy toRetryPolicy(final RetryProperties retryProperties) {

        return new RetryPolicy(retryProperties.maxAttempts(), retryProperties.initialBackoff(),
            retryProperties.multiplier(), retryProperties.maxBackoff(), retryProperties.jitter());
    }

    /**
     * Which backend behaviors are installed, gating the corresponding opt-ins on
     * the binding — replica routing needs the routing module wired, port metrics
     * need a real metrics backend on the classpath.
     *
     * @param  replica whether replica routing is configured and installed.
     * @param  metrics whether a real metrics backend is present.
     * @author         Malcolm Rozé
     * @since          0.9.0
     */
    public record Availability(boolean replica, boolean metrics) {

        // The two flags gate the binding's readReplica / portMetrics opt-ins at resolution time.
    }

    /**
     * The fully resolved policy for one port: the neutral {@link PersistencePolicy}
     * plus the concrete exception types its retry behavior matches against.
     *
     * @param  policy  the resolved neutral policy.
     * @param  retryOn the retryable-exception types (empty when retry is
     *                 disabled or unrestricted).
     * @author         Malcolm Rozé
     * @since          0.9.0
     */
    public record ResolvedPolicy(PersistencePolicy policy, List<Class<? extends Throwable>> retryOn) {

        /**
         * Canonical constructor; defensively copies {@code retryOn}.
         *
         * @param policy  see record components.
         * @param retryOn see record components.
         */
        public ResolvedPolicy {

            Objects.requireNonNull(policy, "policy");
            retryOn = List.copyOf(retryOn);
        }
    }
}
