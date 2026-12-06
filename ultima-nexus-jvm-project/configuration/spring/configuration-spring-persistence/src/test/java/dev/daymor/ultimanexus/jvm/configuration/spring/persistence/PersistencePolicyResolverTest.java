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
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistencePolicy;
import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistencePortBinding;
import dev.daymor.ultimanexus.jvm.configuration.spring.persistence.PersistencePolicyResolver.Availability;
import dev.daymor.ultimanexus.jvm.configuration.spring.persistence.PersistencePolicyResolver.ResolvedPolicy;
import dev.daymor.ultimanexus.jvm.configuration.spring.persistence.PersistenceProperties.ReadReplicaProperties;
import dev.daymor.ultimanexus.jvm.configuration.spring.persistence.PersistenceProperties.RetryProperties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link PersistencePolicyResolver}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PersistencePolicyResolverTest {

    /** The aggressive-policy name. */
    private static final String AGGRESSIVE = "aggressive";

    /** The aggressive-policy attempt count. */
    private static final int AGGRESSIVE_ATTEMPTS = 5;

    /** A policy name absent from configuration. */
    private static final String MISSING = "missing";

    /** No backend behaviors installed. */
    private static final Availability NONE = new Availability(false, false);

    private static PersistencePolicyResolver resolverWithAggressive() {

        final RetryProperties aggressive = new RetryProperties(AGGRESSIVE_ATTEMPTS, Duration.ofMillis(200), 2.0,
            Duration.ofSeconds(2), true, List.of("deadlock"));
        final PersistenceProperties properties
            = new PersistenceProperties(true, Map.of(AGGRESSIVE, aggressive), new ReadReplicaProperties(false, ""));
        return new PersistencePolicyResolver(properties);
    }

    private static
        PersistencePortBinding binding(final String policyName, final boolean replica, final boolean metrics) {

        return new PersistencePortBinding() {

            @Override
            public String portBeanName() {

                return "orderOutputPort";
            }

            @Override
            public String policyName() {

                return policyName;
            }

            @Override
            public boolean readReplica() {

                return replica;
            }

            @Override
            public boolean portMetrics() {

                return metrics;
            }
        };
    }

    @Test
    void shouldResolveNamedRetryPolicyWhenDefined() {

        final ResolvedPolicy resolved = resolverWithAggressive().resolve(binding(AGGRESSIVE, false, false), NONE);

        assertThat(resolved.policy().name()).isEqualTo(AGGRESSIVE);
        assertThat(resolved.policy().retry().maxAttempts()).isEqualTo(AGGRESSIVE_ATTEMPTS);
    }

    @Test
    void shouldFallBackToDefaultWhenPolicyNameUnknown() {

        final ResolvedPolicy resolved = resolverWithAggressive().resolve(binding(MISSING, false, false), NONE);

        assertThat(resolved.policy().name()).isEqualTo(MISSING);
        assertThat(resolved.policy().retry().enabled()).as("unknown policy degrades to the retry-disabled default")
            .isFalse();
    }

    @Test
    void shouldGateReplicaOnConfiguredAvailability() {

        final ResolvedPolicy off = resolverWithAggressive().resolve(binding(AGGRESSIVE, true, false), NONE);
        final ResolvedPolicy on
            = resolverWithAggressive().resolve(binding(AGGRESSIVE, true, false), new Availability(true, false));

        assertThat(off.policy().readReplica()).isFalse();
        assertThat(on.policy().readReplica()).isTrue();
    }

    @Test
    void shouldGatePortMetricsOnBackendAvailability() {

        final ResolvedPolicy off = resolverWithAggressive().resolve(binding(AGGRESSIVE, false, true), NONE);
        final ResolvedPolicy on
            = resolverWithAggressive().resolve(binding(AGGRESSIVE, false, true), new Availability(false, true));

        assertThat(off.policy().portMetrics()).isFalse();
        assertThat(on.policy().portMetrics()).isTrue();
    }

    @Test
    void shouldResolveDefaultPolicyForEmptyName() {

        final ResolvedPolicy resolved = resolverWithAggressive().resolve(binding("", false, false), NONE);

        assertThat(resolved.policy().name()).isEqualTo(PersistencePolicy.DEFAULT_NAME);
    }
}
